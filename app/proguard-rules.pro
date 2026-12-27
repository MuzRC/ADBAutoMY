# ADBAutoMY - R8 / ProGuard Rules
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Kekalkan komponen sistem Android
-keep class com.muzrc.adbautomy.MainActivity { *; }
-keep class com.muzrc.adbautomy.service.** { *; }
-keep class com.muzrc.adbautomy.receiver.** { *; }
-keep class com.muzrc.adbautomy.updater.** { *; }

# Kekalkan model data & enum log
-keep class com.muzrc.adbautomy.data.LogLevel { *; }
-keep class com.muzrc.adbautomy.data.ActivityLogEntry { *; }
