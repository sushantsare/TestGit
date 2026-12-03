# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.sushant.startersample.** { *** Companion; }
-keepclasseswithmembers class com.sushant.startersample.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.sushant.startersample.**$$serializer { *; }
-dontwarn com.google.errorprone.annotations.**
