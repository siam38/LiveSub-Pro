# Sherpa-ONNX JNI classes and native methods must not be stripped or renamed
-keep class com.k2fsa.sherpa.onnx.** { *; }
-dontwarn com.k2fsa.sherpa.onnx.**

# TinyASR JNI bridge methods and callbacks must not be stripped or renamed
-keep class com.siam38.livesubpro.speech.TinyAsrNative { *; }

# Moshi Kotlin reflection adapters for API/data models
-keep class kotlin.Metadata { *; }
-keepclassmembers class * {
    @com.squareup.moshi.Json <fields>;
}
-keep class com.siam38.livesubpro.translation.LibreLanguage { *; }
-keep class com.siam38.livesubpro.translation.TranslateRequest { *; }
-keep class com.siam38.livesubpro.translation.TranslateResponse { *; }

# Retrofit service interfaces
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations

# OkHttp optional platform classes
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
