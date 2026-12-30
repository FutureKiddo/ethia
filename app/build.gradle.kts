import java.io.File
import java.time.Duration
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// La clave de firma propia (si está). Sin ella, la versión final se firma con la de depuración.
// Es la de Kosmia (AndroidKeys\Kosmia), con rotación desde la de depuración (firmarReleaseConRotacion, abajo):
// la 0.3.1 se instaló así encima de la 0.3.0, y Ethia y el puente van con la misma para que se reconozcan.
val clave = Properties().apply {
    val f = rootProject.file("key.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

// Kosmia ahora se llama Ethia, también por dentro: el paquete es com.nocheconfy.ethia (una app nueva para Android).
// La versión PUENTE es la última con el paquete de antes (com.nocheconfy.kosmia): se instala encima de la Kosmia
// que tengas, sigue funcionando igual y le da todos tus datos a Ethia (mudanza/PuenteMudanza.kt). Cuando Ethia se
// los ha llevado, solo enseña «Ya usas Ethia» y el botón para quitarla. Se compila así:
//   gradlew :app:assembleRelease -Ppuente=true
val puente: Boolean = (project.findProperty("puente") as String?) == "true"

android {
    // El paquete del código es el nuevo en las dos versiones.
    namespace = "com.nocheconfy.ethia"
    compileSdk = 36

    defaultConfig {
        applicationId = if (puente) "com.nocheconfy.kosmia" else "com.nocheconfy.ethia"
        minSdk = 29
        targetSdk = 36
        // el puente: la Kosmia 0.3.1 era la 5; Ethia empieza por encima de los dos
        versionCode = if (puente) 6 else 7
        versionName = if (puente) "0.3.2" else "0.4.0"
        // mientras estén las dos, no hay dos iconos iguales: el puente se queda con el de Kosmia
        resValue("string", "app_name", if (puente) "Ethia (antes)" else "Ethia")
        manifestPlaceholders["icono"] = if (puente) "@mipmap/ic_kosmia" else "@mipmap/ic_launcher"
        manifestPlaceholders["iconoRedondo"] = if (puente) "@mipmap/ic_kosmia" else "@mipmap/ic_launcher_round"
        manifestPlaceholders["puente"] = puente.toString()
        buildConfigField("boolean", "PUENTE", puente.toString())
    }

    signingConfigs {
        create("propia") {
            if (!clave.isEmpty) {
                storeFile = file(clave.getProperty("storeFile"))
                storeType = clave.getProperty("storeType")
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
        buildConfig = true
        // el nombre de la app sale de resValue: «Ethia», o «Ethia (antes)» en el puente
        resValues = true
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


// La firma v3 con rotación (como Iridia): el APK lleva la cadena «Android Debug → Kosmia Release» (kosmia-lineage.bin),
// así Android acepta la actualización aunque lo instalado se firmara con la clave de depuración. Se hace con apksigner
// después de empaquetar; las contraseñas van por variables de entorno, nunca en la línea de órdenes.
val firmarReleaseConRotacion = tasks.register("firmarReleaseConRotacion") {
    val apkRelease = layout.buildDirectory.file("outputs/apk/release/app-release.apk")

    doLast {
        check(!clave.isEmpty) { "Falta key.properties: no se puede firmar el APK release con rotación." }

        val keystore = rootProject.file(checkNotNull(clave.getProperty("storeFile")))
        val lineage = File(checkNotNull(clave.getProperty("lineageFile")))
        val debugKeystore = File(System.getProperty("user.home"), ".android/debug.keystore")
        val buildTools = File(android.sdkDirectory, "build-tools/${android.buildToolsVersion}")
        val apksigner = File(buildTools, "lib/apksigner.jar")
        val java = File(System.getProperty("java.home"), "bin/java.exe")
        val apk = apkRelease.get().asFile
        val rotado = File(apk.parentFile, "app-release-rotado.apk")

        check(keystore.isFile) { "No se encuentra el almacén de la clave (la de Kosmia, que firma Ethia): $keystore" }
        check(lineage.isFile) { "No se encuentra la cadena de rotación: $lineage" }
        check(debugKeystore.isFile) { "No se encuentra la clave antigua de Android Debug: $debugKeystore" }
        check(apksigner.isFile) { "No se encuentra apksigner: $apksigner" }
        check(java.isFile) { "No se encuentra Java: $java" }
        check(apk.isFile) { "No se encuentra el APK release: $apk" }
        check(!rotado.exists() || rotado.delete()) { "No se pudo retirar el APK temporal anterior." }

        val firmar = listOf(
            java.absolutePath, "-jar", apksigner.absolutePath, "sign",
            "--ks", debugKeystore.absolutePath, "--ks-key-alias", "androiddebugkey",
            "--ks-pass", "pass:android", "--key-pass", "pass:android",
            "--next-signer",
            "--ks", keystore.absolutePath, "--ks-key-alias", checkNotNull(clave.getProperty("keyAlias")),
            "--ks-pass", "env:KOSMIA_STORE_PASS", "--key-pass", "env:KOSMIA_KEY_PASS",
            "--lineage", lineage.absolutePath,
            "--rotation-min-sdk-version", "29",
            "--v4-signing-enabled", "false",
            "--out", rotado.absolutePath,
            apk.absolutePath,
        )

        fun ejecutar(argumentos: List<String>, entorno: Map<String, String> = emptyMap()): Int {
            val proceso = ProcessBuilder(argumentos).directory(rootProject.projectDir)
            proceso.environment().putAll(entorno)
            proceso.inheritIO()
            return proceso.start().waitFor()
        }

        check(
            ejecutar(
                firmar,
                mapOf(
                    "KOSMIA_STORE_PASS" to checkNotNull(clave.getProperty("storePassword")),
                    "KOSMIA_KEY_PASS" to checkNotNull(clave.getProperty("keyPassword")),
                ),
            ) == 0,
        ) { "apksigner no pudo firmar el APK con la rotación." }

        val comprobar = listOf(
            java.absolutePath, "-jar", apksigner.absolutePath, "verify",
            "--verbose", "--print-certs", "--min-sdk-version", "29", rotado.absolutePath,
        )
        check(ejecutar(comprobar) == 0) { "La firma rotada no pasó la verificación de apksigner." }
        rotado.copyTo(apk, overwrite = true)
        check(rotado.delete()) { "No se pudo retirar el APK temporal rotado." }
        File(rotado.parentFile, "${rotado.name}.idsig").delete()
    }
}

tasks.configureEach {
    // Sin key.properties (un clon del repositorio) no hay rotación: la versión final queda con la de depuración.
    if (!clave.isEmpty && name == "packageRelease") finalizedBy(firmarReleaseConRotacion)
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
