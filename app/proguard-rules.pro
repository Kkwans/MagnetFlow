# MagnetFlow ProGuard / R8 rules
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod, SourceFile, LineNumberTable

# Kotlinx Serialization
-keepclassmembers class * {
    @kotlinx.serialization.Serializable *;
}
-keep,includedescriptorclasses class com.magnetflow.core.model.**$$serializer { *; }
-keepclassmembers class com.magnetflow.core.model.** {
    *** Companion;
}
-keep class com.magnetflow.core.model.** { *; }
-keep class com.magnetflow.app.navigation.** { *; }
-keepclasseswithmembers class com.magnetflow.app.navigation.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room Database
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class com.magnetflow.core.database.entity.** { *; }
-dontwarn androidx.room.paging.**

# Native BT Engine (jlibtorrent)
-keep class com.frostwire.jlibtorrent.** { *; }
-keep class com.frostwire.jlibtorrent.swig.** { *; }
-dontwarn com.frostwire.jlibtorrent.**

# Native Player (libmpv)
-keep class dev.jdtech.mpv.** { *; }
-keep class is.xyz.mpv.** { *; }
-dontwarn dev.jdtech.mpv.**

# Media3 / ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# XPath / HtmlCleaner / Jsoup HTML parsing
-keep class org.htmlcleaner.** { *; }
-dontwarn org.htmlcleaner.**
-keep class org.seimicrawler.xpath.** { *; }
-keep class cn.wanghaomiao.xpath.** { *; }
-keep class org.jsoup.** { *; }
-dontwarn org.seimicrawler.xpath.**
-dontwarn cn.wanghaomiao.xpath.**
-dontwarn org.jsoup.**

# Ktor CIO HTTP 206 streaming server
-keep class io.ktor.** { *; }
-dontwarn io.ktor.**
-dontwarn org.slf4j.**
-dontwarn java.lang.management.**
-dontwarn javax.naming.**
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**

# OkHttp / Okio / Coil 3
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn coil3.**

# Haze 2.0
-keep class dev.chrisbanes.haze.** { *; }
