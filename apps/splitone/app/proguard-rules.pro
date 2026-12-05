# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.sushant.splitone.** { *** Companion; }
-keepclasseswithmembers class com.sushant.splitone.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.sushant.splitone.**$$serializer { *; }
-dontwarn com.google.errorprone.annotations.**
