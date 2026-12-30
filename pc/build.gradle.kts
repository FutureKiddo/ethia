// Ethia para el PC (Compose para escritorio). La lógica es LA MISMA que la del móvil: se compila desde
// ../app/src/main/java (logica/, los textos y cálculos de la interfaz, los iconos y los colores), sin copiarla.
// Lo propio del PC va en src/main/kotlin (com.nocheconfy.ethia.pc). Se lanza con  ..\gradlew -p pc run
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
    "com/nocheconfy/ethia/logica/**",
    "com/nocheconfy/ethia/ui/Calculos.kt",
    "com/nocheconfy/ethia/ui/Demo.kt",
    "com/nocheconfy/ethia/ui/tema/Iconos.kt",
    "com/nocheconfy/ethia/ui/tema/Colores.kt",
    // la casa (Supabase «eco»): Eco.kt ya no sabe de Android; el móvil le da sus SharedPreferences y el PC un archivo
    "com/nocheconfy/ethia/eco/Eco.kt",
    "com/nocheconfy/ethia/eco/Libreta.kt",
)

kotlin {
    compilerOptions { jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17 }
    sourceSets["main"].kotlin.apply {
        srcDirs("src/main/kotlin", "../app/src/main/java")
        include("com/nocheconfy/ethia/pc/**")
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
    // la mudanza desde Kosmia para Windows (MudanzaPcTest)
    testImplementation("junit:junit:4.13.2")
}

tasks.test { useJUnit() }

compose.desktop {
    application {
        mainClass = "com.nocheconfy.ethia.pc.MainKt"
        jvmArgs += listOf("-Xmx256m", "-Dfile.encoding=UTF-8")
        nativeDistributions {
            // lo que necesita de Java: las conexiones seguras con la casa (crypto.ec; crypto.mscapi: los certificados de
            // Windows), los cuadros de abrir y guardar (desktop), JNA (unsupported) y las fechas en español (localedata:
            // sin él salen «Wed, 23 de Dec»)
            modules("java.desktop", "java.logging", "java.naming", "jdk.crypto.ec", "jdk.crypto.mscapi", "jdk.unsupported", "jdk.accessibility", "jdk.localedata")
            targetFormats(TargetFormat.Msi, TargetFormat.Exe)
            packageName = "Ethia"
            packageVersion = "0.4.0"
            vendor = "Noche Confy"
            windows {
                iconFile.set(project.file("icono.ico"))
                menuGroup = "Noche Confy"
                menu = true
                shortcut = true
                perUserInstall = true
                // el suyo, distinto del de Kosmia (3c6f1d52-…): son dos apps
                upgradeUuid = "cfdeb700-78d8-4e47-b875-84e3d88b94c1"
            }
        }
    }
}

// Las capturas sin ventana (no tapa nada de lo que tengas abierto):  ..\gradlew -p pc capturas [-Pver=hoy,semana]
tasks.register<JavaExec>("capturas") {
    dependsOn("classes")
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.nocheconfy.ethia.pc.MainKt")
    val ver = providers.gradleProperty("ver").orNull
    args(listOfNotNull("--captura=" + layout.buildDirectory.dir("capturas").get().asFile.path, ver?.let { "--ver=$it" }))
    jvmArgs("-Dfile.encoding=UTF-8", "-Xmx512m", "-Djava.awt.headless=true")
}
