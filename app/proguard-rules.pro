-keep class com.google.mediapipe.** { *; }
-dontwarn com.google.mediapipe.**
-dontwarn com.google.mlkit.**
# ml kit finds registrars by name + calls no-arg ctor ; r8 full mode rm ctor -> `NoSuchMethodException` -> gemini nano = unavailable
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
