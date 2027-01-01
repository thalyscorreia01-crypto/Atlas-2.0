# Keep Room entities
-keep class com.atlasfinance.app.data.local.entity.** { *; }

# Retrofit / Gson
-keepattributes Signature
-keepattributes *Annotation*
-dontwarn okhttp3.**
-dontwarn retrofit2.**
-keep class com.atlasfinance.app.data.remote.** { *; }
