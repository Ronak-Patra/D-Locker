# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.dlocker.app.**$$serializer { *; }
-keepclassmembers class com.dlocker.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.dlocker.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# D Locker models, sync DTOs, updater manifest
-keep class com.dlocker.app.data.model.** { *; }
-keep class com.dlocker.app.sync.** { *; }
-keep class com.dlocker.app.updater.** { *; }

# ONNX Runtime Android (OCRia-nano-1.5)
-keep class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**

# Google Tink Streaming AEAD
-keep class com.google.crypto.tink.** { *; }
-dontwarn com.google.crypto.tink.**

# PDFBox-Android & BouncyCastle
-keep class com.tom_roush.pdfbox.** { *; }
-dontwarn org.bouncycastle.**
-dontwarn com.tom_roush.pdfbox.**
-dontwarn java.awt.**
-dontwarn javax.imageio.**

# Biometric & Play Services Auth
-keep class androidx.biometric.** { *; }
-keep class com.google.android.gms.auth.** { *; }
