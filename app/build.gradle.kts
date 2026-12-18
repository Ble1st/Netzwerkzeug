import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

// Release-Signing wird NICHT im Repo abgelegt (gleiches Muster wie die anderen Apps der Suite):
// Werte kommen aus Umgebungsvariablen oder einer lokalen, nicht eingecheckten keystore.properties.
val keystorePropertiesFile = rootProject.file("app/keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

fun releaseSigningValue(key: String): String? =
    System.getenv(key)?.takeIf { it.isNotBlank() }
        ?: keystoreProperties.getProperty(key)?.takeIf { it.isNotBlank() }

val releaseStorePath = releaseSigningValue("NETZWERKZEUG_KEYSTORE_PATH")
val releaseStorePassword = releaseSigningValue("NETZWERKZEUG_KEYSTORE_PASSWORD")
val releaseKeyAlias = releaseSigningValue("NETZWERKZEUG_KEY_ALIAS")
val releaseKeyPassword = releaseSigningValue("NETZWERKZEUG_KEY_PASSWORD")
val hasReleaseSigningSecrets = listOf(
    releaseStorePath,
    releaseStorePassword,
    releaseKeyAlias,
    releaseKeyPassword
).all { !it.isNullOrBlank() }

android {
    namespace = "de.ble1st.netzwerkzeug"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "de.ble1st.netzwerkzeug"
        minSdk = 35
        targetSdk = 37
        versionCode = 1
        versionName = "0.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // OpenCV und Tesseract bringen native Bibliotheken für alle ABIs mit – das Testgerät und
        // alle aktuellen Telefone sind arm64.
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    if (hasReleaseSigningSecrets) {
        signingConfigs {
            create("release") {
                storeFile = file(releaseStorePath!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            optimization {
                enable = true
            }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Reproduzierbar: keine Git-Revision im APK (META-INF/version-control-info.textproto).
            vcsInfo.include = false
            // Kein stiller Rückfall auf den Debug-Key: ohne Secrets bricht checkReleaseSigning ab.
            signingConfig = if (hasReleaseSigningSecrets) signingConfigs.getByName("release") else null
        }
    }
    // Sprache ist in der App umschaltbar: ein App Bundle darf die Sprachen deshalb nicht in
    // getrennte Splits legen, sonst fehlt die nicht installierte Sprache zur Laufzeit.
    bundle {
        language {
            enableSplit = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
    // F-Droid/Reproduzierbarkeit: kein verschlüsselter Abhängigkeits-Block im APK/Bundle.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            // BouncyCastle bringt Multi-Release-/OSGi-Metadaten mit, die sich gegenseitig überschreiben.
            excludes += "/META-INF/versions/9/OSGI-INF/MANIFEST.MF"
            // Jede BouncyCastle-JAR bringt dieselben Lizenzdateien mit.
            pickFirsts += "/META-INF/LICENSE.md"
            pickFirsts += "/META-INF/NOTICE.md"
        }
        jniLibs {
            // OpenCV und Tesseract4Android bringen je eine eigene libc++_shared.so mit – dieselbe
            // NDK-Laufzeit, Gradle weiß das nur nicht.
            pickFirsts += "**/libc++_shared.so"
        }
    }
}

val checkReleaseSigning = tasks.register("checkReleaseSigning") {
    val secretsPresent = hasReleaseSigningSecrets
    doLast {
        if (!secretsPresent) {
            throw GradleException(
                "Release-Signing fehlt: NETZWERKZEUG_KEYSTORE_PATH/_PASSWORD, NETZWERKZEUG_KEY_ALIAS/_PASSWORD " +
                    "als Umgebungsvariablen oder in app/keystore.properties setzen."
            )
        }
    }
}
tasks.matching { it.name == "preReleaseBuild" }.configureEach { dependsOn(checkReleaseSigning) }

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.sqlcipher.android)

    implementation(libs.bouncycastle.bcprov)
    implementation(libs.bouncycastle.bcpkix)
    implementation(libs.zxing.core)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.opencv)
    implementation(libs.tesseract4android)
    implementation(libs.androidx.work.runtime.ktx)

    debugImplementation(libs.androidx.ui.tooling)

    testImplementation(libs.junit)
}

// Lizenzen: LICENSE und THIRD-PARTY-NOTICES.md aus dem Repo-Wurzelverzeichnis als
// App-Assets bereitstellen (eine einzige Quelle im Repo); der Lizenzbildschirm
// unter Einstellungen zeigt sie an.
val lizenzVerzeichnis = layout.buildDirectory.dir("generated/lizenzen")
val kopiereLizenzen = tasks.register<Copy>("kopiereLizenzen") {
    from(rootProject.rootDir) {
        include("LICENSE", "THIRD-PARTY-NOTICES.md")
    }
    into(lizenzVerzeichnis)
}

android {
    sourceSets.getByName("main") {
        assets.srcDir(lizenzVerzeichnis.get())
    }
}

tasks.named("preBuild") {
    dependsOn(kopiereLizenzen)
}
