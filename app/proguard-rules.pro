# Issuegram ProGuard / R8 Rules
# Note: Kotlinx Serialization, AndroidX Lifecycle, Navigation 3, Firebase,
# and Google Maps SDK all ship their own consumer keep rules in their AARs.
# Avoid broad package-wide keep rules so R8 full mode can shrink and optimize effectively.

-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.SerializationKt

# OkHttp optional JVM dependencies
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase
