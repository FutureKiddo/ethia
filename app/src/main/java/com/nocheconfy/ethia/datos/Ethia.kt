package com.nocheconfy.ethia.datos

import android.content.Context
import android.os.Build
import com.nocheconfy.ethia.elysium.Elysium
import com.nocheconfy.ethia.logica.EventoEco
import com.nocheconfy.ethia.logica.Efecto
import com.nocheconfy.ethia.logica.EventosEco
import com.nocheconfy.ethia.logica.Habito
import com.nocheconfy.ethia.logica.Libro
import com.nocheconfy.ethia.logica.ParaElysium
import com.nocheconfy.ethia.logica.Progreso
import com.nocheconfy.ethia.logica.Registro
import com.nocheconfy.ethia.logica.Sincro
import com.nocheconfy.ethia.logica.TextoNatural
import com.nocheconfy.ethia.servicio.Avisos
import com.nocheconfy.ethia.servicio.Sincronizar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

/**
 * El cerebro de la app: guarda en la base, vuelve a poner el siguiente aviso y pide una
 * sincronización con la casa tras cada cambio. La UI solo mira [libro] y llama a estas funciones.
 */
class Ethia private constructor(private val ctx: Context) {
    private val base = Base.de(ctx)
    private val prefs = ctx.getSharedPreferences(Almacenes.PREFS, Context.MODE_PRIVATE)

    /** Este aparato (para saber quién cambió qué al sincronizar). */
    val dispositivo: String = prefs.getString("dispositivo", null) ?: ("${Build.MODEL}-${UUID.randomUUID().toString().take(6)}").also {
        prefs.edit().putString("dispositivo", it).apply()
    }

    private val _libro = MutableStateFlow(base.libro())
    val libro: StateFlow<Libro> = _libro

    fun recargar() { _libro.value = base.libro() }

    private fun cambiado(empujar: Boolean = true) {
        _libro.value = base.libro()
        Avisos.programar(ctx)
        if (empujar) Sincronizar.pronto(ctx)
        avisarAElysium()
    }

    // ------------------------------------------------------------ widgets (los dibuja Elysium Móvil)

    /** Le manda a Elysium los hábitos de hoy para sus widgets (si no está instalado, no pasa nada). */
    fun avisarAElysium() {
        runCatching { Elysium.enviar(ctx, ParaElysium.datos(_libro.value, LocalDate.now())) }
    }

    /** Una orden de un widget de Elysium (`habito_hecho` / `habito_deshacer`). True si ha cambiado algo. */
    fun ordenDeElysium(orden: String?, id: String?): Boolean {
        val r = ParaElysium.orden(_libro.value, orden, id, LocalDate.now(), dispositivo) ?: return false
        base.guardar(r)
        cambiado()
        return true
    }

    // ------------------------------------------------------------ hábitos

    /** Crea un hábito a partir de lo que has escrito. */
    fun crear(texto: String): Habito {
        val l = _libro.value
        val h = TextoNatural.leer(texto, LocalDate.now(), dispositivo = dispositivo).habito
            .copy(orden = (l.habitos.maxOfOrNull { it.orden } ?: -1) + 1, actualizado = System.currentTimeMillis())
        base.guardar(h)
        cambiado()
        return h
    }

    fun guardar(h: Habito) {
        base.guardar(h.copy(actualizado = System.currentTimeMillis(), dispositivo = dispositivo))
        cambiado()
    }

    fun archivar(h: Habito, si: Boolean = true) = guardar(h.copy(archivado = si))

    /** Lo borra (queda una «lápida» para que el borrado llegue a la tablet). */
    fun borrar(h: Habito) = guardar(h.copy(borrado = true))

    /** Cambia el orden de la lista (ids en el orden nuevo). */
    fun ordenar(ids: List<String>) {
        val l = _libro.value
        ids.forEachIndexed { i, id -> l.habito(id)?.let { base.guardar(it.copy(orden = i, actualizado = System.currentTimeMillis(), dispositivo = dispositivo)) } }
        cambiado()
    }

    // ------------------------------------------------------------ registros

    /** Tocar un hábito: marca/desmarca o suma [cuanto] (vasos, minutos…). */
    fun marcar(h: Habito, fecha: LocalDate = LocalDate.now(), cuanto: Int = 1) {
        base.guardar(Progreso.marcar(_libro.value, h, fecha, cuanto, dispositivo))
        cambiado()
    }

    fun poner(h: Habito, fecha: LocalDate, valor: Int) {
        base.guardar(Progreso.poner(_libro.value, h, fecha, valor, dispositivo))
        cambiado()
    }

    /** Completar del todo (el botón «Hecho» del aviso). */
    fun completar(id: String, fecha: LocalDate = LocalDate.now()) {
        val h = _libro.value.habito(id) ?: return
        val v = when (h.tipo) { Habito.Tipo.DEJAR -> 0; Habito.Tipo.SI_NO -> 1; else -> h.meta }
        poner(h, fecha, v)
    }

    fun nota(h: Habito, fecha: LocalDate, texto: String) {
        val r = _libro.value.registro(h.id, fecha) ?: Registro(h.id, fecha, 0)
        base.guardar(r.copy(nota = texto.take(500), actualizado = System.currentTimeMillis(), dispositivo = dispositivo))
        cambiado()
    }

    // ------------------------------------------------------------ juntar, importar, exportar

    /** Junta lo de otro aparato (o un archivo) con lo de aquí. */
    fun juntar(otro: Libro, empujar: Boolean = true) {
        val junto = Sincro.fusionar(_libro.value, otro)
        if (junto.habitos != _libro.value.habitos || junto.registros.toSet() != _libro.value.registros.toSet()) {
            base.reemplazar(junto)
            cambiado(empujar)
        }
    }

    /** Importa un JSON de Ethia o de Glaux (todo lo que entiende [Sincro.deJson]). Devuelve cuántos hábitos trae. */
    fun importar(texto: String): Int {
        val otro = Sincro.deJson(JSONObject(texto))
        juntar(otro)
        return otro.habitos.count { !it.borrado }
    }

    fun exportar(): String = Sincro.aJson(_libro.value).toString(2)
    fun exportarParaGlaux(): String = Sincro.aGlaux(_libro.value).toString(2)

    /** Aplica un evento de la casa; devuelve el resultado para eco_hecho (o null si no es para Ethia). */
    fun aplicar(e: EventoEco): String? {
        return when (val ef = EventosEco.aplicar(_libro.value, e, LocalDate.now(), dispositivo)) {
            is Efecto.Registrar -> { base.guardar(ef.registro); cambiado(empujar = false); ef.resultado }
            is Efecto.Crear -> { base.guardar(ef.habito); cambiado(empujar = false); ef.resultado }
            is Efecto.Igual, is Efecto.Error -> ef.resultado
            Efecto.Ajeno -> null
        }
    }

    // ------------------------------------------------------------ ajustes sencillos

    var ultimoEvento: Long
        get() = prefs.getLong("ultimoEvento", 0)
        set(v) = prefs.edit().putLong("ultimoEvento", v).apply()

    companion object {
        @Volatile private var unico: Ethia? = null
        fun de(ctx: Context): Ethia = unico ?: synchronized(this) { unico ?: Ethia(ctx.applicationContext).also { unico = it } }

        /** Tras la mudanza: lo que había en memoria (este aparato, tus hábitos) se vuelve a leer de cero. */
        fun olvidar() = synchronized(this) { unico = null }
    }
}
