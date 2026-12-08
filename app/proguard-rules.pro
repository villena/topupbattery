# R8/ProGuard rules for Shizuku (avoids keeping unused classes)
-keep class rikka.shizuku.Shizuku { *; }
-keep class rikka.shizuku.ShizukuProvider { *; }
-keep class rikka.shizuku.ShizukuRemoteProcess { *; }
-dontwarn rikka.shizuku.**

# Google Play Services OSS Licenses (loaded dynamically via resources / reflection)
-keep class com.google.android.gms.oss.licenses.** { *; }
-keep class com.google.android.gms.internal.oss_licenses.** { *; }
