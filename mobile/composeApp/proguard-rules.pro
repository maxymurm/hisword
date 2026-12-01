# Default ProGuard / R8 rules for HisWord (Android Release)
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keepattributes SourceFile, LineNumberTable

# Ktor & OkHttp
-keep class io.ktor.** { *; }
-dontwarn io.ktor.**
-dontwarn okhttp3.**
-dontwarn okio.**

# Kotlinx Serialization
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class org.androidbible.**$$serializer { *; }
-keepclassmembers class org.androidbible.** { *** Companion; }
-keepclasseswithmembers class org.androidbible.** { kotlinx.serialization.KSerializer serializer(...); }

# SQLDelight
-keep class app.cash.sqldelight.** { *; }
-keep class org.androidbible.data.local.** { *; }

# Koin DI
-keep class org.koin.** { *; }
-keepclassmembers class * {
    @org.koin.** *;
}

# WorkManager & Background Sync
-keep class org.androidbible.data.sync.** { *; }
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# AndroidX Credentials & Google Sign-In
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn com.google.android.libraries.identity.googleid.**

# Voyager Navigation Screens (Parcelable / Serializable)
-keep class org.androidbible.ui.screens.** { *; }
