
# sqlcipher-android registriert seine JNI-Methoden über Klassen-/Methodennamen. Die AAR bringt diese
# Regeln als consumer-rules mit; hier zusätzlich festgehalten (wie in Nachrichten), damit ein Update
# der Lib ohne Consumer-Regeln nicht still zu einem Absturz beim Öffnen der Datenbank im Release führt.
-keep,includedescriptorclasses class net.zetetic.database.** { *; }
-keep,includedescriptorclasses interface net.zetetic.database.** { *; }
-keepclasseswithmembernames class net.zetetic.database.** { native <methods>; }
-dontwarn net.zetetic.database.**

# BouncyCastle: Provider und Algorithmen werden per Reflection über Klassennamen geladen.
-keep class org.bouncycastle.** { *; }
-dontwarn org.bouncycastle.**

# Tesseract4Android registriert JNI-Methoden über Namen.
-keep class com.googlecode.tesseract.android.** { *; }

# OpenCV: JNI-Brücke über Klassen-/Methodennamen.
-keep class org.opencv.** { *; }

# kotlinx.serialization (Vault-Backup): generierte Serializer behalten.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
