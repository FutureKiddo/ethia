package com.nocheconfy.ethia.pc

import com.nocheconfy.ethia.logica.Habito
import com.nocheconfy.ethia.logica.Recordatorios
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.awt.MenuItem
import java.awt.PopupMenu
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.image.BufferedImage
import java.io.File
import java.io.RandomAccessFile
import java.nio.channels.FileLock
import java.nio.file.FileSystems
import java.nio.file.StandardWatchEventKinds
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import javax.imageio.ImageIO
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip
import javax.sound.sampled.FloatControl
import kotlin.concurrent.thread

/** Los sonidos del móvil (app/src/main/res/raw/k_*.wav), muy bajitos. Si el PC no puede, no suena y ya. */
object Sonidos {
    var activos = true
    private val clips = HashMap<String, Clip>()

    fun oir(nombre: String) {
        if (!activos || System.getProperty("java.awt.headless") == "true") return
        thread(isDaemon = true) {
            runCatching {
                val clip = synchronized(clips) {
                    clips.getOrPut(nombre) {
                        val bytes = Sonidos::class.java.getResourceAsStream("/k_$nombre.wav")!!.use { it.readBytes() }
                        AudioSystem.getClip().apply {
                            open(AudioSystem.getAudioInputStream(bytes.inputStream()))
                            (getControl(FloatControl.Type.MASTER_GAIN) as? FloatControl)?.value = -12f
                        }
                    }
                }
                clip.stop(); clip.framePosition = 0; clip.start()
            }
        }
    }
}

/**
 * Los avisos en Windows: cada minuto mira qué toca avisar (lo mismo que el móvil, Recordatorios.pendientesA) y lo
 * que dejaste para luego. [enviar] los saca por la bandeja (la notificación de Windows de siempre).
 */
class AvisosPc(private val e: Estado, private val activos: () -> Boolean, private val enviar: (titulo: String, texto: String, habito: Habito) -> Unit) {
    /** El último del que se avisó (al pulsar la notificación, se abre Ethia en él). */
    @Volatile var ultimo: String? = null
    private val avisados = HashSet<String>()

    fun arrancar(alcance: CoroutineScope) {
        alcance.launch(Dispatchers.Default) {
            while (true) {
                val ahora = LocalDateTime.now()
                // al empezar cada minuto (y si el PC estaba dormido, en cuanto despierta)
                delay(60_000L - (ahora.second * 1000L + ahora.nano / 1_000_000L) + 200L)
                val minuto = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES)
                withContext(Dispatchers.Main) { revisar(minuto) }
            }
        }
    }

    fun revisar(minuto: LocalDateTime) {
        if (!activos()) return
        val libro = e.libro
        val toca = Recordatorios.pendientesA(libro, minuto).toMutableList()
        // lo de «luego», si ya es la hora y sigue sin hacer
        for ((id, cuando) in e.luego.toMap()) {
            if (cuando.isAfter(minuto)) continue
            e.luego.remove(id)
            val h = libro.habito(id) ?: continue
            if (!h.cumple(libro.valor(h.id, minuto.toLocalDate())) && h !in toca) toca += h
        }
        for (h in toca) {
            if (!avisados.add(h.id + "@" + minuto)) continue
            ultimo = h.id
            enviar(h.nombre, Recordatorios.texto(h, libro, minuto.toLocalDate()), h)
        }
        if (avisados.size > 500) avisados.clear()
    }
}

/**
 * Una sola Ethia a la vez: la primera se queda con ethia.lock; si la abres otra vez, la nueva deja un
 * «abrir» en la carpeta y se cierra, y la que ya estaba enseña su ventana.
 */
object UnaSola {
    private var cerrojo: FileLock? = null

    /** True si somos la primera. [alPedirAbrir] se llama (en otro hilo) cuando otra Ethia pide que salga la ventana. */
    fun conseguir(carpeta: File, alPedirAbrir: () -> Unit): Boolean {
        carpeta.mkdirs()
        val canal = RandomAccessFile(File(carpeta, "ethia.lock"), "rw").channel
        cerrojo = runCatching { canal.tryLock() }.getOrNull()
        val senal = File(carpeta, "abrir")
        if (cerrojo == null) {
            runCatching { senal.writeText(System.currentTimeMillis().toString()) }
            return false
        }
        senal.delete()
        thread(isDaemon = true, name = "ethia-una-sola") {
            runCatching {
                val vigia = FileSystems.getDefault().newWatchService()
                carpeta.toPath().register(vigia, StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_MODIFY)
                while (true) {
                    val k = vigia.take()
                    val pedido = k.pollEvents().any { it.context().toString() == "abrir" }
                    k.reset()
                    if (pedido) { senal.delete(); alPedirAbrir() }
                }
            }
        }
        return true
    }
}

/** «Abrir con Windows»: una entrada en HKCU\…\Run con Ethia.exe --escondida (solo con Ethia instalada). */
object ConWindows {
    private const val RUN = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run"

    /** El Ethia.exe instalado (lo pone el lanzador de jpackage); null si se ejecuta desde Gradle. */
    val exe: String? get() = System.getProperty("jpackage.app-path")?.takeIf { File(it).exists() }

    fun activado(): Boolean = exe != null && runCatching {
        val p = ProcessBuilder("reg", "query", RUN, "/v", "Ethia").redirectErrorStream(true).start()
        p.inputStream.bufferedReader().readText().contains("Ethia") && p.waitFor() == 0
    }.getOrDefault(false)

    /** ¿Kosmia (la de antes) arranca con Windows? (su valor «Kosmia» en Run). */
    fun kosmiaArranca(): Boolean = runCatching {
        val p = ProcessBuilder("reg", "query", RUN, "/v", "Kosmia").redirectErrorStream(true).start()
        val salida = p.inputStream.bufferedReader().readText()
        p.waitFor() == 0 && salida.contains("Kosmia")
    }.getOrDefault(false)

    /** Quita el arranque de Kosmia (solo su valor en Run; la desinstala Ágora o tú). */
    fun quitarElDeKosmia(): Boolean = runCatching {
        ProcessBuilder("reg", "delete", RUN, "/v", "Kosmia", "/f").redirectErrorStream(true).start().waitFor() == 0
    }.getOrDefault(false)

    fun poner(si: Boolean): Boolean = runCatching {
        val ruta = exe ?: return false
        val orden = if (si) listOf("reg", "add", RUN, "/v", "Ethia", "/t", "REG_SZ", "/d", "\"$ruta\" --escondida", "/f")
        else listOf("reg", "delete", RUN, "/v", "Ethia", "/f")
        ProcessBuilder(orden).redirectErrorStream(true).start().waitFor() == 0
    }.getOrDefault(false)
}

/** Elegir un archivo para traer o dónde guardar una copia (los cuadros de siempre de Windows). */
object Archivos {
    fun abrir(padre: Frame?): File? {
        val d = FileDialog(padre, "Traer una copia de Ethia o de Glaux", FileDialog.LOAD)
        d.file = "*.json"
        d.isVisible = true
        return d.file?.let { File(d.directory, it) }
    }

    fun guardar(padre: Frame?, nombre: String): File? {
        val d = FileDialog(padre, "Guardar una copia de Ethia", FileDialog.SAVE)
        d.file = nombre
        d.isVisible = true
        return d.file?.let { File(d.directory, if (it.endsWith(".json")) it else "$it.json") }
    }

    /** Lo que se puede leer de un archivo arrastrado o elegido (como mucho 8 MB, como en el móvil). */
    fun leer(f: File): String? = runCatching { if (f.length() in 1..8L * 1024 * 1024) f.readText() else null }.getOrNull()
}

/**
 * El icono junto al reloj (AWT a mano, no el Tray de Compose: así un solo clic abre la ventana). Clic derecho:
 * abrir, marcar lo siguiente, sincronizar y salir. También saca los avisos (la notificación de Windows de siempre);
 * al pulsar uno se abre Ethia.
 */
class BandejaPc(imagen: BufferedImage?, private val alAbrir: () -> Unit, alHecho: () -> Unit, alSincronizar: () -> Unit, alSalir: () -> Unit) {
    private val abrir = MenuItem("Abrir Ethia").apply { addActionListener { alAbrir() } }
    private val hecho = MenuItem("Hecho: lo siguiente").apply { addActionListener { alHecho() } }
    private val sincro = MenuItem("Sincronizar ahora").apply { addActionListener { alSincronizar() } }
    private val salir = MenuItem("Salir de Ethia").apply { addActionListener { alSalir() } }
    private val icono: TrayIcon? = if (imagen == null || GraphicsEnvironment.isHeadless() || !SystemTray.isSupported()) null else
        TrayIcon(imagen, "Ethia", PopupMenu().apply { add(abrir); addSeparator(); add(hecho); add(sincro); addSeparator(); add(salir) }).apply {
            isImageAutoSize = true
            addActionListener { alAbrir() }   // el doble clic y el clic en un aviso
            addMouseListener(object : MouseAdapter() {
                override fun mouseClicked(ev: MouseEvent) { if (ev.button == MouseEvent.BUTTON1 && ev.clickCount == 1) alAbrir() }
            })
        }
    private var puesta = false

    fun poner(si: Boolean) {
        val i = icono ?: return
        if (si == puesta) return
        runCatching { if (si) SystemTray.getSystemTray().add(i) else SystemTray.getSystemTray().remove(i) }.onSuccess { puesta = si }
    }

    /** Lo que dice al pasar el ratón y lo que marca «Hecho: …» (null: no queda nada hoy). */
    fun actualizar(resumen: String, siguiente: String?, conCasa: Boolean) {
        icono?.toolTip = resumen
        hecho.label = if (siguiente != null) "Hecho: $siguiente" else "Nada pendiente hoy"
        hecho.isEnabled = siguiente != null
        sincro.isEnabled = conCasa
    }

    /** Un aviso de Windows. False si no se ha podido (sin bandeja). */
    fun avisar(titulo: String, texto: String): Boolean {
        val i = icono ?: return false
        if (!puesta) poner(true)
        return runCatching { i.displayMessage(titulo, texto, TrayIcon.MessageType.NONE) }.isSuccess
    }

    companion object {
        /** El icono de Ethia (el brote turquesa sobre negro) de los recursos. */
        fun imagen(): BufferedImage? = runCatching { BandejaPc::class.java.getResourceAsStream("/icono.png")!!.use { ImageIO.read(it) } }.getOrNull()
    }
}
