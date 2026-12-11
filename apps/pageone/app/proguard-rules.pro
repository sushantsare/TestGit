# PDFBox-Android: resources (glyph lists, fonts) are loaded by name; optional JPEG2000 decoder isn't bundled
-keep class com.tom_roush.** { *; }
-dontwarn com.gemalto.jp2.**
-dontwarn org.bouncycastle.**
-dontwarn javax.xml.**
# kotlinx-serialization
-keepclassmembers @kotlinx.serialization.Serializable class com.sushant.pageone.** { *** Companion; kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.sushant.pageone.**$$serializer { *; }

# 2.0.1: ML Kit (document scanner, OCR, translation) finds its parts by name at run time.
# The shrinker removed them in 2.0.0 and Scan to PDF crashed on tap; keep them all.
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_** { *; }
-keep class com.google.android.gms.common.internal.ReflectedParcelable
-keep class * implements com.google.android.gms.common.internal.ReflectedParcelable { *; }
-keep class com.google.firebase.components.** { *; }
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
-dontwarn com.google.mlkit.**
