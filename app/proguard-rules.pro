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

# Preserve line number information for readable crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve annotations and generic signatures for Firestore & serialization
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep all Firestore & domain data models (required for toObject / @DocumentId / @ServerTimestamp)
-keep class com.example.data.model.** { *; }
-keepclassmembers class com.example.data.model.** {
    <fields>;
    <init>(...);
}

# Keep @Keep annotated classes and members
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Firebase Firestore / Auth / AI Logic
-dontwarn com.google.firebase.**
-keep class com.google.firebase.firestore.DocumentId { *; }
-keep class com.google.firebase.firestore.ServerTimestamp { *; }
-keep class com.google.firebase.firestore.IgnoreExtraProperties { *; }

# Jetpack Credential Manager & Google Identity
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# OkHttp / Retrofit / Moshi
-dontwarn okhttp3.**
-dontwarn okio.**
-keepclassmembers class * {
    @com.squareup.moshi.Json *;
}

