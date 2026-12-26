package com.nocheconfy.kosmia.pc

import com.nocheconfy.kosmia.eco.Eco
import com.nocheconfy.kosmia.eco.ErrorEco
import com.nocheconfy.kosmia.logica.EventoEco
import com.nocheconfy.kosmia.logica.EventosEco
import com.nocheconfy.kosmia.logica.Efecto
import com.nocheconfy.kosmia.logica.Sincro
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate

/**
 * El PC en tu casa: un aparato Kosmia más (como la tablet), con el mismo código de la casa que el móvil y sin
 * cuentas nuevas. Una vuelta (igual que servicio/Sincronizar.kt del móvil):
 * 1. «aquí sigo» y lo que esperaba en la cola;
 * 2. los eventos para Kosmia (hecho desde Ágora, Nemeus…) que ningún otro aparato ha cerrado todavía;
 * 3. junta lo de tus otras Kosmia (kosmia.libro.<aparato>);
 * 4. publica kosmia.habitos y su propio kosmia.libro.<aparato>.
 * Al abrir, cada 5 minutos y unos segundos después de cada cambio.
 */
class CasaPc(private val e: Estado, private val almacen: Almacen) {
    val eco = Eco(almacen.casa, "Kosmia (PC)")
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cerrojo = Mutex()
    private var pronto: Job? = null

    /** La hora de la última vuelta buena (para «hace 2 min»). */
    private var ultima = 0L

    fun arrancar() {
        refrescar()
        alcance.launch {
            while (true) {
                vuelta()
                delay(5 * 60_000L)
            }
        }
        // el «hace X min» de la barra, al día
        alcance.launch { while (true) { delay(30_000); refrescar() } }
    }

    /** Tras un cambio: en unos segundos (si llegan varios seguidos, una sola vuelta). */
    fun pronto() {
        if (!eco.conectado) return
        pronto?.cancel()
        pronto = alcance.launch { delay(6_000); vuelta() }
    }

    fun ahora() { alcance.launch { vuelta() } }

    suspend fun vuelta() {
        if (!eco.conectado) return
        cerrojo.withLock {
            e.casa = e.casa.copy(sincronizando = true)
            try {
                if (!eco.hola()) { refrescar(); return }
                eco.vaciarCola()

                // los eventos: la primera vez se empieza por el último (lo viejo ya lo aplicó el móvil)
                var ultimo = almacen.ajustes.ultimoEvento
                if (ultimo < 0) { ultimo = eco.ultimoEvento(); almacen.ajustes.ultimoEvento = ultimo }
                for (ev in eco.eventos(ultimo)) {
                    if (!ev.hecho) {
                        val resultado = enLaVentana { aplicar(EventoEco(ev.id, ev.tipo, ev.datos, ev.para)) }
                        if (resultado != null && ev.para == Eco.TIPO) runCatching { eco.hecho(ev.id, resultado) }
                    }
                    ultimo = maxOf(ultimo, ev.id)
                    almacen.ajustes.ultimoEvento = ultimo
                }

                // las otras Kosmia (el móvil, la tablet)
                val mia = Sincro.claveLibro(e.dispositivo)
                val otras = eco.estados(Sincro.CLAVE_LIBRO).filterKeys { it != mia }
                for ((_, datos) in otras) {
                    runCatching { Sincro.deJson(datos) }.getOrNull()?.let { otro -> enLaVentana { e.desdeLaCasa { e.juntar(otro) } } }
                }

                // publicar
                val libro = e.libro
                val hoy = LocalDate.now()
                eco.publicar("kosmia.habitos", EventosEco.estado(libro, hoy, "PC", Instant.now().toString()))
                eco.publicar(mia, Sincro.recortado(libro, hoy))
                ultima = System.currentTimeMillis()
                aparatos = otras.map { (clave, datos) -> nombreDe(clave) to haceCuanto(ultimoCambio(datos)) }
                e.casa = e.casa.copy(error = null)
            } catch (x: ErrorEco) {
                e.casa = e.casa.copy(error = x.message)
            } catch (x: Exception) {
                e.casa = e.casa.copy(error = "Algo ha fallado al sincronizar.")
            } finally {
                e.casa = e.casa.copy(sincronizando = false)
                refrescar()
            }
        }
    }

    private var aparatos: List<Pair<String, String>> = emptyList()

    fun refrescar() {
        e.casa = e.casa.copy(
            conectada = eco.conectado, nombre = eco.nombre, enCola = eco.enCola, aparatos = aparatos,
            hace = haceCuanto(maxOf(ultima, eco.ultimaVez)),
        )
    }

    /** Une el PC a la casa con el código (el mismo que en el móvil). Devuelve el error para enseñarlo, o null. */
    suspend fun unirse(codigo: String): String? = try {
        eco.unirse(codigo.trim(), "Kosmia (PC)")
        almacen.ajustes.ultimoEvento = -1
        vuelta()
        null
    } catch (x: ErrorEco) {
        x.message ?: "No se ha podido conectar."
    } catch (x: Exception) {
        "Sin conexión. Prueba otra vez en un momento."
    } finally {
        refrescar()
    }

    suspend fun salir() {
        runCatching { eco.desconectar() }
        aparatos = emptyList()
        refrescar()
    }

    /** Lo que se ejecuta en el hilo de la ventana (el estado de Compose se cambia desde ahí). */
    private suspend fun <T> enLaVentana(bloque: () -> T): T = withContext(Dispatchers.Main) { bloque() }

    private fun aplicar(ev: EventoEco): String? = when (val ef = EventosEco.aplicar(e.libro, ev, LocalDate.now(), e.dispositivo)) {
        is Efecto.Registrar -> { e.desdeLaCasa { e.cambiar(e.libro.copy(registros = e.libro.registros.filterNot { it.habito == ef.registro.habito && it.fecha == ef.registro.fecha } + ef.registro)) }; ef.resultado }
        is Efecto.Crear -> { e.desdeLaCasa { e.cambiar(e.libro.copy(habitos = e.libro.habitos + ef.habito)) }; ef.resultado }
        is Efecto.Igual, is Efecto.Error -> ef.resultado
        Efecto.Ajeno -> null
    }

    companion object {
        /** «Kosmia del móvil o la tablet» / «Kosmia en otro PC» (la clave lleva el modelo, no un nombre bonito). */
        fun nombreDe(clave: String): String {
            val resto = clave.removePrefix(Sincro.CLAVE_LIBRO)
            return if (resto.startsWith("pc")) "Kosmia en otro PC" else "Kosmia del móvil o la tablet"
        }

        /** El cambio más nuevo de un libro publicado (ms). */
        fun ultimoCambio(datos: JSONObject): Long {
            var m = 0L
            // (en los registros, la hora del cambio va en «a»: ver Sincro.registro)
            for ((lista, clave) in listOf("habitos" to "actualizado", "registros" to "a")) {
                val a = datos.optJSONArray(lista) ?: continue
                for (i in 0 until a.length()) m = maxOf(m, a.optJSONObject(i)?.optLong(clave, 0) ?: 0)
            }
            return m
        }

        fun haceCuanto(ms: Long): String {
            if (ms <= 0) return "todavía nada"
            val min = (System.currentTimeMillis() - ms) / 60_000
            return when {
                min < 1 -> "ahora mismo"
                min < 60 -> "hace $min min"
                min < 60 * 24 -> "hace ${min / 60} h"
                min < 60 * 48 -> "ayer"
                else -> "hace ${min / (60 * 24)} días"
            }
        }
    }
}
