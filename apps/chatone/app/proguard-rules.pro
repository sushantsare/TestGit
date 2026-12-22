# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.sushant.chatone.** { *** Companion; }
-keepclasseswithmembers class com.sushant.chatone.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.sushant.chatone.**$$serializer { *; }
-dontwarn com.google.errorprone.annotations.**

# Supabase / Ktor / Tink
-dontwarn org.slf4j.**
-dontwarn java.lang.management.**
-dontwarn io.ktor.util.debug.**
-keep class com.google.crypto.tink.proto.** { *; }
