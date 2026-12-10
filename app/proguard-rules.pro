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

# Dagger / Hilt & EntryPoints
-keep class dagger.hilt.** { *; }
-keep class com.sonorastream.app.**_HiltComponents* { *; }
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keep @dagger.hilt.android.lifecycle.HiltViewModel class * { *; }
-keepclassmembers class * {
    @javax.inject.Inject <init>(...);
}

# Google Cast & MediaRouter
-keep class com.google.android.gms.cast.** { *; }
-keep class androidx.media3.cast.** { *; }
-keep class androidx.media3.cast.DefaultCastOptionsProvider { *; }
-keep class androidx.mediarouter.** { *; }
-keep class androidx.mediarouter.media.MediaTransferReceiver { *; }
-dontwarn com.google.android.gms.cast.**
-dontwarn androidx.mediarouter.**

# WorkManager Workers & EntryPoints
-keep class androidx.work.** { *; }
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.sonorastream.app.data.worker.** { *; }

# Android Auto / CarConnection
-keep class androidx.car.app.** { *; }
-dontwarn androidx.car.app.**


