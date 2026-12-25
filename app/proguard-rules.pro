-keep class com.httpcustom.studio.domain.model.** { *; }
-keep class com.httpcustom.studio.data.local.** { *; }
-keep class com.httpcustom.studio.service.** { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}
-dontwarn okhttp3.**
-dontwarn okio.**
