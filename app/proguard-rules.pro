# kotlinx.serialization: mantieni i serializer generati delle classi dati.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class it.r10schede.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class it.r10schede.**$$serializer { *; }
