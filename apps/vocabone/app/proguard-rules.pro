# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.sushant.vocabone.** { *** Companion; }
-keepclasseswithmembers class com.sushant.vocabone.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.sushant.vocabone.**$$serializer { *; }
-dontwarn com.google.errorprone.annotations.**
