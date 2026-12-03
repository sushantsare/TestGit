# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.sushant.starter.** { *** Companion; }
-keepclasseswithmembers class com.sushant.starter.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.sushant.starter.**$$serializer { *; }
-dontwarn com.google.errorprone.annotations.**
