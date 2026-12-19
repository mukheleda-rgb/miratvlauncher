# MIRA TV Launcher — ProGuard / R8 Keep Rules

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.mokhalad.miratvlauncher.**$$serializer { *; }
-keepclassmembers class com.mokhalad.miratvlauncher.** {
    *** Companion;
}
-keepclasseswithmembers class com.mokhalad.miratvlauncher.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Android AccessibilityService & BroadcastReceivers
-keep public class com.mokhalad.miratvlauncher.overlay.MiraAccessibilityService { *; }
-keep public class com.mokhalad.miratvlauncher.system.BootReceiver { *; }

# Keep Compose TV classes
-dontwarn androidx.tv.**
