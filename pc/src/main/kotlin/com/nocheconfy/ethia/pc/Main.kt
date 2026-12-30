package com.nocheconfy.ethia.pc

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.awtTransferable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.nocheconfy.ethia.logica.Habito
import com.nocheconfy.ethia.logica.Progreso
import com.nocheconfy.ethia.logica.Sincro
import com.nocheconfy.ethia.ui.Calculos
import com.nocheconfy.ethia.ui.Demo
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.json.JSONObject
import java.awt.Dimension
import java.awt.datatransfer.DataFlavor
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.swing.SwingUtilities
import kotlin.coroutines.ContinuationInterceptor

/**
 * Ethia para Windows.
 * - Sin nada: la ventana, con tus hábitos de %APPDATA%\Noche Confy\Ethia (o de -Dethia.datos=<carpeta>).
 *   La primera vez se trae (COPIA) lo de Kosmia para Windows, si estaba (MudanzaPc.kt).
 * - `--escondida`: arranca solo en la bandeja (así la abre Windows al encender, si lo pides en Ajustes).
 * - `--arranque=on|off`: pone o quita «Abrir con Windows» y se cierra (lo usa el instalador).
 * - `--captura=<carpeta>`: dibuja las pantallas a PNG sin abrir ventana (con los datos inventados de Demo.kt, los
 *   mismos de las capturas del móvil): `--ver=hoy,una,habitos,semana,ajustes,hoy-media,…`. No guarda nada.
 */
fun main(args: Array<String>) {
    args.firstOrNull { it.startsWith("--captura=") }?.let { return captura(File(it.substringAfter('=')), args) }
    // el instalador común: su casilla «Abrir con Windows» (StartupArgs de instalador/ethia.json), sin abrir ventana.
    // En esa misma pasada se copian los datos de Kosmia para Windows (y su arranque), antes de que Ágora la quite.
    args.firstOrNull { it.startsWith("--arranque=") }?.let {
        val hecho = MudanzaPc.hacer(Almacen.carpetaPorDefecto())
        if (!MudanzaPc.heredarArranque(hecho)) ConWindows.poner(it.substringAfter('=') == "on")
        return
    }
    val escondida = "--escondida" in args
    // antes que nada en la carpeta de Ethia (Almacen ya escribe sus ajustes): lo de Kosmia, si no se trajo al instalar
    MudanzaPc.heredarArranque(MudanzaPc.hacer(Almacen.carpetaPorDefecto()))
    val almacen = Almacen()

    // una sola Ethia: si ya hay otra abierta, se le pide que enseñe su ventana y esta se cierra
    val pedido = mutableLongStateOf(0L)
    if (!UnaSola.conseguir(almacen.carpeta) { SwingUtilities.invokeLater { pedido.longValue++ } }) return

    // el reloj de la ventana: al cambiar de minuto (o de día) se vuelve a dibujar lo que depende de la hora
    val reloj = mutableLongStateOf(0L)
    val e = Estado(
        almacen.leer(),
        hoy = { reloj.longValue; LocalDate.now() },
        ahora = { reloj.longValue; LocalTime.now().withSecond(0).withNano(0) },
        dispositivo = almacen.ajustes.dispositivo,
    )
    val ajustes = almacen.ajustes
    e.opciones = Estado.Opciones(
        avisos = ajustes.avisos, bandeja = ajustes.bandeja, sonidos = ajustes.sonidos,
        arranque = ConWindows.activado(), puedeArrancar = ConWindows.exe != null,
    )
    Sonidos.activos = ajustes.sonidos

    // la primera vez que se ve la ventana tras traer lo de Kosmia (con la bandeja, se espera a abrirla)
    if (!escondida && MudanzaPc.avisoPendiente(almacen.carpeta)) {
        e.avisar(
            if (MudanzaPc.kosmiaAbierta()) "Tus hábitos de Kosmia ya están aquí. Cierra Kosmia en la bandeja: ya no hace falta"
            else "Tus hábitos de Kosmia ya están aquí, en Ethia",
            "Vale",
        ) {}
    }

    // guardar: en otro hilo y en orden (cada cambio, el libro entero; pesa poco)
    val guardador = Executors.newSingleThreadExecutor { r -> Thread(r, "ethia-guardar").apply { isDaemon = true } }
    val casa = CasaPc(e, almacen)
    e.alCambiar = { libro ->
        guardador.execute { runCatching { almacen.guardar(libro) } }
        if (!e.sinEmpujar) casa.pronto()
    }
    e.alSincronizar = {
        if (e.casa.conectada) { casa.ahora(); e.avisar("Sincronizando…") }
        else { e.pagina = Pagina.AJUSTES; e.avisar("Primero únete a tu casa, con el código del móvil") }
    }
    e.unirse = { codigo -> casa.unirse(codigo) }
    e.salirDeCasa = { casa.salir(); e.avisar("Has salido de la casa: tus hábitos siguen en este PC") }
    e.alCambiarOpciones = { o ->
        ajustes.avisos = o.avisos; ajustes.bandeja = o.bandeja; ajustes.sonidos = o.sonidos
        Sonidos.activos = o.sonidos
        var arranque = e.opciones.arranque
        if (o.arranque != arranque && o.puedeArrancar) {
            if (ConWindows.poner(o.arranque)) arranque = o.arranque else { Sonidos.oir("error"); e.avisar("Windows no ha dejado cambiarlo") }
        }
        e.opciones = o.copy(arranque = arranque)
    }

    // copias: traer (Ctrl + O o arrastrando el archivo) y guardar (Ctrl + S)
    var ventana: ComposeWindow? = null
    fun abrirArchivo(f: File) {
        val texto = Archivos.leer(f)
        if (texto == null) { Sonidos.oir("error"); e.avisar("No se puede leer «${f.name}»") }
        else { e.menu = null; e.hoja = Hoja.Traer(texto, f.name) }
    }
    e.alTraerArchivo = { Archivos.abrir(ventana)?.let(::abrirArchivo) }
    e.alGuardarArchivo = {
        Archivos.guardar(ventana, "Ethia-${LocalDate.now()}.json")?.let { f ->
            runCatching { Almacen.escribir(f, e.exportar()) }
                .onSuccess { e.avisar("Copia guardada: ${f.name}") }
                .onFailure { Sonidos.oir("error"); e.avisar("No se ha podido guardar la copia") }
        }
    }

    casa.arrancar()

    application {
        var visible by remember { mutableStateOf(!escondida) }
        val imagen = remember { BandejaPc.imagen() }
        val icono = remember { imagen?.let { BitmapPainter(it.toComposeImageBitmap()) } }

        fun abrirVentana() {
            visible = true
            ventana?.let { w -> w.isMinimized = false; w.toFront(); w.requestFocus() }
        }
        fun cerrarDelTodo() {
            guardador.shutdown()
            guardador.awaitTermination(3, TimeUnit.SECONDS)
            runCatching { almacen.guardar(e.libro) }
            exitApplication()
        }

        val bandeja = remember {
            BandejaPc(
                imagen,
                alAbrir = { abrirVentana() },
                alHecho = { filaDeHoy(e).firstOrNull()?.let { hh -> e.alternar(hh.habito, e.hoy()) } },
                alSincronizar = { casa.ahora() },
                alSalir = { cerrarDelTodo() },
            )
        }
        // el icono junto al reloj: si vive en la bandeja, si avisa o si está escondida
        val enBandeja = e.opciones.bandeja || e.opciones.avisos || !visible
        LaunchedEffect(enBandeja) { bandeja.poner(enBandeja) }
        val diaDeHoy = Progreso.dia(e.libro, e.hoy())
        LaunchedEffect(diaDeHoy, e.casa.conectada) {
            val sig = filaDeHoy(e, diaDeHoy).firstOrNull()?.habito?.nombre
            bandeja.actualizar("Ethia · ${diaDeHoy.hechos} de ${diaDeHoy.total} hechos hoy", sig, e.casa.conectada)
        }

        val avisos = remember {
            AvisosPc(e, { e.opciones.avisos }) { titulo, texto, h ->
                if (bandeja.avisar(titulo, texto)) { e.elegido = h.id; Sonidos.oir("abrir") }
            }
        }
        LaunchedEffect(Unit) { avisos.arrancar(this) }
        LaunchedEffect(Unit) { while (true) { delay(20_000); reloj.longValue++ } }
        LaunchedEffect(pedido.longValue) { if (pedido.longValue > 0) abrirVentana() }

        // la ventana, como la dejaste (tamaño y si estaba maximizada)
        val tam = remember { ajustes.texto("ventana")?.split('x')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 2 } }
        val estado = rememberWindowState(
            size = if (tam != null) DpSize(tam[0].dp, tam[1].dp) else DpSize(1440.dp, 900.dp),
            position = WindowPosition(Alignment.Center),
            placement = if (ajustes.si("maximizada", false)) WindowPlacement.Maximized else WindowPlacement.Floating,
        )
        LaunchedEffect(estado) {
            snapshotFlow { estado.size to estado.placement }.collectLatest { (s, p) ->
                delay(800)
                if (p == WindowPlacement.Floating) ajustes.poner("ventana", "${s.width.value.toInt()}x${s.height.value.toInt()}")
                ajustes.poner("maximizada", p == WindowPlacement.Maximized)
            }
        }

        Window(
            onCloseRequest = {
                if (e.opciones.bandeja) {
                    visible = false
                    e.menu = null
                    // la primera vez se explica dónde se ha quedado
                    if (!ajustes.si("avisadoBandeja", false)) {
                        bandeja.avisar("Ethia sigue aquí", "Junto al reloj, para avisarte a su hora. Para cerrarla del todo: clic derecho › Salir.")
                        ajustes.poner("avisadoBandeja", true)
                    }
                } else cerrarDelTodo()
            },
            visible = visible, state = estado, title = "Ethia", icon = icono,
            onPreviewKeyEvent = { atajo(e, it) },
        ) {
            ventana = window
            LaunchedEffect(Unit) { window.minimumSize = Dimension(760, 560) }
            LaunchedEffect(visible) { if (visible) tituloOscuro(window.windowHandle) }
            Box(Modifier.fillMaxSize().soltarArchivos(e, ::abrirArchivo)) { Escritorio(e) }
        }
    }
}

/** Arrastrar una copia (de Ethia o de Glaux) a la ventana: se abre «Traer tus hábitos». */
@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
private fun Modifier.soltarArchivos(e: Estado, alSoltar: (File) -> Unit): Modifier = dragAndDropTarget(
    shouldStartDragAndDrop = { ev -> ev.awtTransferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor) },
    target = object : DragAndDropTarget {
        override fun onEntered(event: DragAndDropEvent) { e.arrastrando = true }
        override fun onExited(event: DragAndDropEvent) { e.arrastrando = false }
        override fun onEnded(event: DragAndDropEvent) { e.arrastrando = false }
        override fun onDrop(event: DragAndDropEvent): Boolean {
            e.arrastrando = false
            val f = runCatching { (event.awtTransferable.getTransferData(DataFlavor.javaFileListFlavor) as List<*>).filterIsInstance<File>().firstOrNull() }.getOrNull()
                ?: return false
            alSoltar(f)
            return true
        }
    },
)

/** A qué hábito van Espacio, +, −, L y C: en «Una a una», la carta que se ve; en el resto, el elegido. */
private fun objetivo(e: Estado): Habito? = if (e.pagina == Pagina.UNA) filaDeHoy(e).firstOrNull()?.habito else e.habito(e.elegido)

/** Los atajos de teclado de toda la ventana (los de Ajustes › Atajos). */
fun atajo(e: Estado, k: KeyEvent): Boolean {
    if (k.type != KeyEventType.KeyDown) return false
    val ctrl = k.isCtrlPressed
    val intro = k.key == Key.Enter || k.key == Key.NumPadEnter

    // con una hoja abierta: Esc la cierra, Ctrl + Intro guarda, Intro trae o borra; lo demás es de sus cuadros
    e.hoja?.let { h ->
        return when {
            k.key == Key.Escape -> { e.hoja = null; true }
            ctrl && intro && h is Hoja.Editar -> { e.alGuardarHoja?.invoke(); true }
            intro && h is Hoja.Traer -> {
                val vale = runCatching { Sincro.deJson(JSONObject(h.json)).habitos.any { !it.borrado } }.getOrDefault(false)
                if (vale) traer(e, h) else e.hoja = null
                true
            }
            intro && h is Hoja.Borrar -> { e.habito(h.id)?.let { e.hoja = null; e.borrar(it) }; true }
            else -> false
        }
    }

    val paginas = listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five)
    when {
        ctrl && k.key == Key.N -> { e.menu = null; e.dia = null; e.pagina = Pagina.HOY; e.pedirEscribir++; return true }
        ctrl && k.key == Key.Comma -> { e.menu = null; e.pagina = Pagina.AJUSTES; return true }
        ctrl && k.key in paginas -> {
            e.menu = null
            e.pagina = listOf(Pagina.HOY, Pagina.DIA, Pagina.UNA, Pagina.HABITOS, Pagina.SEMANA)[paginas.indexOf(k.key)]
            return true
        }
        ctrl && k.key == Key.O -> { e.menu = null; e.alTraerArchivo(); return true }
        ctrl && k.key == Key.S -> { e.menu = null; e.alGuardarArchivo(); return true }
        k.key == Key.F5 -> { e.alSincronizar(); return true }
        k.key == Key.Escape -> {
            when {
                e.menu != null -> e.menu = null
                e.escribiendo -> e.escrito = ""
                e.dia != null -> e.dia = null
                e.pagina != Pagina.HOY -> e.pagina = Pagina.HOY
                else -> e.elegido = null
            }
            return true
        }
    }
    if (e.escribiendo) return false

    // Alt + ← / →: ayer y anteayer (hasta 60 días), para marcar lo que se te olvidó
    if (k.isAltPressed && (k.key == Key.DirectionLeft || k.key == Key.DirectionRight)) {
        if (e.pagina != Pagina.HOY && e.pagina != Pagina.DIA) e.pagina = Pagina.HOY
        val hoy = e.hoy()
        val nuevo = e.fecha.plusDays(if (k.key == Key.DirectionLeft) -1 else 1)
        e.dia = when {
            !nuevo.isBefore(hoy) -> null
            nuevo.isBefore(hoy.minusDays(60)) -> e.dia
            else -> nuevo
        }
        Sonidos.oir("dia")
        return true
    }
    if (ctrl || k.isAltPressed) {
        // Ctrl + Supr: archivar el elegido
        if (ctrl && k.key == Key.Delete) { e.habito(e.elegido)?.let { e.archivar(it, !it.archivado) }; return e.elegido != null }
        return false
    }

    val lista = when (e.pagina) {
        Pagina.HABITOS -> e.libro.activos
        Pagina.UNA -> emptyList()
        else -> Progreso.dia(e.libro, e.fecha).porMomento().values.flatten().map { it.habito }
    }
    fun mover(paso: Int) {
        if (lista.isEmpty()) return
        val i = lista.indexOfFirst { it.id == e.elegido }
        e.elegido = lista[if (i < 0) (if (paso > 0) 0 else lista.lastIndex) else (i + paso).coerceIn(0, lista.lastIndex)].id
        e.menu = null
    }
    val caracter = k.utf16CodePoint.toChar()
    return when {
        k.key == Key.DirectionDown -> { mover(1); true }
        k.key == Key.DirectionUp -> { mover(-1); true }
        k.key == Key.DirectionRight && e.pagina == Pagina.UNA -> { objetivo(e)?.let { e.saltar(it) }; true }
        k.key == Key.Spacebar -> { objetivo(e)?.let { e.alternar(it) }; true }
        caracter == '+' || caracter == '-' || caracter == '−' -> {
            val h = objetivo(e) ?: return false
            if (h.tipo != Habito.Tipo.CANTIDAD && h.tipo != Habito.Tipo.TIEMPO) return false
            e.tocar(h, cuanto = if (caracter == '+') Calculos.paso(h) else -Calculos.paso(h))
            true
        }
        k.key == Key.L -> {
            val h = objetivo(e) ?: return false
            e.dejarParaLuego(h)
            if (e.pagina == Pagina.UNA) e.saltar(h)
            true
        }
        k.key == Key.C -> {
            val h = objetivo(e) ?: return false
            if (Calculos.comodinesLibres(e.libro, h, e.hoy()) > 0) e.comodin(h)
            else { Sonidos.oir("error"); e.avisar("No te quedan comodines esta semana") }
            true
        }
        k.key == Key.F2 -> { e.elegido?.let { e.menu = null; e.hoja = Hoja.Editar(it) }; e.elegido != null }
        k.key == Key.Delete -> { e.elegido?.let { e.menu = null; e.hoja = Hoja.Borrar(it) }; e.elegido != null }
        intro && e.elegido != null -> {
            // en Tus hábitos, Intro lo cambia; en las demás páginas abre su ficha
            if (e.pagina == Pagina.HABITOS) e.hoja = Hoja.Editar(e.elegido) else e.pagina = Pagina.HABITOS
            true
        }
        else -> false
    }
}

/** La barra de título de Windows 11 en negro, como Apolus (si no, sale blanca encima de la app negra). */
private fun tituloOscuro(hwnd: Long) {
    if (hwnd == 0L) return
    runCatching {
        val dwm = com.sun.jna.Native.load("dwmapi", Dwm::class.java)
        val p = com.sun.jna.Pointer(hwnd)
        dwm.DwmSetWindowAttribute(p, 20, intArrayOf(1), 4)          // modo oscuro
        dwm.DwmSetWindowAttribute(p, 35, intArrayOf(0x000000), 4)   // la barra, negra
        dwm.DwmSetWindowAttribute(p, 36, intArrayOf(0xEEEEEE), 4)   // el título, casi blanco
    }
}

@Suppress("FunctionName")
private interface Dwm : com.sun.jna.Library {
    fun DwmSetWindowAttribute(hwnd: com.sun.jna.Pointer, atributo: Int, valor: IntArray, tam: Int): Int
}

/** Una captura: su nombre de archivo, el tamaño de la ventana y cómo se deja el estado antes de dibujar. */
private class Toma(val archivo: String, val ancho: Int, val alto: Int, val preparar: Estado.() -> Unit)

private val TOMAS = mapOf(
    "hoy" to Toma("windows-01-hoy", 1600, 1000) { pagina = Pagina.HOY; elegido = "leer" },
    "una" to Toma("windows-02-una-a-una", 1600, 1000) { pagina = Pagina.UNA },
    "habitos" to Toma("windows-03-tus-habitos", 1600, 1000) { pagina = Pagina.HABITOS; elegido = "leer"; menu = Menu("estirar", Offset(780f, 400f)); encima = "menu" },
    "semana" to Toma("windows-04-semana-y-ano", 1600, 1000) { pagina = Pagina.SEMANA },
    "ajustes" to Toma("windows-05-ajustes", 1600, 1000) { pagina = Pagina.AJUSTES },
    "hoy-media" to Toma("prueba-hoy-ventana-media", 1180, 780) { pagina = Pagina.HOY; encima = "fila:agua" },
    "hoy-estrecha" to Toma("prueba-hoy-ventana-estrecha", 860, 700) { pagina = Pagina.HOY },
    // las de comprobar lo nuevo (no van a la tienda)
    "ayer" to Toma("prueba-ayer", 1600, 1000) { pagina = Pagina.HOY; dia = hoy().minusDays(1) },
    "escribir" to Toma("prueba-escribir", 1600, 1000) { pagina = Pagina.HOY; escrito = "leer 20 min a las 22h" },
    "editar" to Toma("prueba-hoja-editar", 1600, 1000) { pagina = Pagina.HABITOS; elegido = "leer"; hoja = Hoja.Editar("leer") },
    "nuevo" to Toma("prueba-hoja-nuevo", 1600, 1000) { pagina = Pagina.HOY; hoja = Hoja.Editar(null) },
    "traer" to Toma("prueba-hoja-traer", 1600, 1000) { pagina = Pagina.HOY; hoja = Hoja.Traer(Sincro.aJson(Demo.tipico()).toString(), "Ethia-2026-12-20.json") },
    "borrar" to Toma("prueba-hoja-borrar", 1600, 1000) { pagina = Pagina.HABITOS; elegido = "leer"; hoja = Hoja.Borrar("leer") },
    "soltar" to Toma("prueba-soltar", 1600, 1000) { pagina = Pagina.HOY; arrastrando = true },
    "aviso" to Toma("prueba-aviso", 1600, 1000) { pagina = Pagina.HOY; avisar("Creado: Leer 20 min", "Deshacer") {} },
    "sin-casa" to Toma("prueba-ajustes-sin-casa", 1600, 1000) { pagina = Pagina.AJUSTES; casa = Casa(false, "", 0, emptyList(), ""); opciones = opciones.copy(puedeArrancar = false) },
)

private fun captura(dir: File, args: Array<String>) {
    dir.mkdirs()
    val ver = args.firstOrNull { it.startsWith("--ver=") }?.substringAfter('=')?.split(',') ?: TOMAS.keys.toList()
    val dens = args.firstOrNull { it.startsWith("--densidad=") }?.substringAfter('=')?.toFloatOrNull() ?: 1f
    for (v in ver) {
        val toma = TOMAS[v]
        if (toma == null) { println("no existe la captura «$v»"); continue }
        val e = Estado(Demo.tipico(), { Demo.DIA }, { Demo.HORA })
        e.casa = Casa(
            true, "Ethia del PC", 0,
            listOf("Ethia del móvil" to "hace 2 min", "Ethia de la tablet" to "ayer", "Ágora, en este PC" to "ve tus hábitos"), "hace 2 min",
        )
        toma.preparar(e)
        // todo en el mismo hilo (el de runBlocking), como en Apolus: así las animaciones no se cruzan con el dibujo
        runBlocking {
            val hilo = coroutineContext[ContinuationInterceptor]!!
            val escena = ImageComposeScene((toma.ancho * dens).toInt(), (toma.alto * dens).toInt(), Density(dens), coroutineContext = hilo) { Escritorio(e) }
            var t = 0L
            repeat(80) { escena.render(t); t += 16_666_666; yield() }
            val img = escena.render(t)
            File(dir, toma.archivo + ".png").writeBytes(img.encodeToData()!!.bytes)
            escena.close()
        }
        println("captura: ${toma.archivo}.png (${toma.ancho}×${toma.alto})")
    }
    kotlin.system.exitProcess(0)
}
