# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.sushant.newsone.** { *** Companion; }
-keepclasseswithmembers class com.sushant.newsone.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.sushant.newsone.**$$serializer { *; }
-dontwarn com.google.errorprone.annotations.**
# jsoup (optional regex engine and nullness annotations are not bundled)
-dontwarn com.google.re2j.**
-dontwarn org.jspecify.annotations.**
-keeppackagenames org.jsoup.nodes
