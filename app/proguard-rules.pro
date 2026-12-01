# WatchPilot Commercial Release R8 Optimization & Minimal Keep Rules
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations

# Retrofit & OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}

# Moshi Codegen (all TMDB DTOs use @JsonClass(generateAdapter = true) with KSP adapters)
-keep,allowobfuscation @com.squareup.moshi.JsonClass class *
-keepclassmembers class * extends com.squareup.moshi.JsonAdapter {
    public <init>(com.squareup.moshi.Moshi);
}
-keepclassmembers,allowobfuscation class * {
    @com.squareup.moshi.Json <fields>;
}

# Room Database
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Strip verbose/debug/info logs from release DEX to shrink bytecode and reduce allocations
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Names that are stored in the database or sent to the server must not change
-keepclassmembers enum com.example.** { *; }
-keep class com.example.data.model.** { *; }
-keep class com.example.data.local.** { *; }

# TMDB and streaming API models read from JSON
-keep class com.example.data.remote.** { *; }

# Retrofit suspend functions keep their generic types under R8 full mode
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response

# Google sign-in through Credential Manager
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Readable crash reports
-keep public class * extends java.lang.Exception
