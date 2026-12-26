package com.nocheconfy.kosmia.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import com.nocheconfy.kosmia.datos.Kosmia
import com.nocheconfy.kosmia.servicio.Avisos
import com.nocheconfy.kosmia.servicio.Sincronizar
import com.nocheconfy.kosmia.ui.tema.SentidosReales
import com.nocheconfy.kosmia.ui.tema.TemaKosmia
import com.nocheconfy.kosmia.ui.tema.menosMovimiento

/**
 * Kosmia. Hoy es el centro; desde ahí se abre todo lo demás (sin barra de pestañas).
 * Compartir un texto con Kosmia («Leer 20 min L X V») lo deja escrito en Hoy, listo para crear.
 * Con el extra «demo» (solo para grabar vídeos y capturas) usa datos inventados en memoria.
 */
class MainActivity : ComponentActivity() {

    private val nav = Navegacion(listOf(Ruta.Hoy))
    private var reales: AccionesReales? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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
            TemaKosmia(menos, sentidos) { AppKosmia(acc, nav) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        leerCompartido(intent)
        leerPantalla(intent)
    }

    override fun onResume() {
        super.onResume()
        val k = Kosmia.de(this)
        k.recargar()
        reales?.refrescarCasa()
        // los widgets de Elysium, al día (por si ha cambiado el día desde la última vez)
        if (reales != null) k.avisarAElysium()
    }

    /**
     * Al tocar un widget de hábitos, Elysium abre Kosmia con `elysium.pantalla`: «hoy», o «habito» con
     * `elysium.id` (la ficha de ese hábito). Lo que no se conoce abre Kosmia normal.
     */
    private fun leerPantalla(i: Intent?) {
        when (i?.getStringExtra(EXTRA_PANTALLA)) {
            "hoy" -> { nav.hoja = null; nav.aHoy() }
            "habito" -> {
                val id = i.getStringExtra(EXTRA_ID) ?: return
                if (reales != null && Kosmia.de(this).libro.value.habito(id) == null) return
                nav.hoja = null; nav.aHoy(); nav.ir(Ruta.Detalle(id))
            }
        }
    }

    /**
     * Lo que llega de otra app:
     * - [ACCION_TRAER] (lo que usa Glaux: `setPackage("com.nocheconfy.kosmia")`), ACTION_SEND o ACTION_VIEW con un
     *   archivo JSON (content://, con permiso de lectura) o el JSON en EXTRA_TEXT → hoja «Traer tus hábitos»,
     *   que pregunta antes de juntar nada;
     * - un texto normal compartido («Leer 20 min L X V») → se queda escrito en Hoy, listo para crear.
     */
    private fun leerCompartido(i: Intent?) {
        if (i == null || i.action !in listOf(ACCION_TRAER, Intent.ACTION_SEND, Intent.ACTION_VIEW)) return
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
        /** La acción para traer hábitos a Kosmia desde otra app (Glaux). */
        const val ACCION_TRAER = "com.nocheconfy.kosmia.TRAER"
        /** Los extras con los que Elysium Móvil abre una pantalla al tocar su widget. */
        const val EXTRA_PANTALLA = "elysium.pantalla"
        const val EXTRA_ID = "elysium.id"
        /** 8 MB: años de hábitos caben de sobra; más que eso no es una copia de hábitos. */
        private const val MAXIMO_BYTES = 8 * 1024 * 1024

        fun pareceJson(t: String) = t.startsWith("{") && t.endsWith("}")
    }
}
