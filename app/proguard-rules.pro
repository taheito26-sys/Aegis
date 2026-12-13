# Keep the device admin receiver, referenced only from the manifest.
-keep class com.taha.aegis.admin.** { *; }
-keep class com.taha.aegis.applock.** { *; }

# Kotlin metadata used by reflection-free code is safe to strip, but keep
# coroutine internals referenced by Compose runtime.
-dontwarn org.jetbrains.annotations.**
