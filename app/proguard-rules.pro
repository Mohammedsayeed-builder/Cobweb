# Cobweb release rules: WebView JS message listeners and Room keep their generated glue.
-keepattributes JavascriptInterface, SourceFile, LineNumberTable
-keepclassmembers class com.cobweb.browser.curtain.** { *; }
-dontwarn androidx.webkit.**
