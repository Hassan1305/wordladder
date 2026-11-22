# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class app.wordladder.** { *** Companion; }
-keepclasseswithmembers class app.wordladder.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class app.wordladder.**$$serializer { *; }
# Firestore maps documents onto these by reflection.
-keep class app.wordladder.data.** { *; }
