# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.sonorastream.app.data.remote.**$$serializer { *; }
-keepclassmembers class com.sonorastream.app.data.remote.** {
    *** Companion;
}
-keepclasseswithmembers class com.sonorastream.app.data.remote.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Retrofit2 & OkHttp3
-keepattributes Signature, Exceptions
-keep class com.sonorastream.app.data.remote.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**

# AndroidX Media3
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Room Entities & DAOs
-keep class com.sonorastream.app.data.local.** { *; }

# Jetpack Glance ActionCallback zero-arg constructors
-keep class * implements androidx.glance.appwidget.action.ActionCallback {
    public <init>();
}

