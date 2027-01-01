# SQLCipher
-keep class net.zetetic.** { *; }
-keep class org.sqlite.** { *; }

# Room
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Hilt / Dagger
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }

# Preserve line numbers for crash debugging
-keepattributes SourceFile,LineNumberTable
