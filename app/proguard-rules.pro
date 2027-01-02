# Keep Room entities
-keep class com.atlasfinance.app.data.local.entity.** { *; }

# Retrofit / Gson
-keepattributes Signature
-keepattributes *Annotation*
-dontwarn okhttp3.**
-dontwarn retrofit2.**
-keep class com.atlasfinance.app.data.remote.** { *; }

# Backup JSON (Gson): nomes dos campos precisam sobreviver ao R8
-keep class com.atlasfinance.app.data.repository.BackupSnapshot { *; }
-keep class com.atlasfinance.app.util.SpreadsheetData { *; }
-keep class com.atlasfinance.app.util.SpreadsheetRow { *; }
