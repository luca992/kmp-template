#!/bin/bash
# Builds the web apps (apps/<variant>/<variant>-web and -html) in release mode into build/site: a folder per app and
# a landing page that links them. Cloud variants are left out: they sync with a notes server, which Pages cannot
# run. The Pages workflow deploys it; locally,
# `python3 -m http.server -d build/site` serves it.
set -euo pipefail
cd "$(dirname "$0")/.."

modules=()
for module in apps/*/*-web apps/*/*-html; do [[ "$module" == *-cloud-* ]] || modules+=("$module"); done
apps=()
for module in "${modules[@]}"; do apps+=("$(basename "$module")"); done

# Removes the packaged app output, because the toolchain does not notice edits behind the resources/ symlinks.
for app in "${apps[@]}"; do rm -rf "build/tasks/_${app}_buildWasmJsAppWasmJsRelease"; done
./kotlin build --variant=release $(printf -- '-m %s ' "${apps[@]}")

site=build/site
rm -rf "$site"
mkdir -p "$site"
links=""
for module in "${modules[@]}"; do
  app=$(basename "$module")
  cp -R "build/tasks/_${app}_buildWasmJsAppWasmJsRelease" "$site/$app"
  title=$(sed -n 's:.*<title>\(.*\)</title>.*:\1:p' "$module/resources/index.html")
  case "$app" in
    *-html) frontend="Compose HTML: real DOM elements" ;;
    *) frontend="Compose Multiplatform: drawn on a canvas" ;;
  esac
  links+="<a href=\"$app/\"><strong>$title</strong><span>$frontend</span></a>"$'\n'
done
source_link=""
if [ -n "${GITHUB_REPOSITORY:-}" ]; then
  source_link="<a href=\"https://github.com/$GITHUB_REPOSITORY\"><strong>Source</strong><span>github.com/$GITHUB_REPOSITORY</span></a>"
fi

cat > "$site/index.html" <<HTML
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Web apps</title>
    <style>
        :root { color-scheme: light dark; font-family: system-ui, -apple-system, "Segoe UI", sans-serif; }
        body { max-width: 640px; margin: 48px auto; padding: 0 16px; line-height: 1.5; }
        a { display: block; margin: 8px 0; padding: 14px 16px; border-radius: 12px; background: #2f5bea1a; color: inherit; text-decoration: none; }
        a strong { display: block; }
        a span { opacity: 0.7; font-size: 14px; }
    </style>
</head>
<body>
<h1>Web apps</h1>
<p>Every variant's web apps, built from the same Kotlin domain, data and ViewModels. Data is saved in your browser.</p>
$links$source_link
</body>
</html>
HTML

echo "$site is ready ($(du -sh "$site" | cut -f1))"
