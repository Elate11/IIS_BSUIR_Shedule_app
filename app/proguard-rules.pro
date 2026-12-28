# Keep Kotlin metadata & generic signatures for Gson and Compose
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Keep all app DTOs / models used with Gson serialization/deserialization
-keep class com.example.schedule.** { *; }

# Gson TypeToken and reflection safety
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken
-keep public class * implements java.lang.reflect.Type

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Coil
-dontwarn coil.**

-keep class com.example.schedule.ScheduleApplication { *; }

-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_** { *; }
-dontwarn com.google.mlkit.**
