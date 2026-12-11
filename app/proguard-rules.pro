# UniFFI + JNA call into native code by reflection.
-keep class com.sun.jna.** { *; }
-keepclassmembers class * extends com.sun.jna.** { public *; }
-keep class uniffi.** { *; }
-dontwarn java.awt.**
-dontwarn com.sun.jna.**
# JavaScript bridge methods must keep their names.
-keepclassmembers class com.udyneos.browserm.** {
    @android.webkit.JavascriptInterface <methods>;
}
