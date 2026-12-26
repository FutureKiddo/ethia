package com.nocheconfy.kosmia.ui

import android.app.AlarmManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.nocheconfy.kosmia.datos.Kosmia
import com.nocheconfy.kosmia.eco.Eco
import com.nocheconfy.kosmia.eco.ErrorEco
import com.nocheconfy.kosmia.eco.de
import com.nocheconfy.kosmia.logica.Habito
import com.nocheconfy.kosmia.logica.Libro
import com.nocheconfy.kosmia.logica.Progreso
import com.nocheconfy.kosmia.logica.Registro
import com.nocheconfy.kosmia.logica.Sincro
import com.nocheconfy.kosmia.logica.TextoNatural
import com.nocheconfy.kosmia.servicio.Avisos
import com.nocheconfy.kosmia.servicio.Sincronizar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

data class EstadoCasa(val conectado: Boolean = false, val nombre: String = "", val enCola: Int = 0, val ultimaVez: Long = 0)

/**
 * Todo lo que la interfaz puede pedir. La de verdad va a la base de datos, la casa y los avisos;
 * la de demostración vive en memoria (pruebas y capturas, con datos inventados).
 */
interface Acciones {
    val libro: StateFlow<Libro>
    val casa: StateFlow<EstadoCasa>
    fun hoy(): LocalDate
    fun ahora(): LocalTime

    fun crear(texto: String): Habito
    fun guardar(h: Habito)
    fun archivar(h: Habito, si: Boolean)
    fun borrar(h: Habito)
    fun marcar(h: Habito, fecha: LocalDate, cuanto: Int = 1)
    fun poner(h: Habito, fecha: LocalDate, valor: Int)
    fun nota(h: Habito, fecha: LocalDate, texto: String)
    /** «En 30 min»: el aviso vuelve a sonar dentro de media hora. */
    fun luego(h: Habito)

    fun importar(texto: String): Int
    fun exportar(): String
    fun exportarParaGlaux(): String
    fun copiar(texto: String)
    fun pegado(): String?

    /** Devuelve null si ha ido bien, o el motivo si no. */
    suspend fun unirse(codigo: String): String?
    suspend fun salirDeCasa()
    fun sincronizar()

    val alarmasExactas: Boolean
    fun pedirAlarmasExactas()
}

class AccionesReales(private val ctx: Context) : Acciones {
    private val k = Kosmia.de(ctx)
    private val eco = Eco.de(ctx)
    private val _casa = MutableStateFlow(leerCasa())

    override val libro: StateFlow<Libro> = k.libro
    override val casa: StateFlow<EstadoCasa> = _casa
    override fun hoy(): LocalDate = LocalDate.now()
    override fun ahora(): LocalTime = LocalTime.now()

    private fun leerCasa() = EstadoCasa(eco.conectado, eco.nombre, eco.enCola, eco.ultimaVez)
    fun refrescarCasa() { _casa.value = leerCasa() }

    override fun crear(texto: String) = k.crear(texto)
    override fun guardar(h: Habito) = k.guardar(h)
    override fun archivar(h: Habito, si: Boolean) = k.archivar(h, si)
    override fun borrar(h: Habito) = k.borrar(h)
    override fun marcar(h: Habito, fecha: LocalDate, cuanto: Int) = k.marcar(h, fecha, cuanto)
    override fun poner(h: Habito, fecha: LocalDate, valor: Int) = k.poner(h, fecha, valor)
    override fun nota(h: Habito, fecha: LocalDate, texto: String) = k.nota(h, fecha, texto)

    override fun luego(h: Habito) {
        ctx.sendBroadcast(Intent(ctx, Avisos::class.java).setAction(Avisos.LUEGO).putExtra(Avisos.EXTRA_HABITO, h.id))
    }

    override fun importar(texto: String) = k.importar(texto)
    override fun exportar() = k.exportar()
    override fun exportarParaGlaux() = k.exportarParaGlaux()

    override fun copiar(texto: String) {
        ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Kosmia", texto))
    }

    override fun pegado(): String? =
        ctx.getSystemService(ClipboardManager::class.java).primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(ctx)?.toString()

    override suspend fun unirse(codigo: String): String? = try {
        eco.unirse(codigo.trim(), "Kosmia (${Build.MODEL})")
        Sincronizar.ahora(ctx)
        null
    } catch (e: ErrorEco) {
        e.message ?: "No se ha podido conectar."
    } catch (e: Exception) {
        "Sin conexión. Prueba otra vez en un momento."
    } finally {
        refrescarCasa()
    }

    override suspend fun salirDeCasa() {
        try { eco.desconectar() } catch (_: Exception) { }
        refrescarCasa()
    }

    override fun sincronizar() { Sincronizar.ahora(ctx); refrescarCasa() }

    override val alarmasExactas: Boolean
        get() = Build.VERSION.SDK_INT < 31 || ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    override fun pedirAlarmasExactas() {
        if (Build.VERSION.SDK_INT >= 31) {
            ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

/** En memoria, con un día y una hora fijos: para las pruebas, las capturas y el modo demostración. */
class AccionesDemo(
    inicial: Libro,
    private val dia: LocalDate,
    private val hora: LocalTime,
    casa: EstadoCasa = EstadoCasa(),
) : Acciones {
    private val _libro = MutableStateFlow(inicial)
    private val _casa = MutableStateFlow(casa)
    private var reloj = 1_000_000L
    var portapapeles: String? = null
    val pedidos = ArrayList<String>()

    override val libro: StateFlow<Libro> = _libro
    override val casa: StateFlow<EstadoCasa> = _casa
    override fun hoy() = dia
    override fun ahora() = hora

    /** Momento «del día» para los registros (para que «Hecho a las…» salga con la hora de la demo). */
    private fun ms(): Long = dia.atTime(hora).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() + (reloj++)

    private fun guardarRegistro(r: Registro) {
        val l = _libro.value
        _libro.value = Libro(l.habitos, l.registros.filterNot { it.habito == r.habito && it.fecha == r.fecha } + r)
    }

    private fun guardarHabito(h: Habito) {
        val l = _libro.value
        _libro.value = Libro(l.habitos.filterNot { it.id == h.id } + h, l.registros)
    }

    override fun crear(texto: String): Habito {
        val l = _libro.value
        val h = TextoNatural.leer(texto, dia, id = "demo-${l.habitos.size + 1}-${texto.hashCode()}").habito
            .copy(orden = (l.habitos.maxOfOrNull { it.orden } ?: -1) + 1)
        guardarHabito(h)
        pedidos += "crear:$texto"
        return h
    }

    override fun guardar(h: Habito) { guardarHabito(h); pedidos += "guardar:${h.id}" }
    override fun archivar(h: Habito, si: Boolean) { guardarHabito(h.copy(archivado = si)); pedidos += "archivar:${h.id}:$si" }
    override fun borrar(h: Habito) { guardarHabito(h.copy(borrado = true)); pedidos += "borrar:${h.id}" }

    override fun marcar(h: Habito, fecha: LocalDate, cuanto: Int) {
        guardarRegistro(Progreso.marcar(_libro.value, h, fecha, cuanto, "demo", ms()))
        pedidos += "marcar:${h.id}:$cuanto"
    }

    override fun poner(h: Habito, fecha: LocalDate, valor: Int) {
        guardarRegistro(Progreso.poner(_libro.value, h, fecha, valor, "demo", ms()))
        pedidos += "poner:${h.id}:$valor"
    }

    override fun nota(h: Habito, fecha: LocalDate, texto: String) {
        val r = _libro.value.registro(h.id, fecha) ?: Registro(h.id, fecha, 0)
        guardarRegistro(r.copy(nota = texto.take(500), actualizado = ms()))
        pedidos += "nota:${h.id}"
    }

    override fun luego(h: Habito) { pedidos += "luego:${h.id}" }

    override fun importar(texto: String): Int {
        val otro = Sincro.deJson(JSONObject(texto))
        _libro.value = Sincro.fusionar(_libro.value, otro)
        pedidos += "importar"
        return otro.habitos.count { !it.borrado }
    }

    override fun exportar() = Sincro.aJson(_libro.value).toString(2)
    override fun exportarParaGlaux() = Sincro.aGlaux(_libro.value).toString(2)
    override fun copiar(texto: String) { portapapeles = texto; pedidos += "copiar" }
    override fun pegado() = portapapeles

    override suspend fun unirse(codigo: String): String? {
        pedidos += "unirse:$codigo"
        if (codigo.trim().length < 4) return "Ese código es demasiado corto."
        _casa.value = EstadoCasa(true, "Kosmia (demo)", 0, ms())
        return null
    }

    override suspend fun salirDeCasa() { _casa.value = EstadoCasa(); pedidos += "salir" }
    override fun sincronizar() { pedidos += "sincronizar"; _casa.value = _casa.value.copy(enCola = 0, ultimaVez = ms()) }

    override var alarmasExactas: Boolean = false
        private set

    override fun pedirAlarmasExactas() { alarmasExactas = true; pedidos += "alarmas" }
}
