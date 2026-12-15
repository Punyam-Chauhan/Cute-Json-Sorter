# Keep kotlinx.serialization models and serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.beautifuljsonsorter.data.model.**$$serializer { *; }
-keepclassmembers class com.beautifuljsonsorter.data.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.beautifuljsonsorter.data.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
