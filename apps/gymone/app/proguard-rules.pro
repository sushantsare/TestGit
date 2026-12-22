# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.sushant.gymone.** { *** Companion; }
-keepclasseswithmembers class com.sushant.gymone.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.sushant.gymone.**$$serializer { *; }
-dontwarn com.google.errorprone.annotations.**
