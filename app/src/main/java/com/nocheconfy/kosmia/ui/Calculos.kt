package com.nocheconfy.kosmia.ui

import com.nocheconfy.kosmia.logica.Dia
import com.nocheconfy.kosmia.logica.Estadisticas
import com.nocheconfy.kosmia.logica.Frecuencia
import com.nocheconfy.kosmia.logica.Habito
import com.nocheconfy.kosmia.logica.HoyHabito
import com.nocheconfy.kosmia.logica.Libro
import com.nocheconfy.kosmia.logica.Progreso
import com.nocheconfy.kosmia.logica.Rachas
import com.nocheconfy.kosmia.logica.Recordatorios
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Los textos de la interfaz: cortos, concretos y en español de aquí. */
object Textos {
    val es: Locale = Locale.forLanguageTag("es-ES")
    private val largo = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", es)
    private val corto = DateTimeFormatter.ofPattern("EEEE d", es)
    private val mes = DateTimeFormatter.ofPattern("MMMM yyyy", es)

    private fun mayus(s: String) = s.replaceFirstChar { it.titlecase(es) }

    /** «Miércoles, 23 de diciembre». */
    fun fechaLarga(d: LocalDate) = mayus(largo.format(d))

    /** «Miércoles 23». */
    fun diaCorto(d: LocalDate) = mayus(corto.format(d))

    /** «Diciembre 2026». */
    fun mes(d: LocalDate) = mayus(mes.format(d))

    fun hora(t: LocalTime) = "%02d:%02d".format(t.hour, t.minute)

    /** «21 – 27 de diciembre» (o «28 de diciembre – 3 de enero» si cambia de mes). */
    fun rangoSemana(lunes: LocalDate): String {
        val domingo = lunes.plusDays(6)
        val m1 = lunes.month.getDisplayName(java.time.format.TextStyle.FULL, es)
        val m2 = domingo.month.getDisplayName(java.time.format.TextStyle.FULL, es)
        return if (m1 == m2) "${lunes.dayOfMonth} – ${domingo.dayOfMonth} de $m2"
        else "${lunes.dayOfMonth} de $m1 – ${domingo.dayOfMonth} de $m2"
    }

    /** La frase de debajo de «Hoy». */
    fun resumenHoy(dia: Dia): String = when {
        dia.total == 0 -> "Hoy no te toca nada. Escribe abajo lo que quieras empezar."
        dia.hechos == dia.total -> "${dia.hechos} de ${dia.total}. Día cerrado: mañana más."
        dia.total - dia.hechos == 1 -> "${dia.hechos} de ${dia.total} hechos. Te queda 1 para cerrar el día."
        else -> "${dia.hechos} de ${dia.total} hechos. Te quedan ${dia.total - dia.hechos} para cerrar el día."
    }

    fun dias(n: Int) = if (n == 1) "1 día" else "$n días"

    /** La segunda línea de cada hábito en la lista. */
    fun subtitulo(hh: HoyHabito): String {
        val h = hh.habito
        val aviso = h.recordatorios.firstOrNull()?.let { " · aviso ${hora(it)}" }.orEmpty()
        return when {
            h.tipo == Habito.Tipo.DEJAR -> "${dias(hh.racha)} sin$aviso"
            h.tipo == Habito.Tipo.CANTIDAD -> "${hh.valor} de ${h.meta} ${h.unidad}".trim()
            h.tipo == Habito.Tipo.TIEMPO -> "${hh.valor} de ${h.meta} min"
            hh.periodo != null -> {
                val (n, meta) = hh.periodo
                val cuando = if (h.frecuencia is Frecuencia.VecesMes) "este mes" else "esta semana"
                "$n de $meta $cuando"
            }
            hh.racha >= 2 -> "Racha de ${dias(hh.racha)}"
            h.motivo.isNotBlank() -> h.motivo
            else -> h.frecuencia.texto + aviso
        }
    }

    /** Lo que va en la esquina de una tarjeta: «6/8», «35'», «9 d». */
    fun valorCorto(hh: HoyHabito): String? {
        val h = hh.habito
        return when (h.tipo) {
            Habito.Tipo.CANTIDAD -> "${hh.valor}/${h.meta}"
            Habito.Tipo.TIEMPO -> "${hh.valor}′"
            Habito.Tipo.DEJAR -> "${hh.racha} d"
            Habito.Tipo.SI_NO -> hh.periodo?.let { "${it.first}/${it.second}" }
        }
    }

    /** «Hecho a las 07:42» si se marcó hoy (sale del registro). */
    fun hechoA(libro: Libro, h: Habito, fecha: LocalDate): String? {
        val r = libro.registro(h.id, fecha) ?: return null
        if (!h.cumple(r.valor) || h.tipo == Habito.Tipo.DEJAR) return null
        val cuando = Instant.ofEpochMilli(r.actualizado).atZone(ZoneId.systemDefault())
        return if (cuando.toLocalDate() == fecha) "Hecho a las ${hora(cuando.toLocalTime())}" else "Hecho"
    }

    /** «Noche · 22:00» (la etiqueta de la carta). */
    fun cuando(h: Habito): String {
        val hora = Calculos.horaDe(h)
        return when {
            h.momento != Habito.Momento.CUALQUIERA && hora != null -> "${h.momento.nombre} · ${hora(hora)}"
            hora != null -> hora(hora)
            else -> "Cuando quieras"
        }
    }
}

/** Cálculos de la interfaz que no están en la lógica (y se pueden probar sin pantalla). */
object Calculos {
    /** La hora de un hábito en «Tu día»: su primer aviso o, si no, la del momento del día. */
    fun horaDe(h: Habito): LocalTime? =
        h.recordatorios.minOrNull() ?: if (h.momento == Habito.Momento.CUALQUIERA) null else Recordatorios.horaDe(h.momento)

    fun lunes(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** Cuántos comodines le quedan esta semana a un hábito (días que tocaban y no se hicieron, antes de hoy). */
    fun comodinesLibres(libro: Libro, h: Habito, hoy: LocalDate): Int {
        if (h.tipo == Habito.Tipo.DEJAR || h.frecuencia.flexible) return 0
        var usados = 0
        var d = lunes(hoy)
        while (d.isBefore(hoy)) {
            if (h.toca(d) && !h.cumple(libro.valor(h.id, d))) usados++
            d = d.plusDays(1)
        }
        return (h.comodines - usados).coerceAtLeast(0)
    }

    /** El total de comodines libres de todos los hábitos de hoy. */
    fun comodinesHoy(libro: Libro, dia: Dia, hoy: LocalDate) = dia.habitos.sumOf { comodinesLibres(libro, it.habito, hoy) }

    /** El aro de cada uno de los últimos [n] días (el último es hoy). */
    fun ultimosDias(libro: Libro, hoy: LocalDate, n: Int = 7): List<Float> =
        (n - 1 downTo 0).map { Progreso.dia(libro, hoy.minusDays(it.toLong())).let { d -> if (d.total == 0) 0f else d.anillo } }

    /** Días cerrados del todo entre dos fechas. */
    fun diasCerrados(libro: Libro, desde: LocalDate, hasta: LocalDate): Int {
        var n = 0
        var d = desde
        while (!d.isAfter(hasta)) {
            val dia = Progreso.dia(libro, d)
            if (dia.total > 0 && dia.hechos == dia.total) n++
            d = d.plusDays(1)
        }
        return n
    }

    data class Resumen(val porcentaje: Int, val hechos: Int, val tocaban: Int, val mejorRacha: Int)

    /** Resumen de un tramo (semana o mes) hasta hoy como mucho. */
    fun resumen(libro: Libro, desde: LocalDate, hasta: LocalDate, hoy: LocalDate): Resumen {
        val fin = minOf(hasta, hoy)
        var hechos = 0
        var tocaban = 0
        var d = desde
        while (!d.isAfter(fin)) {
            val dia = Progreso.dia(libro, d)
            hechos += dia.hechos
            tocaban += dia.total
            d = d.plusDays(1)
        }
        val mejor = libro.activos.maxOfOrNull { Rachas.mejor(libro, it, hoy) } ?: 0
        val pct = if (tocaban == 0) 0 else Math.round(hechos * 100f / tocaban)
        return Resumen(pct, hechos, tocaban, mejor)
    }

    /** Fila de la semana de un hábito: null = no tocaba, si no el progreso de ese día (los días futuros, -1). */
    fun semanaDe(libro: Libro, h: Habito, lunes: LocalDate, hoy: LocalDate): List<Float?> = (0..6).map { i ->
        val d = lunes.plusDays(i.toLong())
        when {
            d.isAfter(hoy) -> if (h.toca(d)) -1f else null
            !h.toca(d) -> null
            else -> h.progreso(libro.valor(h.id, d))
        }
    }

    /** Porcentaje de cumplimiento de un hábito en los últimos 30 días. */
    fun mes(libro: Libro, h: Habito, hoy: LocalDate): Int =
        Math.round(Estadisticas.cumplimiento(libro, h, hoy.minusDays(29), hoy) * 100)

    /** Los mejores días de la semana: los dos con más cumplimiento (si hay datos). */
    fun mejoresDias(valores: FloatArray): List<Int> =
        valores.withIndex().filter { it.value > 0f }.sortedByDescending { it.value }.take(2).map { it.index }.sorted()

    /** La siguiente cosa que toca hoy después de [ahora] (sin hacer). */
    fun siguiente(dia: Dia, ahora: LocalTime): HoyHabito? =
        dia.pendientes.filter { horaDe(it.habito) != null }.sortedBy { horaDe(it.habito) }
            .firstOrNull { !horaDe(it.habito)!!.isBefore(ahora.minusMinutes(90)) }
            ?: dia.pendientes.firstOrNull()

    /** Cuánto suma un toque en «+»: 1 en cantidades, 5 minutos en tiempo. */
    fun paso(h: Habito): Int = if (h.tipo == Habito.Tipo.TIEMPO) 5 else 1
}
