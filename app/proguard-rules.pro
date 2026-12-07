# Keep kotlinx.serialization generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class app.zanfang.stow.data.**$$serializer { *; }
-keepclassmembers class app.zanfang.stow.data.** {
    *** Companion;
}
-keepclasseswithmembers class app.zanfang.stow.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
