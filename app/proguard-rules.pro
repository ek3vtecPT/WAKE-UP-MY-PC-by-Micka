# kotlinx.serialization: manter os serializers gerados das classes @Serializable.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers @kotlinx.serialization.Serializable class pt.micka.wakemypc.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class pt.micka.wakemypc.** {
    kotlinx.serialization.KSerializer serializer(...);
}
