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

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# --- Google Mobile Ads (AdMob) ---
-keep class com.google.android.gms.ads.** { *; }
-keep class com.google.android.gms.ads.identifier.** { *; }
-keep class com.google.ads.** { *; }
-keep public class com.google.android.gms.common.GooglePlayServicesUtil { *; }
-keep public class com.google.android.gms.common.GoogleApiAvailability { *; }

# --- Firebase ---
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.measurement.** { *; }
-keepnames class com.google.firebase.FirebaseApp { *; }
-keepnames class com.google.firebase.FirebaseOptions { *; }

# --- Play Billing ---
-keep class com.android.billingclient.api.** { *; }

# --- Retrofit / Moshi / OkHttp ---
-keep class com.squareup.moshi.** { *; }
-keep class okhttp3.** { *; }
-keep interface retrofit2.** { *; }

# --- Keep model classes used across reflection/serialization ---
-keep class com.example.data.model.** { *; }
-keep class com.example.billing.** { *; }
