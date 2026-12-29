# Taraqqub release shrinker / R8 protection rules

# Keep Firebase Firestore data models annotated with @Keep
-keepattributes *Annotation*,Signature
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class com.example.data.model.** { *; }

# Keep Google Credential Manager & Play Services ID tokens
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Suppress optional OkHttp Conscrypt / OpenJSSE warnings
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.bouncycastle.**

# Strip verbose debug logs in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
