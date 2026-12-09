# What ProGuard keeps when scripts/package-desktop.sh shrinks a desktop app's release. The script keeps the app's main
# class, adds the rules libraries ship in META-INF/proguard, and keeps each ServiceLoader provider whose service is
# used.

# Shrink only: names stay readable in stack traces, and no optimization changes behavior the app can't test for.
-dontobfuscate
-dontoptimize

-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,AnnotationDefault
-keepattributes Signature,InnerClasses,EnclosingMethod,Exceptions

# EnumSet, EnumMap and Class.getEnumConstants find an enum's constants by calling its values() method reflectively,
# as gRPC's OkHttp transport does when it opens its first channel.
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Skia and Skiko call into these classes from native code (Compose Multiplatform's own desktop rules).
-keep class org.jetbrains.skia.** { *; }
-keep class org.jetbrains.skiko.** { *; }

# In the cloud apps, kotlinx-rpc finds a service's stub from its @WithServiceDescriptor annotation through
# kotlin-reflect, which reads Kotlin's metadata, then takes the stub's companion object. A plain -keep of
# kotlin.Metadata makes ProGuard parse that metadata, and ProGuard 7.10 can't parse Kotlin 2.5's; allowobfuscation keeps
# it as is, since nothing is obfuscated.
-keep,allowobfuscation class kotlin.Metadata { *; }
-keep @kotlinx.rpc.internal.WithServiceDescriptor interface * { *; }
-keep class **$$rpcServiceStub { *; }
-keep class **$$rpcServiceStub$Companion { *; }

# sqlite-jdbc's native library calls back into its classes by name.
-keep class org.sqlite.** { *; }

# Logback builds its appenders and encoders from logback.xml by class name.
-keep class ch.qos.logback.** { *; }

# Optional integrations whose libraries the app doesn't ship, so their code never runs: logback's servlet, SMTP, XZ and
# Jansi support (logback.xml only logs to the console);
-dontwarn jakarta.servlet.**
-dontwarn jakarta.mail.**
-dontwarn org.tukaani.xz.**
-dontwarn org.jline.jansi.**
# OkHttp's Conscrypt, BouncyCastle and OpenJSSE TLS providers and GraalVM native-image feature (OkHttp uses the JDK's
# own TLS here);
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn org.graalvm.**
-dontwarn com.oracle.svm.**
# grpc-okhttp's overloads that take OkHttp 2 types, which the app doesn't call; and Wire's Android-only AndroidMessage.
-dontwarn com.squareup.okhttp.**
-dontwarn android.os.**
# kotlinx-coroutines' debug agent, which the apps don't install, carries Android's lint annotation.
-dontwarn android.annotation.SuppressLint

# MethodHandle.invokeExact and VarHandle's accessors are signature-polymorphic: any call signature is valid, so ProGuard
# can't match the ones Guava and the JetBrains Runtime API use.
-dontwarn java.lang.invoke.MethodHandle
-dontwarn java.lang.invoke.VarHandle
