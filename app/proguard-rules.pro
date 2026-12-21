-dontobfuscate
-dontwarn android.app.usage.**
-keep class org.tensorflow.lite.** { *; }
-dontwarn org.tensorflow.lite.**
-dontwarn org.checkerframework.**
-keepclasseswithmembernames class * {
    native <methods>;
}


