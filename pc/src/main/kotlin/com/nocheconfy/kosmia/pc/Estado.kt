package com.nocheconfy.kosmia.pc

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import com.nocheconfy.kosmia.logica.Habito
import com.nocheconfy.kosmia.logica.Libro
import com.nocheconfy.kosmia.logica.Progreso
import com.nocheconfy.kosmia.logica.Registro
import com.nocheconfy.kosmia.logica.Sincro
import com.nocheconfy.kosmia.logica.TextoNatural
import com.nocheconfy.kosmia.ui.tema.Iconos
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Las páginas de la barra de la izquierda (Ctrl + su número). «Tu día» va dentro de Hoy cuando cabe. */
enum class Pagina(val nombre: String, val icono: ImageVector, val tecla: String) {
    HOY("Hoy", IconosPc.hoy, "1"),
    DIA("Tu día", Iconos.horario, "2"),
    UNA("Una a una", Iconos.cartas, "3"),
    HABITOS("Tus hábitos", Iconos.mosaico, "4"),
    SEMANA("Semana y año", Iconos.grafica, "5"),
    AJUSTES("Ajustes", Iconos.ajustes, ","),
}

/** El menú del clic derecho sobre un hábito: cuál y dónde (en la ventana). */
data class Menu(val habito: String, val donde: Offset)

/** Cómo va la casa (la sincronización con el móvil y Ágora): lo mismo que enseña el móvil en Ajustes. */
data class Casa(
    val conectada: Boolean, val nombre: String, val enCola: Int, val aparatos: List<Pair<String, String>>, val hace: String,
    val sincronizando: Boolean = false, val error: String? = null,
)

/** Lo que tapa la página: la hoja de un hábito (nuevo o para cambiarlo), traer una copia o confirmar un borrado. */
sealed class Hoja {
    data class Editar(val id: String?) : Hoja()
    data class Traer(val json: String, val desde: String) : Hoja()
    data class Borrar(val id: String) : Hoja()
}

/**
 * Todo lo que ve la ventana y lo que se puede hacer. El libro es el de siempre (logica/Habito.kt); cada cambio
 * pasa por [cambiar], que lo guarda (Almacen) y avisa a la casa (CasaPc) y a los avisos.
 */
class Estado(libro: Libro, val hoy: () -> LocalDate, val ahora: () -> LocalTime, val dispositivo: String = "pc") {
    var libro by mutableStateOf(libro)
        private set
    var pagina by mutableStateOf(Pagina.HOY)
    /** El día que se mira en Hoy (Alt + ← para ir a ayer y marcar lo que se te olvidó). */
    var dia by mutableStateOf<LocalDate?>(null)
    /** El hábito elegido (con las flechas o un clic): Espacio lo marca, Intro abre su ficha. */
    var elegido by mutableStateOf<String?>(null)
    var menu by mutableStateOf<Menu?>(null)
    var hoja by mutableStateOf<Hoja?>(null)
    var escrito by mutableStateOf("")
    /** Si se está escribiendo en un cuadro (entonces Espacio y las flechas son del texto, no atajos). */
    var escribiendo by mutableStateOf(false)
    /** Si se está arrastrando un archivo encima de la ventana (para traerlo). */
    var arrastrando by mutableStateOf(false)
    var aviso by mutableStateOf<Aviso?>(null)
    var casa by mutableStateOf(Casa(false, "", 0, emptyList(), ""))
    /** Para las capturas: el ratón «encima» de algo (en la ventana de verdad lo pone el ratón). */
    var encima by mutableStateOf<String?>(null)
    /** Lo que has dejado para luego (id → a qué hora te lo vuelve a recordar). */
    val luego = mutableStateMapOf<String, LocalDateTime>()
    /** En «Una a una», lo saltado hoy (vuelve al final de la fila). */
    val saltados = mutableStateMapOf<String, Int>()

    /** Lo de fuera: guardar, sincronizar, reprogramar avisos (lo pone Main.kt; en las capturas no hace nada). */
    var alCambiar: (Libro) -> Unit = {}
    /** Lo de fuera que piden los botones y los atajos (Main.kt): la casa, los archivos, las opciones de Windows. */
    var alSincronizar: () -> Unit = {}
    var alTraerArchivo: () -> Unit = {}
    var alGuardarArchivo: () -> Unit = {}
    var unirse: suspend (String) -> String? = { "Sin casa en este modo." }
    var salirDeCasa: suspend () -> Unit = {}
    var opciones by mutableStateOf(Opciones())
    var alCambiarOpciones: (Opciones) -> Unit = { opciones = it }
    /** Ctrl + Intro en la hoja de un hábito (la pone la hoja mientras está abierta). */
    var alGuardarHoja: (() -> Unit)? = null

    /** Ajustes › En Windows. [puedeArrancar]: solo con Kosmia instalada (si no, no hay .exe que poner). */
    data class Opciones(val avisos: Boolean = true, val bandeja: Boolean = true, val arranque: Boolean = false, val puedeArrancar: Boolean = true, val sonidos: Boolean = true)

    /** Un aviso abajo, con su «Deshacer» si lo tiene. */
    data class Aviso(val texto: String, val accion: String? = null, val alPulsar: (() -> Unit)? = null, val n: Long = System.nanoTime())

    fun avisar(t: String, accion: String? = null, alPulsar: (() -> Unit)? = null) { aviso = Aviso(t, accion, alPulsar) }

    fun habito(id: String?) = id?.let { libro.habito(it) }

    /** El día que se ve en Hoy (en las demás páginas, siempre hoy). */
    val fecha: LocalDate get() = if (pagina == Pagina.HOY || pagina == Pagina.DIA) dia ?: hoy() else hoy()
    /** Ctrl + N: lo sube para que el cuadro de escribir se enfoque en cuanto esté en pantalla. */
    var pedirEscribir by mutableStateOf(0)

    /** Todo cambio pasa por aquí. */
    fun cambiar(nuevo: Libro) {
        if (nuevo == libro) return
        libro = nuevo
        alCambiar(nuevo)
    }

    private fun poner(r: Registro) = cambiar(libro.copy(registros = libro.registros.filterNot { it.habito == r.habito && it.fecha == r.fecha } + r))

    private fun ponerHabito(h: Habito) = cambiar(libro.copy(habitos = libro.habitos.filterNot { it.id == h.id } + h))

    /** Un toque en el botón de la fila: marca o desmarca; en cantidades y tiempos suma un paso. */
    fun tocar(h: Habito, fecha: LocalDate = this.fecha, cuanto: Int = 1) {
        val antes = h.cumple(libro.valor(h.id, fecha))
        poner(Progreso.marcar(libro, h, fecha, cuanto, dispositivo))
        val despues = h.cumple(libro.valor(h.id, fecha))
        Sonidos.oir(when { despues && !antes -> "marcar"; antes && !despues -> "desmarcar"; else -> "tic" })
        if (despues && h.tipo != Habito.Tipo.DEJAR) luego.remove(h.id)
    }

    /** «Una a una», →: este al final de la fila (vuelve a salir cuando pases los demás). */
    fun saltar(h: Habito) {
        saltados[h.id] = (saltados.values.maxOrNull() ?: 0) + 1
        Sonidos.oir("deslizar")
    }

    /** Espacio: lo deja hecho del todo (o lo deshace si ya lo estaba). */
    fun alternar(h: Habito, fecha: LocalDate = this.fecha) {
        val v = libro.valor(h.id, fecha)
        val nuevo = when (h.tipo) {
            Habito.Tipo.SI_NO, Habito.Tipo.DEJAR -> if (v >= 1) 0 else 1
            else -> if (h.cumple(v)) 0 else h.meta
        }
        poner(Progreso.poner(libro, h, fecha, nuevo, dispositivo))
        if (h.cumple(nuevo) && h.tipo != Habito.Tipo.DEJAR) luego.remove(h.id)
        Sonidos.oir(if (h.cumple(nuevo)) "marcar" else "desmarcar")
    }

    /** Crea un hábito con lo escrito («leer 20 min a las 22h»). */
    fun crear(texto: String): Habito? {
        if (texto.isBlank()) return null
        val h = TextoNatural.leer(texto.trim(), hoy(), dispositivo = dispositivo).habito
            .copy(orden = (libro.habitos.maxOfOrNull { it.orden } ?: -1) + 1, actualizado = System.currentTimeMillis())
        ponerHabito(h)
        escrito = ""
        Sonidos.oir("crear")
        val cuando = if (h.toca(hoy())) "" else " · ${h.frecuencia.texto.lowercase()}"
        avisar("Creado: ${h.nombre}$cuando", "Deshacer") { borrar(h, avisando = false) }
        return h
    }

    fun guardar(h: Habito) = ponerHabito(h.copy(actualizado = System.currentTimeMillis(), dispositivo = dispositivo))

    fun archivar(h: Habito, si: Boolean = true) {
        guardar(h.copy(archivado = si))
        if (si) avisar("${h.nombre}, archivado", "Deshacer") { archivar(h, false) }
        else avisar("${h.nombre} vuelve a tu lista")
    }

    /** Lo borra (queda una «lápida» para que el borrado llegue al móvil). */
    fun borrar(h: Habito, avisando: Boolean = true) {
        guardar(h.copy(borrado = true))
        if (elegido == h.id) elegido = null
        if (avisando) { Sonidos.oir("deslizar"); avisar("Borrado: ${h.nombre}", "Deshacer") { guardar(h.copy(borrado = false)) } }
    }

    /** «Luego»: te lo vuelve a recordar en 30 minutos. */
    fun dejarParaLuego(h: Habito) {
        val cuando = LocalDateTime.of(hoy(), ahora()).plusMinutes(30)
        luego[h.id] = cuando
        avisar("Te lo recuerdo a las ${com.nocheconfy.kosmia.ui.Textos.hora(cuando.toLocalTime())}")
    }

    /** El comodín de hoy: no lo haces, pero la racha sigue (como en el móvil, queda una nota). */
    fun comodin(h: Habito) {
        val r = libro.registro(h.id, hoy()) ?: Registro(h.id, hoy(), 0)
        poner(r.copy(nota = "Comodín", actualizado = System.currentTimeMillis(), dispositivo = dispositivo))
        Sonidos.oir("racha")
        avisar("Comodín usado: tu racha sigue.")
    }

    /** Junta lo de otro aparato o de una copia con lo de aquí (gana el cambio más nuevo; nada se borra solo). */
    fun juntar(otro: Libro) = cambiar(Sincro.fusionar(libro, otro))

    /** Trae una copia de Kosmia o de Glaux. Devuelve cuántos hábitos traía. */
    fun importar(texto: String): Int {
        val otro = Sincro.deJson(JSONObject(texto))
        juntar(otro)
        return otro.habitos.count { !it.borrado }
    }

    fun exportar(): String = Sincro.aJson(libro).toString(2)

    /** Lo que llega de la casa (otra Kosmia, un evento de Ágora): se aplica sin volver a avisar a la casa. */
    var sinEmpujar = false
    fun desdeLaCasa(bloque: () -> Unit) { sinEmpujar = true; try { bloque() } finally { sinEmpujar = false } }
}
