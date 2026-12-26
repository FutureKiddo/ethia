package com.nocheconfy.kosmia.ui

import com.nocheconfy.kosmia.logica.Frecuencia
import com.nocheconfy.kosmia.logica.Habito
import com.nocheconfy.kosmia.logica.Libro
import com.nocheconfy.kosmia.logica.Registro
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Random

/**
 * Datos INVENTADOS para pruebas y capturas (nada del usuario). El día de la demo es el miércoles
 * 23 de diciembre de 2026 a las 16:40, como en los diseños.
 */
object Demo {
    val DIA: LocalDate = LocalDate.of(2026, 12, 23)
    val HORA: LocalTime = LocalTime.of(16, 40)

    private fun ms(d: LocalDate, t: LocalTime) = d.atTime(t).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private val LXV = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)

    /** Los 8 hábitos de los diseños, con medio año de historia. 5 de 8 hechos hoy. */
    fun tipico(hoy: LocalDate = DIA): Libro {
        val inicio = hoy.minusDays(200)
        val hs = listOf(
            Habito("agua", "Beber agua", "agua", tipo = Habito.Tipo.CANTIDAD, meta = 8, unidad = "vasos", inicio = inicio, orden = 0),
            Habito("vitamina", "Vitamina D", "medicina", momento = Habito.Momento.MANANA, recordatorios = listOf(LocalTime.of(7, 30)), inicio = inicio, orden = 1),
            Habito("ingles", "Inglés", "idiomas", tipo = Habito.Tipo.TIEMPO, meta = 15, unidad = "min", momento = Habito.Momento.MANANA, inicio = inicio, orden = 2),
            Habito("gym", "Gimnasio", "gimnasio", frecuencia = Frecuencia.VecesSemana(5), motivo = "Core + estabilidad · 60 min", comodines = 0, inicio = inicio, orden = 3),
            Habito("estirar", "Estirar 10 min", "deporte", frecuencia = Frecuencia.Dias(LXV), momento = Habito.Momento.TARDE, recordatorios = listOf(LocalTime.of(16, 0)), motivo = "Después del entreno", comodines = 0, inicio = inicio, orden = 4),
            Habito("estudiar", "Estudiar", "estudiar", tipo = Habito.Tipo.TIEMPO, meta = 60, unidad = "min", momento = Habito.Momento.TARDE, recordatorios = listOf(LocalTime.of(18, 0)), motivo = "Glaux suma tus sesiones.", inicio = inicio, orden = 5),
            Habito("leer", "Leer 20 minutos", "leer", momento = Habito.Momento.NOCHE, recordatorios = listOf(LocalTime.of(22, 0)), motivo = "Porque quiero dormirme sin pantalla.", inicio = inicio, orden = 6),
            Habito("movil", "Sin móvil en la cama", "desconectar", tipo = Habito.Tipo.DEJAR, momento = Habito.Momento.NOCHE, recordatorios = listOf(LocalTime.of(22, 30)), inicio = inicio, orden = 7),
        )
        val rs = ArrayList<Registro>()
        val r = Random(23)
        var d = inicio
        while (d.isBefore(hoy)) {
            val atras = java.time.temporal.ChronoUnit.DAYS.between(d, hoy).toInt()
            for (h in hs) {
                if (!h.toca(d)) continue
                // cada uno con su constancia; los últimos días, mejor (se nota la racha)
                val base = when (h.id) { "vitamina" -> 0.93; "agua" -> 0.7; "ingles" -> 0.75; "gym" -> 0.72; "estirar" -> 0.8; "estudiar" -> 0.65; "leer" -> 0.78; else -> 0.0 }
                val racha = when (h.id) { "vitamina" -> atras <= 31; "leer" -> atras <= 12; else -> false }
                val corte = (h.id == "vitamina" && atras in 32..33) || (h.id == "leer" && atras in 13..14)
                when (h.tipo) {
                    Habito.Tipo.DEJAR -> if (atras == 10 || atras == 25 || atras == 41 || atras == 60 || atras == 77 || r.nextDouble() < 0.05 && atras > 30) rs += Registro(h.id, d, 1, actualizado = ms(d, LocalTime.of(23, 50)))
                    else -> {
                        val hecho = !corte && (racha || r.nextDouble() < base)
                        val v = when {
                            h.tipo == Habito.Tipo.SI_NO -> if (hecho) 1 else 0
                            hecho -> h.meta
                            else -> (h.meta * r.nextDouble() * 0.8).toInt()
                        }
                        if (v > 0) rs += Registro(h.id, d, v, actualizado = ms(d, LocalTime.of(19, 0)))
                    }
                }
            }
            d = d.plusDays(1)
        }
        // hoy: Vitamina D (07:42), Inglés, Gimnasio, Estirar (16:20); Agua 6/8 y Estudiar 35/60 a medias; Leer sin hacer.
        rs += Registro("vitamina", hoy, 1, actualizado = ms(hoy, LocalTime.of(7, 42)))
        rs += Registro("ingles", hoy, 15, actualizado = ms(hoy, LocalTime.of(8, 5)))
        rs += Registro("gym", hoy, 1, actualizado = ms(hoy, LocalTime.of(15, 10)))
        rs += Registro("estirar", hoy, 1, actualizado = ms(hoy, LocalTime.of(16, 20)))
        rs += Registro("agua", hoy, 6, actualizado = ms(hoy, LocalTime.of(16, 30)))
        rs += Registro("estudiar", hoy, 35, actualizado = ms(hoy, LocalTime.of(16, 35)))
        // el gimnasio: lunes y martes hechos (3 de 5 con hoy)
        val lunes = Calculos.lunes(hoy)
        rs.removeAll { it.habito == "gym" && !it.fecha.isBefore(lunes) && it.fecha.isBefore(hoy) }
        if (lunes.isBefore(hoy)) rs += Registro("gym", lunes, 1, actualizado = 1)
        if (lunes.plusDays(1).isBefore(hoy)) rs += Registro("gym", lunes.plusDays(1), 1, actualizado = 1)
        return Libro(hs, rs)
    }

    /** Todo hecho hoy (el aro se convierte en sello). */
    fun todoHecho(hoy: LocalDate = DIA): Libro {
        val l = tipico(hoy)
        val hoyR = l.habitos.filter { it.toca(hoy) && it.tipo != Habito.Tipo.DEJAR }.map {
            Registro(it.id, hoy, if (it.tipo == Habito.Tipo.SI_NO) 1 else it.meta, actualizado = ms(hoy, LocalTime.of(16, 0)))
        }
        return Libro(l.habitos, l.registros.filterNot { it.fecha == hoy } + hoyR)
    }

    /** Sin nada: la primera vez que abres la app. */
    fun vacio() = Libro(emptyList(), emptyList())

    /** Un solo hábito, recién creado. */
    fun uno(hoy: LocalDate = DIA) = Libro(listOf(Habito("uno", "Meditar 10 minutos", "meditar", tipo = Habito.Tipo.TIEMPO, meta = 10, unidad = "min", momento = Habito.Momento.MANANA, inicio = hoy)), emptyList())

    /** Muchos hábitos con nombres largos (para ver que nada se rompe). */
    fun lleno(hoy: LocalDate = DIA): Libro {
        val base = tipico(hoy)
        val extra = listOf(
            "Escribir tres cosas por las que estoy agradecido antes de dormir" to "diario",
            "Pasear al perro por el parque grande" to "pasear",
            "Practicar guitarra: escalas y la canción nueva" to "musica",
            "Ordenar la habitación" to "ordenar",
            "Fruta en el recreo" to "fruta",
            "Meditar" to "meditar",
            "Dormir 8 horas" to "dormir",
            "Desayunar sin prisas" to "comer",
        ).mapIndexed { i, (n, ic) ->
            Habito("x$i", n, ic, momento = Habito.Momento.entries[i % 4], inicio = hoy.minusDays(40), orden = 10 + i,
                tipo = if (i == 6) Habito.Tipo.CANTIDAD else Habito.Tipo.SI_NO, meta = if (i == 6) 8 else 1, unidad = if (i == 6) "horas" else "")
        }
        val r = Random(7)
        val rs = extra.flatMap { h -> (1..40).mapNotNull { a -> if (r.nextDouble() < 0.7) Registro(h.id, hoy.minusDays(a.toLong()), h.meta, actualizado = 1) else null } }
        return Libro(base.habitos + extra, base.registros + rs)
    }
}
