# Room, WorkManager, Compose and AndroidX ship their own consumer rules.

# Enum names are persisted (settings, exported reports, database strings).
-keepclassmembers enum com.privacyguard.app.** { *; }

# Workers are instantiated by class name.
-keep class * extends androidx.work.ListenableWorker { <init>(...); }

# Keep line numbers for local crash analysis (no crash reporting SDK is bundled).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
