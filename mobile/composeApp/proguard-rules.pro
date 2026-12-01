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
-keep,includedescriptorclasses class com.adventdigital.hisword.**$$serializer { *; }
-keepclassmembers class com.adventdigital.hisword.** { *** Companion; }
-keepclasseswithmembers class com.adventdigital.hisword.** { kotlinx.serialization.KSerializer serializer(...); }

# SQLDelight
-keep class app.cash.sqldelight.** { *; }
-keep class com.adventdigital.hisword.data.local.** { *; }

# Koin DI
-keep class org.koin.** { *; }
-keepclassmembers class * {
    @org.koin.** *;
}

# WorkManager & Background Sync
-keep class com.adventdigital.hisword.data.sync.** { *; }
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# AndroidX Credentials & Google Sign-In & Play Billing
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn com.google.android.libraries.identity.googleid.**
-keep class com.android.billingclient.api.** { *; }

# Voyager Navigation Screens (Parcelable / Serializable)
-keep class com.adventdigital.hisword.ui.screens.** { *; }

# Jetpack Glance AppWidget & VOTD Worker
-keep class com.adventdigital.hisword.ui.widget.** { *; }
-dontwarn androidx.glance.**

# Sentry Android SDK
-keep class io.sentry.** { *; }
-dontwarn io.sentry.**
