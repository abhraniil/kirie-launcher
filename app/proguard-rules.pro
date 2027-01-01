# Kirie uses reflection for one optional feature: opening the notification shade
# from the swipe-down gesture (StatusBarManager.expandNotificationsPanel, a framework
# class, so nothing in the app itself needs keeping).

# Offline voice: the JNI bridge (native/tinyasr/kirie_asr_jni.c) finds these methods by name.
-keepclasseswithmembernames class dev.kirie.launcher.voice.TinyAsrNative {
    native <methods>;
}
