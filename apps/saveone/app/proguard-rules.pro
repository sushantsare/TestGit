# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.sushant.saveone.** { *** Companion; }
-keepclasseswithmembers class com.sushant.saveone.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.sushant.saveone.**$$serializer { *; }
-dontwarn com.google.errorprone.annotations.**
