# Keep accessibility service entry point
-keep class com.stablehand.shakeguard.accessibility.** { *; }
-keep class com.stablehand.shakeguard.sensor.BootReceiver { *; }

# Keep json models if any are serialized reflectively (none currently)
-dontwarn org.jetbrains.annotations.**
