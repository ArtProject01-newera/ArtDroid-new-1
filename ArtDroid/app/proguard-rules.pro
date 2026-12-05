# Keep model classes and JS/JSON reflection safe
-keepattributes *Annotation*
-keep class com.alfadesk.artdroid.model.** { *; }
-keepclassmembers class com.alfadesk.artdroid.model.** { *; }

# Keep WebView JS interface if added
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Ignore missing optional Android platform classes on older APIs
-dontwarn android.graphics.pdf.**
-dontwarn android.webkit.**
