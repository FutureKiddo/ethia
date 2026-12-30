package com.nocheconfy.ethia.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.nocheconfy.ethia.BuildConfig
import com.nocheconfy.ethia.datos.Ethia
import com.nocheconfy.ethia.mudanza.Mudanza
import com.nocheconfy.ethia.mudanza.PuenteMudanza
import com.nocheconfy.ethia.servicio.Avisos
import com.nocheconfy.ethia.servicio.Sincronizar
import com.nocheconfy.ethia.ui.pantallas.FaseMudanza
import com.nocheconfy.ethia.ui.pantallas.PantallaMudanza
import com.nocheconfy.ethia.ui.pantallas.PantallaYaUsas
import com.nocheconfy.ethia.ui.tema.SentidosReales
import com.nocheconfy.ethia.ui.tema.TemaEthia
import com.nocheconfy.ethia.ui.tema.menosMovimiento
import kotlin.concurrent.thread

/**
 * Ethia. Hoy es el centro; desde ahí se abre todo lo demás (sin barra de pestañas).
 * Compartir un texto con Ethia («Leer 20 min L X V») lo deja escrito en Hoy, listo para crear.
 * Con el extra «demo» (solo para grabar vídeos y capturas) usa datos inventados en memoria.
 */
class MainActivity : ComponentActivity() {

    private val nav = Navegacion(listOf(Ruta.Hoy))
    private var reales: AccionesReales? = null

    /** Ethia ya enseña la app (antes puede ir la mudanza, que no toca nada de la app hasta acabar). */
    private var arrancada = false
    private var fase by mutableStateOf<FaseMudanza?>(null)
    private var trayendo = false
    /** La abrió Elysium Móvil dentro del cambio de apps: al acabar, vuelve a Elysium. */
    private var deElysium = false
    private var volverTrasPermiso = false
    private val pedirAvisos = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (volverTrasPermiso) volverAElysium() else if (fase is FaseMudanza.Hecha) fase = hecha()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (BuildConfig.PUENTE && PuenteMudanza.mudado(this)) {
            yaUsas()
            return
        }
        deElysium = desdeElysium(intent)
        if (intent?.getBooleanExtra("demo", false) != true && !BuildConfig.PUENTE) {
            if (deElysium && Mudanza.hecha(this)) {
                // ya se mudó antes (a mano): Elysium solo necesita saberlo
                Mudanza.avisarAElysium(this)
                finish()
                return
            }
            when (Mudanza.queToca(this)) {
                Mudanza.Vieja.PUENTE -> { mostrarMudanza(); traer(); return }
                Mudanza.Vieja.SIN_PUENTE -> { fase = FaseMudanza.FaltaPuente; mostrarMudanza(); return }
                else -> if (Mudanza.faltanPermisos(this)) { fase = hecha(); mostrarMudanza(); return }
            }
        }
        arrancar(savedInstanceState)
    }

    // ------------------------------------------------------------ la mudanza de Kosmia (antes de la app)

    private fun desdeElysium(i: Intent?) = i?.getStringExtra(Mudanza.EXTRA_ELYSIUM) == "1"

    private fun mostrarMudanza() {
        val sentidos = SentidosReales(this)
        setContent {
            val menos = remember { menosMovimiento(this) }
            TemaEthia(menos, sentidos) {
                fase?.let { f ->
                    PantallaMudanza(
                        f,
                        alPermitirAvisos = {
                            volverTrasPermiso = false
                            if (Build.VERSION.SDK_INT >= 33) pedirAvisos.launch(Manifest.permission.POST_NOTIFICATIONS)
                        },
                        alAbrirAlarmas = { Mudanza.abrirAjustesDeAlarmas(this) },
                        alQuitarVieja = { Mudanza.quitar(this, PuenteMudanza.PAQUETE_VIEJO) },
                        alEmpezar = { Mudanza.permisosVistos(this); arrancar(null) },
                        alProbarOtraVez = { mirarOtraVez() },
                        alEmpezarSinNada = { Mudanza.descartar(this); arrancar(null) },
                    )
                }
            }
        }
    }

    private fun hecha() = FaseMudanza.Hecha(
        Mudanza.resumen(this), Mudanza.permisosDeAntes(this), Mudanza.permisos(this), Mudanza.instalada(this, PuenteMudanza.PAQUETE_VIEJO),
    )

    /** Trae tus datos de Kosmia en otro hilo. Al acabar: «Ya está», o de vuelta a Elysium si te trajo él. */
    private fun traer() {
        if (trayendo) return
        trayendo = true
        fase = FaseMudanza.Trayendo
        thread(name = "mudanza") {
            val r = Mudanza.traer(applicationContext)
            runOnUiThread {
                trayendo = false
                when {
                    !r.ok -> fase = FaseMudanza.Fallo(r.motivo ?: "No se pudieron traer tus datos. No se ha cambiado nada.")
                    deElysium -> {
                        // los avisos, ya (un toque); las alarmas exactas piden ir a Ajustes: quedan para la próxima vez
                        if (Build.VERSION.SDK_INT >= 33 && r.avisosAntes && !Mudanza.permisos(this).avisos) {
                            volverTrasPermiso = true
                            pedirAvisos.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else volverAElysium()
                    }
                    else -> fase = hecha()
                }
            }
        }
    }

    private fun mirarOtraVez() {
        when (Mudanza.queToca(this)) {
            Mudanza.Vieja.PUENTE -> traer()
            Mudanza.Vieja.SIN_PUENTE -> fase = FaseMudanza.FaltaPuente
            else -> arrancar(null) // Kosmia ya no está
        }
    }

    private fun volverAElysium() {
        // si ya no falta ningún permiso, la próxima vez Ethia se abre normal
        if (!Mudanza.faltanPermisos(this)) Mudanza.permisosVistos(this)
        finish()
    }

    /** El puente después de la mudanza: «Ya usas Ethia». */
    private fun yaUsas() {
        setContent {
            val menos = remember { menosMovimiento(this) }
            TemaEthia(menos, com.nocheconfy.ethia.ui.tema.Mudos) {
                PantallaYaUsas(
                    Mudanza.instalada(this, PuenteMudanza.PAQUETE_NUEVO),
                    alAbrirEthia = { if (Mudanza.abrirEthia(this)) finish() },
                    alQuitar = { Mudanza.quitar(this, packageName) },
                )
            }
        }
    }

    // ------------------------------------------------------------ la app

    private fun arrancar(savedInstanceState: Bundle?) {
        arrancada = true
        fase = null
        leerCompartido(intent)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        Avisos.canal(this)
        Avisos.programar(this)
        Sincronizar.cadaRato(this)
        val demo = intent?.getBooleanExtra("demo", false) == true
        val acc: Acciones = if (demo) AccionesDemo(Demo.tipico(), Demo.DIA, Demo.HORA) else AccionesReales(this).also { reales = it }
        if (savedInstanceState == null) leerPantalla(intent)
        val sentidos = SentidosReales(this)
        setContent {
            val menos = remember { menosMovimiento(this) }
            TemaEthia(menos, sentidos) { AppEthia(acc, nav) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (desdeElysium(intent) && !BuildConfig.PUENTE) {
            deElysium = true
            if (Mudanza.hecha(this)) {
                Mudanza.avisarAElysium(this)
                finish()
                return
            }
            if (!arrancada && fase !is FaseMudanza.Trayendo) mirarOtraVez()
            return
        }
        if (!arrancada) return
        leerCompartido(intent)
        leerPantalla(intent)
    }

    override fun onResume() {
        super.onResume()
        if (!arrancada) {
            // de vuelta de Ajustes o de quitar Kosmia: los permisos y la de antes, al día
            if (fase is FaseMudanza.Hecha) fase = hecha()
            return
        }
        val k = Ethia.de(this)
        k.recargar()
        reales?.refrescarCasa()
        // los widgets de Elysium, al día (por si ha cambiado el día desde la última vez)
        if (reales != null) k.avisarAElysium()
    }

    /**
     * Al tocar un widget de hábitos, Elysium abre Ethia con `elysium.pantalla`: «hoy», o «habito» con
     * `elysium.id` (la ficha de ese hábito). Lo que no se conoce abre Ethia normal.
     */
    private fun leerPantalla(i: Intent?) {
        when (i?.getStringExtra(EXTRA_PANTALLA)) {
            "hoy" -> { nav.hoja = null; nav.aHoy() }
            "habito" -> {
                val id = i.getStringExtra(EXTRA_ID) ?: return
                if (reales != null && Ethia.de(this).libro.value.habito(id) == null) return
                nav.hoja = null; nav.aHoy(); nav.ir(Ruta.Detalle(id))
            }
        }
    }

    /**
     * Lo que llega de otra app:
     * - [ACCION_TRAER] o la de antes, [ACCION_TRAER_KOSMIA] (lo que usa Glaux: `setPackage(...)`), ACTION_SEND o ACTION_VIEW con un
     *   archivo JSON (content://, con permiso de lectura) o el JSON en EXTRA_TEXT → hoja «Traer tus hábitos»,
     *   que pregunta antes de juntar nada;
     * - un texto normal compartido («Leer 20 min L X V») → se queda escrito en Hoy, listo para crear.
     */
    private fun leerCompartido(i: Intent?) {
        if (i == null || i.action !in listOf(ACCION_TRAER, ACCION_TRAER_KOSMIA, Intent.ACTION_SEND, Intent.ACTION_VIEW)) return
        val texto = i.getStringExtra(Intent.EXTRA_TEXT).orEmpty().trim()
        val json = texto.takeIf { pareceJson(it) } ?: leerArchivo(i)
        if (json != null) {
            nav.aHoy(); nav.hoja = HojaAbierta.Traer(json)
        } else if (i.action == Intent.ACTION_SEND && texto.isNotBlank()) {
            nav.aHoy(); nav.compartido = texto.take(120)
        }
    }

    /** El archivo que viene en el intent (data o EXTRA_STREAM), si es un JSON y no es enorme. */
    private fun leerArchivo(i: Intent): String? {
        @Suppress("DEPRECATION")
        val uri: Uri = i.data ?: (i.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri) ?: return null
        if (uri.scheme != "content") return null
        return runCatching {
            contentResolver.openInputStream(uri)?.use { s ->
                // (readNBytes es de Android 13; el móvil puede ser más viejo)
                val salida = java.io.ByteArrayOutputStream()
                val trozo = ByteArray(64 * 1024)
                while (true) {
                    val n = s.read(trozo)
                    if (n < 0) break
                    salida.write(trozo, 0, n)
                    if (salida.size() > MAXIMO_BYTES) return@use null
                }
                salida.toString(Charsets.UTF_8.name()).trim()
            }
        }.getOrNull()?.takeIf { pareceJson(it) }
    }

    companion object {
        /** La acción para traer hábitos a Ethia desde otra app (Glaux). */
        const val ACCION_TRAER = "com.nocheconfy.ethia.TRAER"
        /** La de Kosmia: la siguen mandando las Glaux que aún no saben de Ethia. */
        const val ACCION_TRAER_KOSMIA = "com.nocheconfy.kosmia.TRAER"
        /** Los extras con los que Elysium Móvil abre una pantalla al tocar su widget. */
        const val EXTRA_PANTALLA = "elysium.pantalla"
        const val EXTRA_ID = "elysium.id"
        /** 8 MB: años de hábitos caben de sobra; más que eso no es una copia de hábitos. */
        private const val MAXIMO_BYTES = 8 * 1024 * 1024

        fun pareceJson(t: String) = t.startsWith("{") && t.endsWith("}")
    }
}
