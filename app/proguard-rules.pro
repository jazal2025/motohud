# Mantener todas las clases del paquete propio
-keep class com.motohud.** { *; }

# Coroutines
-dontwarn kotlinx.coroutines.**
-keep class kotlinx.coroutines.** { *; }

# Compose
-dontwarn androidx.compose.**

# JPX (parser GPX)
-dontwarn io.jenetics.jpx.**
-keep class io.jenetics.jpx.** { *; }

# StAX (XML pull parser usado por JPX)
-dontwarn javax.xml.stream.**

# TextToSpeech
-keep class android.speech.tts.** { *; }
