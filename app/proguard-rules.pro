# SQLCipher
-keep class net.zetetic.** { *; }
-keep class org.sqlite.** { *; }

# Room
-keep class * extends androidx.room.RoomDatabase
-keep class com.aisurveyagent.core.database.AppDatabase_Impl { *; }
-dontwarn androidx.room.paging.**

# Hilt / Dagger
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }

# Preserve generics and line numbers for Room/Hilt reflection and crash debugging
-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod
