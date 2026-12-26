# kotlinx-serialization
-keepclassmembers @kotlinx.serialization.Serializable class com.sushant.vidone.** { *** Companion; kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.sushant.vidone.**$$serializer { *; }

# Media3 loads the FFmpeg audio renderer by reflection (DefaultRenderersFactory, extension mode ON)
-keep class androidx.media3.decoder.ffmpeg.** { *; }
-dontwarn androidx.media3.decoder.ffmpeg.**

# smbj (Windows shared folders) and its crypto/logging libraries
-keep class com.hierynomus.** { *; }
-keep class net.engio.mbassy.** { *; }
-keep class org.bouncycastle.** { *; }
-dontwarn com.hierynomus.**
-dontwarn net.engio.mbassy.**
-dontwarn org.bouncycastle.**
-dontwarn org.slf4j.**
-dontwarn javax.el.**
-dontwarn javax.naming.**
-dontwarn javax.security.auth.**
-dontwarn org.ietf.jgss.**
-dontwarn com.sun.**
-dontwarn java.beans.**
-dontwarn javax.annotation.**
-dontwarn com.google.errorprone.annotations.**

# libVLC (backup engine): its native code calls these classes by name
-keep class org.videolan.libvlc.** { *; }
-dontwarn org.videolan.libvlc.**
-dontwarn androidx.legacy.**
