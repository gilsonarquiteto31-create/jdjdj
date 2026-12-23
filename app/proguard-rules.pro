# NuvemHub Release ProGuard / R8 Rules

# Keep Room generated database classes and entities
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keepclassmembers class * {
    @androidx.room.* <methods>;
}

# Preserve line numbers for crash diagnostics without leaking local paths
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
