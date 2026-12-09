# Reglas ProGuard / R8 para Red Evangelismo

# Conservar atributos necesarios para reflexión de Cloud Firestore y trazas legibles en Play Console
-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes *Annotation*

# Conservar modelos serializados por Cloud Firestore (toObject / DocumentId / ServerTimestamp)
-keep class com.example.model.** { *; }
-keepclassmembers class com.example.model.** { *; }

# Conservar clases anotadas con @Keep
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}
