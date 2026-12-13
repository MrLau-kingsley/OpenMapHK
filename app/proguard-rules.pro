# MapLibre / OkHttp / org.json 反射與 JNI 相關
-keep class org.maplibre.** { *; }
-dontwarn org.maplibre.**
-keep class org.json.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**

# WebView 的 @JavascriptInterface 方法不可被混淆
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# 保留行號，方便 crash 追查
-keepattributes SourceFile,LineNumberTable

# Kotlin 標準庫／協程／AndroidX 不可混淆，否則會出現
# IllegalAccessError: Class kotlin.text.g extended by class ... is inaccessible
-keep class kotlin.** { *; }
-keep class kotlinx.** { *; }
-dontwarn kotlin.**