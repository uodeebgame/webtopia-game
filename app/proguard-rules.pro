# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Preserve line numbers & source attributes for readable release crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# --- Application Entry Points ---
-keep public class com.example.MainActivity { *; }

# --- Application classes (prevent R8 stripping/obfuscation in release builds) ---
-keep class com.example.** { *; }

# --- Google Mobile Ads (AdMob) & UMP Consent SDK ---
-keep class com.google.android.gms.ads.** { *; }
-keep class com.google.android.gms.ads.identifier.** { *; }
-keep class com.google.ads.** { *; }
-keep class com.google.android.ump.** { *; }
-keep public class com.google.android.gms.common.GooglePlayServicesUtil { *; }
-keep public class com.google.android.gms.common.GoogleApiAvailability { *; }

# --- Google Play Billing Library v8 ---
-keep class com.android.billingclient.** { *; }
-keep interface com.android.billingclient.** { *; }
-keep class com.android.vending.billing.** { *; }
-dontwarn com.android.billingclient.**

# --- Jetpack DataStore & Protobuf ---
-keep class androidx.datastore.** { *; }
-keep class * extends com.google.protobuf.GeneratedMessageLite { *; }
-keep class com.google.protobuf.** { *; }

# --- Kotlin Coroutines ---
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}
-dontwarn kotlinx.coroutines.**

# --- Jetpack Lifecycle, ViewModel & Navigation ---
-keep class androidx.lifecycle.** { *; }
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keep class * extends androidx.lifecycle.AndroidViewModel {
    <init>(...);
}
-keep class androidx.navigation.** { *; }

# --- App Models, Enums, Billing, Ads & Firebase Classes ---
-keep class com.example.data.model.** { *; }
-keep class com.example.data.cloud.** { *; }
-keep class com.example.billing.** { *; }
-keep class com.example.ads.** { *; }
-keepclassmembers class * extends java.lang.Enum {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

# --- WorkManager (required by androidx.startup InitializationProvider) ---
-keep class androidx.work.** { *; }
-keep class androidx.sqlite.db.** { *; }
-keepnames class androidx.work.impl.WorkDatabase { *; }

# --- Firebase Firestore, Auth & Credential Manager ---
-keepattributes *Annotation*
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @com.google.firebase.firestore.DocumentId *;
    @com.google.firebase.firestore.ServerTimestamp *;
    @com.google.firebase.firestore.PropertyName *;
}
-keep class com.google.firebase.** { *; }
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn com.google.firebase.**
-dontwarn androidx.credentials.**
