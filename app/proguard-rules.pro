# LoopCast R8 / ProGuard Release Optimization Rules

# Preserve line numbers for crash diagnostics while stripping original source paths
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Strip verbose/debug Android log calls in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Keep Kotlin Metadata only where required by Compose/Navigation reflection
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep App entry points and foreground services explicitly
-keep public class com.example.LoopCastApp { *; }
-keep public class com.example.MainActivity { *; }
-keep public class com.example.service.StudioPlaybackService { *; }
-keep public class com.example.service.RtmpBroadcastService { *; }

# Suppress optional Media3 / DataStore warnings that are safely unused
-dontwarn androidx.media3.**
-dontwarn com.google.errorprone.annotations.**
