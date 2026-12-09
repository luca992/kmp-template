#!/usr/bin/env bash
# Builds a desktop app's installer for this OS (a dmg on macOS, an msi on Windows, a deb on Linux) in
# build/desktop-dist/<module>/installer. It shrinks the release jar with ProGuard (rules in
# packaging/desktop/proguard-rules.pro), keeps only this OS's native libraries, and bundles a Java runtime that jlink
# cuts down to the modules the app uses. The installer takes the app's name and id from its AppConfig. Needs a JDK 25 or
# newer with jmods: JAVA_HOME, or on macOS whichever java_home finds.
#
#   scripts/package-desktop.sh                      # std-desktop, version 1.0.0
#   scripts/package-desktop.sh pro-cloud-desktop 1.2.0
set -euo pipefail
cd "$(dirname "$0")/.."
app_module=${1:-std-desktop}
version=${2:-1.0.0}
variant=${app_module%-desktop}
desktop=apps/$variant/$app_module
packaging=packaging/desktop
work=build/desktop-dist/$app_module

proguard_version=7.10.0
proguard_sha256=5aa88c434766a057a2ead3412acc01022bb444f9f1bfbae690a1d48b2006b242

fail() {
    echo "$1" >&2
    exit 1
}

java_version() {
    "$1/bin/java" -XshowSettings:properties -version 2>&1 | sed -n 's/^ *java.specification.version = //p'
}

[[ -f "$desktop/module.yaml" ]] || fail "No desktop app module at $desktop."
main_class=$(sed -n 's/^ *mainClass: *//p' "$desktop/module.yaml")
app_config() {
    sed -n "s/.*$1 = \"\\([^\"]*\\)\".*/\\1/p" "apps/$variant/$variant-shell/src/"*.kt | head -1
}
app_name=$(app_config appName)
app_id=$(app_config applicationId)
[[ -n "$main_class" && -n "$app_name" && -n "$app_id" ]] ||
    fail "Couldn't read the main class from $desktop/module.yaml, or appName and applicationId from its AppConfig."

jdk=${JAVA_HOME:-}
if [[ -z "$jdk" || $(java_version "$jdk") -lt 25 ]] && [[ -x /usr/libexec/java_home ]]; then
    jdk=$(/usr/libexec/java_home -v 25+ 2>/dev/null || true)
fi
[[ -n "$jdk" && $(java_version "$jdk") -ge 25 && -d "$jdk/jmods" ]] ||
    fail "Needs a JDK 25 or newer with jmods; set JAVA_HOME to one."

case "$(uname -s)" in
    Darwin) os=macos sqlite_os=Mac type=dmg icon=$packaging/icon.icns ;;
    Linux) os=linux sqlite_os=Linux type=deb icon=$packaging/icon.png ;;
    MINGW* | MSYS* | CYGWIN*) os=windows sqlite_os=Windows type=msi icon=$packaging/icon.ico ;;
    *) fail "Unsupported OS: $(uname -s)" ;;
esac
case "$(uname -m)" in
    arm64 | aarch64) arch=arm64 sqlite_arch=aarch64 ;;
    x86_64 | amd64) arch=x64 sqlite_arch=x86_64 ;;
    *) fail "Unsupported architecture: $(uname -m)" ;;
esac

./kotlin package -m "$app_module" -f executable-jar
rm -rf "$work/unpacked" "$work/entries" "$work/services" "$work/library-rules" "$work/app" "$work/runtime" \
    "$work/installer"
mkdir -p "$work/unpacked" "$work/services/META-INF/services" "$work/library-rules" "$work/app"
# The executable jar nests every library, the app module's own included, under BOOT-INF/lib.
release_jar=build/tasks/_${app_module}_executableJarJvm/$app_module-jvm-executable.jar
(cd "$work/unpacked" && "$jdk/bin/jar" xf "$OLDPWD/$release_jar" BOOT-INF/lib)

archive="build/desktop-dist/proguard-$proguard_version.zip"
if [[ ! -f "$archive" ]]; then
    curl -sSfL -o "$archive.part" \
        "https://github.com/Guardsquare/proguard/releases/download/v$proguard_version/proguard-$proguard_version.zip"
    mv "$archive.part" "$archive"
fi
actual=$({ shasum -a 256 "$archive" 2>/dev/null || sha256sum "$archive"; } | cut -d' ' -f1)
[[ "$actual" == "$proguard_sha256" ]] ||
    fail "$archive doesn't match ProGuard $proguard_version's SHA-256; delete it to download again."
(cd "$work" && "$jdk/bin/jar" xf "$OLDPWD/$archive" "proguard-$proguard_version/lib/proguard.jar")

# ProGuard doesn't know about ServiceLoader, and keeps only the first of several jars' copies of a service file. So the
# service files are merged, and each provider is kept when its service is.
config=$work/proguard.pro
{
    echo "-basedirectory \"$PWD\""
    echo "-include \"$packaging/proguard-rules.pro\""
    echo "-keep class $main_class { public static void main(java.lang.String[]); }"
    echo "-injars \"$work/services\""
    for module in "$jdk"/jmods/*.jmod; do
        echo "-libraryjars \"$module\"(!**.jar;!module-info.class)"
    done
} > "$config"
# Each jar's manifest, signatures, shrinker rules and newer-Java class versions stay out. Service files come merged, and
# license files are copied next to the jar instead, since it could hold only one file of each name.
common='!META-INF/versions/**,!module-info.class,!META-INF/services/**,!META-INF/proguard/**'
common+=',!META-INF/com.android.tools/**,!META-INF/MANIFEST.MF,!META-INF/INDEX.LIST,!META-INF/*.SF,!META-INF/*.DSA'
common+=',!META-INF/*.RSA,!META-INF/LICENSE*,!META-INF/NOTICE*,!META-INF/AL2.0,!META-INF/LGPL2.1,!META-INF/**/LICENSE*'
licenses='^META-INF/((.+/)?LICENSE[^/]*|NOTICE[^/]*|AL2\.0|LGPL2\.1)$'

# Jars with classes go first, because the class-less ones are older versions' empty redirects whose Kotlin module files
# must not take the place of the real ones.
mkdir -p "$work/entries"
with_classes=() without_classes=()
for jar in "$work"/unpacked/BOOT-INF/lib/*.jar; do
    "$jdk/bin/jar" tf "$jar" > "$work/entries/$(basename "$jar" .jar)"
    if grep -q '\.class$' "$work/entries/$(basename "$jar" .jar)"; then
        with_classes+=("$jar")
    else
        without_classes+=("$jar")
    fi
done
kotlin_modules=' '
for jar in "${with_classes[@]}" ${without_classes[@]+"${without_classes[@]}"}; do
    name=$(basename "$jar" .jar)
    entries=$work/entries/$name
    case "$name" in
        skiko-awt-runtime-all-*) filter="*skiko-$os-$arch.*,!*skiko-*,$common,**" ;;
        sqlite-jdbc-*) filter="org/sqlite/native/$sqlite_os/$sqlite_arch/**,!org/sqlite/native/**,$common,**" ;;
        *) filter=$common ;;
    esac
    # A jar can hold one Kotlin module file of each name, so a later jar's copy stays out. kotlin-reflect needs these
    # files only for top-level declarations, which the app doesn't reflect on.
    while read -r module; do
        if [[ "$kotlin_modules" == *" $module "* ]]; then
            filter="!$module,$filter"
        else
            kotlin_modules+="$module "
        fi
    done < <(grep '^META-INF/[^/]*\.kotlin_module$' "$entries" || true)
    echo "-injars \"$jar\"($filter)" >> "$config"
    if grep -q -E "$licenses" "$entries"; then
        mkdir -p "$work/app/licenses/$name"
        # License paths never contain spaces, so they can be split into arguments.
        # shellcheck disable=SC2046
        (cd "$work/app/licenses/$name" && "$jdk/bin/jar" xf "$OLDPWD/$jar" $(grep -E "$licenses" "$OLDPWD/$entries"))
    fi
    if grep -q '^META-INF/proguard/.*\.pro$' "$entries"; then
        mkdir -p "$work/library-rules/$name"
        (cd "$work/library-rules/$name" && "$jdk/bin/jar" xf "$OLDPWD/$jar" META-INF/proguard)
        for rules in "$work/library-rules/$name"/META-INF/proguard/*.pro; do
            # kotlin-reflect's rules keep kotlin.Metadata the way ProGuard can't handle; see proguard-rules.pro.
            sed -i.original 's/^-keep class kotlin\.Metadata/-keep,allowobfuscation class kotlin.Metadata/' "$rules"
            echo "-include \"$rules\"" >> "$config"
        done
    fi
    if grep -q '^META-INF/services/.' "$entries"; then
        (cd "$work/services" && "$jdk/bin/jar" xf "$OLDPWD/$jar" META-INF/services)
        # jar overwrites a service file another jar already wrote, so append each jar's copy to the merged one.
        for service in "$work/services/META-INF/services"/*; do
            [[ "$service" == *.merged ]] && continue
            cat "$service" >> "$service.merged" && rm "$service"
        done
    fi
done
for merged in "$work/services/META-INF/services"/*.merged; do
    service=$(basename "$merged" .merged)
    sed -e 's/#.*//' -e 's/[[:space:]]//g' "$merged" | grep . | sort -u > "${merged%.merged}"
    rm "$merged"
    while read -r provider; do
        printf -- '-if class %s\n-keep class %s { <init>(); }\n' "$service" "$provider" >> "$config"
    done < "${merged%.merged}"
done
# Every -injars before it goes into this one output.
echo "-outjars \"$work/app/$app_module.jar\"" >> "$config"
"$jdk/bin/java" -jar "$work/proguard-$proguard_version/lib/proguard.jar" "@$config"

modules=$("$jdk/bin/jdeps" --print-module-deps --ignore-missing-deps --multi-release base "$work/app/$app_module.jar")
# Libraries reach sun.misc.Unsafe reflectively, which jdeps can't see.
"$jdk/bin/jlink" --add-modules "$modules,jdk.unsupported" --strip-debug --no-man-pages --no-header-files \
    --compress zip-6 --output "$work/runtime"

options=(--type "$type" --name "$app_name" --app-version "$version" --input "$work/app" --main-jar "$app_module.jar"
    --main-class "$main_class" --runtime-image "$work/runtime" --icon "$icon"
    --java-options --enable-native-access=ALL-UNNAMED --dest "$work/installer")
case "$type" in
    dmg) options+=(--mac-package-identifier "$app_id.desktop") ;;
    msi) options+=(--win-menu --win-shortcut) ;;
esac
"$jdk/bin/jpackage" "${options[@]}"
installer=$(ls "$work"/installer/*)
if [[ $type == dmg ]]; then
    # jpackage gives the mounted volume the icon, but the dmg file itself shows the generic disk image icon.
    osascript -l JavaScript -e 'function run([icon, file]) {
        ObjC.import("AppKit")
        const image = $.NSImage.alloc.initWithContentsOfFile(icon)
        if (!$.NSWorkspace.sharedWorkspace.setIconForFileOptions(image, file, 0)) {
            throw new Error("Could not set the icon")
        }
    }' "$icon" "$installer" > /dev/null
fi
echo "Built $installer"
