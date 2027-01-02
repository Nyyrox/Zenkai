-keep class com.zenkai.v2.data.** { *; }
-keep class com.zenkai.v2.security.** { *; }
-keep class com.zenkai.v2.ui.ZenkaiRoute** { *; }
-dontwarn kotlinx.serialization.**
-dontwarn io.ktor.**

# Strip debug/verbose/info logging in release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
}

# Media3 / ExoPlayer / OkHttpDataSource
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
-keep class okhttp3.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
