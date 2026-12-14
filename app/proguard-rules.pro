# Keep Room & SQLCipher classes
-keep class net.sqlcipher.** { *; }
-keep class net.zetetic.** { *; }
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn net.sqlcipher.**

# Keep Kotlin Coroutines & Serialization metadata
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepclassmembers class * {
    @dagger.hilt.android.lifecycle.HiltViewModel <init>(...);
}

# Keep ML Kit bundled barcode & OCR classes
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
