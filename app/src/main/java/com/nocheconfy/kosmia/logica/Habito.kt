package com.nocheconfy.kosmia.logica

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/**
 * Un hábito de Kosmia. Cuatro clases:
 * - SI_NO: hecho o no (meditar, hacer la cama).
 * - CANTIDAD: llegar a una meta contando (8 vasos de agua, 20 páginas).
 * - TIEMPO: llegar a unos minutos (30 min de lectura).
 * - DEJAR: algo que quieres dejar: cuenta los días sin hacerlo; un registro es una recaída.
 */
data class Habito(
    val id: String,
    val nombre: String,
    /** Clave del icono (las mismas que Glaux: agua, leer, gimnasio…). */
    val icono: String = "diario",
    /** Color ARGB (el que eliges en la rueda de color). */
    val color: Int = 0xFFE2E2E7.toInt(),
    val tipo: Tipo = Tipo.SI_NO,
    /** Meta del día: veces, unidades o minutos (1 para SI_NO). */
    val meta: Int = 1,
    /** «vasos», «páginas», «min»… (para CANTIDAD; TIEMPO usa minutos). */
    val unidad: String = "",
    val frecuencia: Frecuencia = Frecuencia.Diario,
    val momento: Momento = Momento.CUALQUIERA,
    val recordatorios: List<LocalTime> = emptyList(),
    /** Por qué lo haces (sale cuando flojeas). */
    val motivo: String = "",
    /** Días que puedes saltarte cada semana sin romper la racha (sin culpa). */
    val comodines: Int = 1,
    val inicio: LocalDate = LocalDate.now(),
    /** Reto con fin (30 días sin azúcar) o null. */
    val fin: LocalDate? = null,
    val archivado: Boolean = false,
    /** Borrado (se guarda como «lápida» para que el borrado llegue a los demás aparatos). */
    val borrado: Boolean = false,
    val orden: Int = 0,
    /** Para sincronizar (el cambio más nuevo gana). */
    val actualizado: Long = System.currentTimeMillis(),
    val dispositivo: String = "",
) {
    enum class Tipo(val nombre: String) { SI_NO("Hecho o no"), CANTIDAD("Cantidad"), TIEMPO("Tiempo"), DEJAR("Dejar de") }

    /** Cuándo en el día (ordena la lista de hoy). */
    enum class Momento(val nombre: String) { MANANA("Mañana"), TARDE("Tarde"), NOCHE("Noche"), CUALQUIERA("Cuando sea") }

    /** Si el registro de un día llega a la meta. */
    fun cumple(valor: Int): Boolean = when (tipo) {
        Tipo.DEJAR -> valor == 0
        Tipo.SI_NO -> valor >= 1
        else -> valor >= meta.coerceAtLeast(1)
    }

    /** Progreso de un día 0..1. */
    fun progreso(valor: Int): Float = when (tipo) {
        Tipo.DEJAR -> if (valor == 0) 1f else 0f
        Tipo.SI_NO -> if (valor >= 1) 1f else 0f
        else -> (valor.toFloat() / meta.coerceAtLeast(1)).coerceIn(0f, 1f)
    }

    /** Si existe ese día (entre su inicio y su fin, y no archivado). */
    fun vivo(fecha: LocalDate) = !borrado && !fecha.isBefore(inicio) && (fin == null || !fecha.isAfter(fin))

    /** Si toca ese día. Los de «X veces por semana/mes» tocan cualquier día hasta llegar a la meta. */
    fun toca(fecha: LocalDate): Boolean = vivo(fecha) && frecuencia.toca(fecha, inicio)
}

/** Con qué frecuencia toca un hábito. */
sealed class Frecuencia {
    abstract fun toca(fecha: LocalDate, inicio: LocalDate): Boolean
    abstract val texto: String

    /** Si la meta es por semana o por mes (no por día). */
    open val flexible: Boolean get() = false

    object Diario : Frecuencia() {
        override fun toca(fecha: LocalDate, inicio: LocalDate) = true
        override val texto = "Cada día"
    }

    data class Dias(val dias: Set<DayOfWeek>) : Frecuencia() {
        override fun toca(fecha: LocalDate, inicio: LocalDate) = fecha.dayOfWeek in dias
        override val texto: String
            get() = when {
                dias.size == 7 -> "Cada día"
                dias == setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY) -> "Fines de semana"
                dias == DayOfWeek.entries.take(5).toSet() -> "Entre semana"
                else -> DayOfWeek.entries.filter { it in dias }.joinToString(" ") { INICIALES[it.value - 1] }
            }
    }

    data class CadaNDias(val n: Int) : Frecuencia() {
        override fun toca(fecha: LocalDate, inicio: LocalDate) = ChronoUnit.DAYS.between(inicio, fecha).let { it >= 0 && it % n.coerceAtLeast(1) == 0L }
        override val texto get() = if (n == 2) "Un día sí y otro no" else "Cada $n días"
    }

    data class VecesSemana(val veces: Int) : Frecuencia() {
        override fun toca(fecha: LocalDate, inicio: LocalDate) = true
        override val flexible get() = true
        override val texto get() = if (veces == 1) "Una vez por semana" else "$veces veces por semana"
    }

    data class VecesMes(val veces: Int) : Frecuencia() {
        override fun toca(fecha: LocalDate, inicio: LocalDate) = true
        override val flexible get() = true
        override val texto get() = if (veces == 1) "Una vez al mes" else "$veces veces al mes"
    }

    companion object {
        val INICIALES = listOf("L", "M", "X", "J", "V", "S", "D")
    }
}

/** Lo hecho un día: el valor (veces, unidades, minutos; o 1 = recaída en DEJAR) y una nota opcional. */
data class Registro(
    val habito: String,
    val fecha: LocalDate,
    val valor: Int,
    val nota: String = "",
    val actualizado: Long = System.currentTimeMillis(),
    val dispositivo: String = "",
)

/** Todo lo de Kosmia en memoria: hábitos y registros (por hábito y día). */
data class Libro(val habitos: List<Habito>, val registros: List<Registro>) {
    private val porClave: Map<Pair<String, LocalDate>, Registro> by lazy { registros.associateBy { it.habito to it.fecha } }

    fun valor(habito: String, fecha: LocalDate): Int = porClave[habito to fecha]?.valor ?: 0
    fun registro(habito: String, fecha: LocalDate): Registro? = porClave[habito to fecha]
    fun habito(id: String) = habitos.firstOrNull { it.id == id && !it.borrado }
    val activos get() = habitos.filter { !it.archivado && !it.borrado }.sortedWith(compareBy({ it.momento.ordinal }, { it.orden }))
}
