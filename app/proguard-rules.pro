#-keepattributes SourceFile,LineNumberTable        # Keep file names and line numbers.

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# Keep raw resources
#-keep public class * extends java.lang.Exception  # Optional: Keep custom exceptions.


-keepclassmembers class * extends com.google.protobuf.GeneratedMessageLite {
    <fields>;
}

-dontwarn com.google.android.gms.common.annotation.NoNullnessRewrite

-keep class com.google.android.gms.internal.mlkit_vision_mediapipe.** {
    <fields>;
    <methods>;
}
-keep class com.google.mlkit.vision.mediapipe.** {
    <fields>;
    <methods>;
}
-keep class com.google.mlkit.vision.pose.** {
    <fields>;
    <methods>;
}
-keep interface com.coolApps.MultipleAlarmClock.data.mission.PoseAnalyzerProvider {
    *;
}
-keep class * implements com.coolApps.MultipleAlarmClock.data.mission.PoseAnalyzerProvider {
    <init>();
}
