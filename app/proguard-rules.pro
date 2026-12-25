# Keep kotlinx.serialization serializers for Gemini DTOs
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.atol.meetary.data.remote.**$$serializer { *; }
-keepclassmembers class com.atol.meetary.data.remote.** {
    *** Companion;
}
