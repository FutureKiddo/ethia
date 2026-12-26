package com.nocheconfy.kosmia.logica

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** Cómo va un hábito hoy: su valor, su meta y si ya está, más lo que lleva de la semana/mes si es flexible. */
data class HoyHabito(
    val habito: Habito,
    val valor: Int,
    val progreso: Float,
    val hecho: Boolean,
    /** Para «X veces por semana/mes»: cuántas lleva en ese periodo (contando hoy) y la meta. */
    val periodo: Pair<Int, Int>? = null,
    val racha: Int = 0,
)

/** El día de hoy: lo que toca, cuánto llevas (el anillo) y lo pendiente por momento del día. */
data class Dia(val fecha: LocalDate, val habitos: List<HoyHabito>) {
    val total get() = habitos.size
    val hechos get() = habitos.count { it.hecho }
    /** El anillo de hoy 0..1 (cuenta el progreso parcial de cantidades y tiempos). */
    val anillo: Float get() = if (habitos.isEmpty()) 0f else habitos.sumOf { it.progreso.toDouble() }.toFloat() / habitos.size
    val pendientes get() = habitos.filter { !it.hecho }
    fun porMomento(): Map<Habito.Momento, List<HoyHabito>> = habitos.groupBy { it.habito.momento }.toSortedMap()
}

object Progreso {

    /** Lo de un día. Los flexibles ya cumplidos en su semana/mes no salen (no agobian). */
    fun dia(libro: Libro, fecha: LocalDate): Dia {
        val lista = libro.activos.filter { it.toca(fecha) }.mapNotNull { h ->
            val v = libro.valor(h.id, fecha)
            val periodo = periodo(libro, h, fecha)
            if (periodo != null && periodo.first >= periodo.second && !h.cumple(v)) return@mapNotNull null
            HoyHabito(h, v, h.progreso(v), h.cumple(v), periodo, Rachas.actual(libro, h, fecha))
        }
        return Dia(fecha, lista)
    }

    /** Para hábitos flexibles: cuántos días cumplidos lleva en su semana (lunes a domingo) o mes, y la meta. */
    fun periodo(libro: Libro, h: Habito, fecha: LocalDate): Pair<Int, Int>? {
        val (desde, hasta, meta) = when (val f = h.frecuencia) {
            is Frecuencia.VecesSemana -> Triple(fecha.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)), fecha.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)), f.veces)
            is Frecuencia.VecesMes -> Triple(fecha.withDayOfMonth(1), fecha.with(TemporalAdjusters.lastDayOfMonth()), f.veces)
            else -> return null
        }
        var d = desde
        var n = 0
        while (!d.isAfter(hasta)) {
            if (h.cumple(libro.valor(h.id, d)) && libro.registro(h.id, d) != null) n++
            d = d.plusDays(1)
        }
        return n to meta
    }

    /** Marcar o desmarcar (SI_NO) o sumar (CANTIDAD/TIEMPO). Devuelve el registro nuevo. */
    fun marcar(libro: Libro, h: Habito, fecha: LocalDate, cuanto: Int = 1, dispositivo: String = "", ahora: Long = System.currentTimeMillis()): Registro {
        val antes = libro.valor(h.id, fecha)
        val nuevo = when (h.tipo) {
            Habito.Tipo.SI_NO -> if (antes >= 1) 0 else 1
            Habito.Tipo.DEJAR -> if (antes >= 1) 0 else 1
            else -> (antes + cuanto).coerceAtLeast(0)
        }
        return Registro(h.id, fecha, nuevo, libro.registro(h.id, fecha)?.nota ?: "", ahora, dispositivo)
    }

    /** Poner un valor exacto (el campo de minutos, «hecho» desde otra app…). */
    fun poner(libro: Libro, h: Habito, fecha: LocalDate, valor: Int, dispositivo: String = "", ahora: Long = System.currentTimeMillis()) =
        Registro(h.id, fecha, valor.coerceAtLeast(0), libro.registro(h.id, fecha)?.nota ?: "", ahora, dispositivo)
}

object Rachas {
    /**
     * Racha actual en días (o en semanas/meses cumplidos si es flexible). Amable:
     * - hoy sin hacer todavía no rompe nada;
     * - cada semana puedes saltarte [Habito.comodines] días que tocaban sin romperla (no suman, pero no cortan).
     * DEJAR: días seguidos sin recaer.
     */
    fun actual(libro: Libro, h: Habito, hoy: LocalDate): Int {
        if (h.tipo == Habito.Tipo.DEJAR) return diasSin(libro, h, hoy)
        if (h.frecuencia.flexible) return periodosSeguidos(libro, h, hoy)
        var d = hoy
        // hoy no cuenta en contra si aún no está hecho
        if (!h.cumple(libro.valor(h.id, d))) d = d.minusDays(1)
        var racha = 0
        val saltosPorSemana = HashMap<LocalDate, Int>()
        var vueltas = 0
        while (!d.isBefore(h.inicio) && vueltas < 3660) {
            vueltas++
            if (h.toca(d)) {
                if (h.cumple(libro.valor(h.id, d))) racha++
                else {
                    val lunes = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    val usados = saltosPorSemana.getOrDefault(lunes, 0)
                    if (usados < h.comodines) saltosPorSemana[lunes] = usados + 1 else break
                }
            }
            d = d.minusDays(1)
        }
        return racha
    }

    /** La mejor racha de la historia (mismas reglas). */
    fun mejor(libro: Libro, h: Habito, hoy: LocalDate): Int {
        if (h.tipo == Habito.Tipo.DEJAR) {
            // el tramo más largo entre recaídas
            val recaidas = libro.registros.filter { it.habito == h.id && it.valor > 0 }.map { it.fecha }.sorted()
            var antes = h.inicio
            var mejor = 0L
            for (r in recaidas) {
                mejor = maxOf(mejor, ChronoUnit.DAYS.between(antes, r))
                antes = r.plusDays(1)
            }
            return maxOf(mejor, ChronoUnit.DAYS.between(antes, hoy) + 1).toInt()
        }
        var mejor = 0
        var d = h.inicio
        while (!d.isAfter(hoy)) {
            if (h.toca(d) && h.cumple(libro.valor(h.id, d))) mejor = maxOf(mejor, actual(libro, h, d))
            d = d.plusDays(1)
        }
        return mejor
    }

    private fun diasSin(libro: Libro, h: Habito, hoy: LocalDate): Int {
        val ultima = libro.registros.filter { it.habito == h.id && it.valor > 0 && !it.fecha.isAfter(hoy) }.maxOfOrNull { it.fecha }
        val desde = ultima?.plusDays(1) ?: h.inicio
        return (ChronoUnit.DAYS.between(desde, hoy) + 1).toInt().coerceAtLeast(0)
    }

    private fun periodosSeguidos(libro: Libro, h: Habito, hoy: LocalDate): Int {
        val semanal = h.frecuencia is Frecuencia.VecesSemana
        var ref = hoy
        var n = 0
        // el periodo en curso cuenta si ya está cumplido; si no, se empieza por el anterior
        val actual = Progreso.periodo(libro, h, ref)!!
        if (actual.first >= actual.second) n++
        ref = if (semanal) ref.minusWeeks(1) else ref.minusMonths(1)
        while (!ref.isBefore(h.inicio) && n < 520) {
            val p = Progreso.periodo(libro, h, ref)!!
            if (p.first < p.second) break
            n++
            ref = if (semanal) ref.minusWeeks(1) else ref.minusMonths(1)
        }
        return n
    }
}

object Estadisticas {
    /** Parte de días cumplidos entre los que tocaban (0..1) en un rango. */
    fun cumplimiento(libro: Libro, h: Habito, desde: LocalDate, hasta: LocalDate): Float {
        var tocaban = 0
        var hechos = 0
        var d = maxOf(desde, h.inicio)
        while (!d.isAfter(hasta)) {
            if (h.toca(d)) {
                tocaban++
                if (h.cumple(libro.valor(h.id, d))) hechos++
            }
            d = d.plusDays(1)
        }
        if (h.frecuencia.flexible) {
            // para flexibles: veces hechas frente a las que pedía el rango
            val dias = ChronoUnit.DAYS.between(maxOf(desde, h.inicio), hasta) + 1
            val meta = when (val f = h.frecuencia) {
                is Frecuencia.VecesSemana -> f.veces * dias / 7.0
                is Frecuencia.VecesMes -> f.veces * dias / 30.0
                else -> 1.0
            }
            return if (meta <= 0) 0f else (hechos / meta).toFloat().coerceIn(0f, 1f)
        }
        return if (tocaban == 0) 0f else hechos.toFloat() / tocaban
    }

    /** Qué días de la semana se te dan mejor (lunes = 0), 0..1. */
    fun porDiaDeLaSemana(libro: Libro, desde: LocalDate, hasta: LocalDate): FloatArray {
        val tocaban = IntArray(7)
        val hechos = IntArray(7)
        var d = desde
        while (!d.isAfter(hasta)) {
            for (h in libro.activos) if (h.toca(d) && !h.frecuencia.flexible) {
                tocaban[d.dayOfWeek.value - 1]++
                if (h.cumple(libro.valor(h.id, d))) hechos[d.dayOfWeek.value - 1]++
            }
            d = d.plusDays(1)
        }
        return FloatArray(7) { if (tocaban[it] == 0) 0f else hechos[it].toFloat() / tocaban[it] }
    }

    /**
     * «Tu año en días»: un cuadro por día, más lleno cuanto más hiciste (0..1, −1 si no tocaba nada o es futuro).
     */
    fun ano(libro: Libro, ano: Int, hoy: LocalDate): Map<LocalDate, Float> {
        val r = LinkedHashMap<LocalDate, Float>()
        var d = LocalDate.of(ano, 1, 1)
        while (d.year == ano) {
            r[d] = if (d.isAfter(hoy)) -1f else {
                val dia = Progreso.dia(libro, d)
                if (dia.total == 0) -1f else dia.anillo
            }
            d = d.plusDays(1)
        }
        return r
    }

    /** Totales de un hábito de cantidad/tiempo (vasos, minutos…) en un rango. */
    fun total(libro: Libro, h: Habito, desde: LocalDate, hasta: LocalDate): Int =
        libro.registros.filter { it.habito == h.id && !it.fecha.isBefore(desde) && !it.fecha.isAfter(hasta) }.sumOf { it.valor }
}

object Recordatorios {
    /** El próximo aviso a partir de [ahora]: (momento, hábito). Se salta los ya hechos hoy. Mira 8 días adelante. */
    fun siguiente(libro: Libro, ahora: LocalDateTime): Pair<LocalDateTime, Habito>? {
        var mejor: Pair<LocalDateTime, Habito>? = null
        for (dias in 0..7) {
            val fecha = ahora.toLocalDate().plusDays(dias.toLong())
            for (h in libro.activos) {
                if (h.recordatorios.isEmpty() || !h.toca(fecha)) continue
                if (h.cumple(libro.valor(h.id, fecha)) && h.tipo != Habito.Tipo.DEJAR) continue
                if (h.frecuencia.flexible) {
                    val p = Progreso.periodo(libro, h, fecha)!!
                    if (p.first >= p.second) continue
                }
                for (hora in h.recordatorios) {
                    val m = fecha.atTime(hora)
                    if (!m.isAfter(ahora)) continue
                    if (mejor == null || m.isBefore(mejor.first)) mejor = m to h
                }
            }
            if (mejor != null) return mejor
        }
        return null
    }

    /** Los hábitos que hay que avisar justo a ese minuto (los que tocan, tienen aviso a esa hora y siguen sin hacer). */
    fun pendientesA(libro: Libro, cuando: LocalDateTime): List<Habito> {
        val fecha = cuando.toLocalDate()
        return libro.activos.filter { h ->
            h.toca(fecha) && h.recordatorios.any { it.hour == cuando.hour && it.minute == cuando.minute } &&
                (h.tipo == Habito.Tipo.DEJAR || !h.cumple(libro.valor(h.id, fecha))) &&
                (!h.frecuencia.flexible || Progreso.periodo(libro, h, fecha)!!.let { it.first < it.second })
        }
    }

    /** Texto del aviso: corto y concreto (nada de «tienes que…»). */
    fun texto(h: Habito, libro: Libro, fecha: LocalDate): String {
        val v = libro.valor(h.id, fecha)
        return when (h.tipo) {
            Habito.Tipo.CANTIDAD -> "${h.nombre}: llevas $v de ${h.meta} ${h.unidad}".trim()
            Habito.Tipo.TIEMPO -> "${h.nombre}: llevas $v de ${h.meta} min"
            Habito.Tipo.DEJAR -> "${h.nombre}: ${Rachas.actual(libro, h, fecha)} días. Sigue así."
            Habito.Tipo.SI_NO -> if (h.motivo.isNotBlank()) "${h.nombre} · ${h.motivo}" else h.nombre
        }
    }

    /** Hora por defecto de cada momento del día (si no has puesto una). */
    fun horaDe(m: Habito.Momento): LocalTime = when (m) {
        Habito.Momento.MANANA -> LocalTime.of(8, 30)
        Habito.Momento.TARDE -> LocalTime.of(17, 0)
        Habito.Momento.NOCHE -> LocalTime.of(21, 30)
        Habito.Momento.CUALQUIERA -> LocalTime.of(19, 0)
    }
}
