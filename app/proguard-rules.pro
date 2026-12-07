# Reglas de R8 para la versión final (isMinifyEnabled = true).
# Retrofit, OkHttp, Room, Hilt, Firebase, ML Kit y kotlinx.serialization traen sus propias reglas;
# aquí solo va lo propio de la app.

# Nombres de clase legibles en los reportes de errores.
-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,*Annotation*
-renamesourcefileattribute SourceFile

# Modelos que viajan como JSON o como rutas de navegación (@Serializable).
-keepclassmembers @kotlinx.serialization.Serializable class mx.gotadevida.** {
    *** Companion;
    *** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class mx.gotadevida.**$$serializer { *; }

# Interfaces de Retrofit con funciones suspend.
-keep,allowobfuscation interface mx.gotadevida.**.*Api
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation

# osmdroid no trae reglas y referencia clases opcionales.
-dontwarn org.osmdroid.**
