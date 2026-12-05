# ProGuard / R8 rules for Estante (Release)
-keepattributes *Annotation*, InnerClasses, Signature, RuntimeVisibleAnnotations
-dontnote kotlinx.serialization.AnnotationsKt

# Kotlinx Serialization
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.carlos.estante.data.backup.**$$serializer { *; }
-keepclassmembers class com.carlos.estante.data.backup.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.carlos.estante.data.backup.** { *; }

-keep,includedescriptorclasses class com.carlos.estante.data.remote.**$$serializer { *; }
-keepclassmembers class com.carlos.estante.data.remote.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.carlos.estante.data.remote.** { *; }

-keep,includedescriptorclasses class com.carlos.estante.data.local.model.**$$serializer { *; }
-keep enum com.carlos.estante.data.local.model.** { *; }
-keep enum com.carlos.estante.data.local.** { *; }

# Room entities & database
-keep class com.carlos.estante.data.local.entity.** { *; }
-keep class com.carlos.estante.data.local.EstanteDatabase_Impl { *; }

# Coil & OkHttp image loading
-keep class coil.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
