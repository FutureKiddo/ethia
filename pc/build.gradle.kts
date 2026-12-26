// Kosmia para el PC (Compose para escritorio). La lógica es LA MISMA que la del móvil: se compila desde
// ../app/src/main/java (logica/, los textos y cálculos de la interfaz, los iconos y los colores), sin copiarla.
// Lo propio del PC va en src/main/kotlin (com.nocheconfy.kosmia.pc). Se lanza con  ..\gradlew -p pc run
import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

/** Lo del móvil que también usa el PC (nada de Android dentro). */
val compartido = listOf(
    "com/nocheconfy/kosmia/logica/**",
    "com/nocheconfy/kosmia/ui/Calculos.kt",
    "com/nocheconfy/kosmia/ui/Demo.kt",
    "com/nocheconfy/kosmia/ui/tema/Iconos.kt",
    "com/nocheconfy/kosmia/ui/tema/Colores.kt",
    // la casa (Supabase «eco»): Eco.kt ya no sabe de Android; el móvil le da sus SharedPreferences y el PC un archivo
    "com/nocheconfy/kosmia/eco/Eco.kt",
    "com/nocheconfy/kosmia/eco/Libreta.kt",
)

kotlin {
    compilerOptions { jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17 }
    sourceSets["main"].kotlin.apply {
        srcDirs("src/main/kotlin", "../app/src/main/java")
        include("com/nocheconfy/kosmia/pc/**")
        include(compartido)
    }
}

// las fuentes y los sonidos, los mismos del móvil (Inter e Inter Tight; k_*.wav)
sourceSets["main"].resources.srcDirs("../app/src/main/res/font", "../app/src/main/res/raw")   // (src/main/resources ya va de serie)

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.foundation)
    implementation(compose.animation)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")
    // el móvil trae org.json dentro de Android; en el PC va aparte (Sincro y la casa lo usan)
    implementation("org.json:json:20240303")
    // la barra de título oscura de Windows 11 (DwmSetWindowAttribute), como en Apolus
    implementation("net.java.dev.jna:jna:5.15.0")
}

compose.desktop {
    application {
        mainClass = "com.nocheconfy.kosmia.pc.MainKt"
        jvmArgs += listOf("-Xmx256m", "-Dfile.encoding=UTF-8")
        nativeDistributions {
            // lo que necesita de Java: las conexiones seguras con la casa (crypto.ec; crypto.mscapi: los certificados de
            // Windows), los cuadros de abrir y guardar (desktop), JNA (unsupported) y las fechas en español (localedata:
            // sin él salen «Wed, 23 de Dec»)
            modules("java.desktop", "java.logging", "java.naming", "jdk.crypto.ec", "jdk.crypto.mscapi", "jdk.unsupported", "jdk.accessibility", "jdk.localedata")
            targetFormats(TargetFormat.Msi, TargetFormat.Exe)
            packageName = "Kosmia"
            packageVersion = "0.3.0"
            vendor = "Noche Confy"
            windows {
                iconFile.set(project.file("icono.ico"))
                menuGroup = "Noche Confy"
                menu = true
                shortcut = true
                perUserInstall = true
                upgradeUuid = "3c6f1d52-8e4b-4a7a-b1f0-5d2e9a7c4b18"
            }
        }
    }
}

// Las capturas sin ventana (no tapa nada de lo que tengas abierto):  ..\gradlew -p pc capturas [-Pver=hoy,semana]
tasks.register<JavaExec>("capturas") {
    dependsOn("classes")
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.nocheconfy.kosmia.pc.MainKt")
    val ver = providers.gradleProperty("ver").orNull
    args(listOfNotNull("--captura=" + layout.buildDirectory.dir("capturas").get().asFile.path, ver?.let { "--ver=$it" }))
    jvmArgs("-Dfile.encoding=UTF-8", "-Xmx512m", "-Djava.awt.headless=true")
}
