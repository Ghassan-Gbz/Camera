-keepattributes *Annotation*
-keepattributes Signature
-keepattributes InnerClasses

# Kotlinx Serialization
-keep,includedescriptorclasses class com.gbz.spycamera.domain.** { *; }
-keepclassmembers class kotlinx.serialization.json.** { *; }

# CameraX
-keep class androidx.camera.** { *; }
-dontwarn androidx.camera.**

# ZXing
-keep class com.google.zxing.** { *; }
