import java.time.Duration
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// La clave de firma propia (si está). Sin ella, la versión final se firma con la de depuración.
val clave = Properties().apply {
    val f = rootProject.file("key.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.nocheconfy.kosmia"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.nocheconfy.kosmia"
        minSdk = 29
        targetSdk = 36
        versionCode = 3
        versionName = "0.2.1"
    }

    signingConfigs {
        create("propia") {
            if (!clave.isEmpty) {
                storeFile = file(clave.getProperty("storeFile"))
                storePassword = clave.getProperty("storePassword")
                keyAlias = clave.getProperty("keyAlias")
                keyPassword = clave.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName(if (clave.isEmpty) "debug" else "propia")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        // Robolectric necesita los recursos (fuentes, sonidos) para pintar las pantallas de verdad.
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.systemProperty("roborazzi.test.record", "true")
            it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
            it.maxHeapSize = "1200m"
            it.jvmArgs("-XX:MaxMetaspaceSize=512m")
            // red de seguridad: si una prueba se cuelga, la tanda se corta en vez de quedarse horas
            it.timeout.set(Duration.ofMinutes(45))
            // cada clase en su propio proceso: lo que deja una (memoria, hilos) no frena a la siguiente
            it.forkEvery = 1
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

dependencies {
    val compose = "1.11.0-beta02"
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose-android:2.10.0")
    implementation("androidx.compose.ui:ui-android:$compose")
    implementation("androidx.compose.foundation:foundation-android:$compose")
    implementation("androidx.compose.animation:animation-android:$compose")
    // Formas que se transforman (el aro que se vuelve sello): las de Material 3 Expressive.
    implementation("androidx.graphics:graphics-shapes-android:1.1.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    // Sincronizar con la casa cada rato aunque la app esté cerrada.
    implementation("androidx.work:work-runtime-ktx:2.11.2")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20180813")
    // Capturas de cada pantalla y de cada fotograma de las animaciones, sin móvil (Robolectric + Roborazzi).
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.83.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.83.0")
    testImplementation("androidx.compose.ui:ui-test-junit4-android:$compose")
    debugImplementation("androidx.compose.ui:ui-test-manifest:$compose")
}
