# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.sushant.vidonevision.** { *** Companion; }
-keepclasseswithmembers class com.sushant.vidonevision.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.sushant.vidonevision.**$$serializer { *; }
-dontwarn com.google.errorprone.annotations.**
