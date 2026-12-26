package com.nocheconfy.kosmia.logica

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Un evento que llega por la casa común (eco_eventos). */
data class EventoEco(val id: Long, val tipo: String, val datos: JSONObject, val para: String = "kosmia")

/** Lo que hay que hacer con un evento, sin tocar la base (así se puede probar). */
sealed class Efecto {
    data class Registrar(val registro: Registro, val habito: Habito) : Efecto()
    data class Crear(val habito: Habito) : Efecto()
    /** Ya estaba (aplicado dos veces): no se hace nada pero cuenta como bien. */
    data class Igual(val nombre: String) : Efecto()
    data class Error(val motivo: String) : Efecto()
    /** No es para Kosmia (se ignora sin cerrarlo). */
    object Ajeno : Efecto()

    /** Lo que se escribe en eco_hecho(evento, resultado). */
    val resultado: String
        get() = when (this) {
            is Registrar -> habito.nombre
            is Crear -> habito.nombre
            is Igual -> nombre
            is Error -> "error: $motivo"
            Ajeno -> ""
        }
}

/**
 * Eventos de Kosmia (para: "kosmia"):
 *
 * `habito.hecho` — `{"id"?, "icono"?, "buscar"?, "fecha"?, "hecho"?, "valor"?, "modo"?}`
 * - igual que en Glaux: por id; si no, por icono y luego por un trozo del nombre (sin tildes), el
 *   que toque ese día primero;
 * - `valor` (opcional): unidades o minutos; se SUMAN a lo de ese día (`"modo":"poner"` para fijarlo).
 *   Sin valor, `hecho:true` llega a la meta y `hecho:false` lo deja a 0;
 * - en un hábito de «dejar de», `hecho:false` es una recaída.
 *
 * `habito.nuevo` — `{"texto": "Leer 20 min L X V"}` o `{"nombre", "icono"?, "dias"?, "hora"?}`.
 * El id sale del evento (eco-<id>), así que aplicarlo dos veces no duplica nada.
 */
object EventosEco {

    fun aplicar(libro: Libro, e: EventoEco, hoy: LocalDate, dispositivo: String, ahora: Long = System.currentTimeMillis()): Efecto = when (e.tipo) {
        "habito.hecho" -> hecho(libro, e.datos, hoy, dispositivo, ahora)
        "habito.nuevo" -> nuevo(libro, e, hoy, dispositivo, ahora)
        else -> Efecto.Ajeno
    }

    private fun hecho(libro: Libro, d: JSONObject, hoy: LocalDate, dispositivo: String, ahora: Long): Efecto {
        val dia = Sincro.fecha(d.optString("fecha")) ?: hoy
        val h = libro.habito(d.optString("id"))?.takeIf { !it.archivado }
            ?: buscar(libro.activos, d.optString("icono"), d.optString("buscar"), dia)
            ?: return Efecto.Error("no hay ningún hábito que se llame así")
        val marcado = d.optBoolean("hecho", true)
        val antes = libro.valor(h.id, dia)
        val nuevo = when {
            d.has("valor") && h.tipo in listOf(Habito.Tipo.CANTIDAD, Habito.Tipo.TIEMPO) -> {
                val v = d.optInt("valor", 0)
                if (d.optString("modo") == "poner") v else antes + v
            }
            h.tipo == Habito.Tipo.DEJAR -> if (marcado) 0 else maxOf(1, antes + 1)
            h.tipo == Habito.Tipo.SI_NO -> if (marcado) 1 else 0
            else -> if (marcado) maxOf(antes, h.meta) else 0
        }.coerceAtLeast(0)
        if (nuevo == antes && libro.registro(h.id, dia) != null) return Efecto.Igual(h.nombre)
        return Efecto.Registrar(Registro(h.id, dia, nuevo, libro.registro(h.id, dia)?.nota ?: "", ahora, dispositivo), h)
    }

    private fun nuevo(libro: Libro, e: EventoEco, hoy: LocalDate, dispositivo: String, ahora: Long): Efecto {
        val id = "eco-${e.id}"
        libro.habitos.firstOrNull { it.id == id }?.let { return Efecto.Igual(it.nombre) }
        val d = e.datos
        val texto = d.optString("texto").trim()
        val h = if (texto.isNotEmpty()) {
            TextoNatural.leer(texto.take(120), hoy, id, dispositivo).habito
        } else {
            val nombre = d.optString("nombre").trim().take(60)
            if (nombre.isEmpty()) return Efecto.Error("el hábito necesita un nombre")
            Habito(
                id = id, nombre = nombre,
                icono = d.optString("icono").ifBlank { TextoNatural.icono(nombre) },
                frecuencia = Sincro.dias(d.optJSONArray("dias")),
                recordatorios = listOfNotNull(Sincro.hora(d.optString("hora"))),
                inicio = hoy, dispositivo = dispositivo,
            )
        }
        val orden = (libro.habitos.maxOfOrNull { it.orden } ?: -1) + 1
        return Efecto.Crear(h.copy(orden = orden, actualizado = ahora))
    }

    /** Como `buscarHabito` de Glaux: primero por icono, luego por un trozo del nombre; mejor el que toca ese día. */
    fun buscar(habitos: List<Habito>, icono: String?, buscar: String?, dia: LocalDate?): Habito? {
        val i = icono?.trim().orEmpty()
        val b = limpio(buscar.orEmpty())
        fun elegir(l: List<Habito>) = (if (dia == null) null else l.firstOrNull { it.toca(dia) }) ?: l.firstOrNull()
        return elegir(habitos.filter { i.isNotEmpty() && it.icono == i })
            ?: elegir(habitos.filter { b.isNotEmpty() && limpio(it.nombre).contains(b) })
    }

    private fun limpio(s: String) = TextoNatural.sinTildes(s.lowercase()).replace(Regex("\\s+"), " ").trim()

    // ------------------------------------------------------------ lo que publica Kosmia

    /**
     * El estado `kosmia.habitos`: lo que Elysium, el launcher y Glaux necesitan para enseñar y
     * marcar tus hábitos. Trae los últimos [dias] días (por defecto 60) para que cada uno calcule
     * rachas y el anillo sin preguntar. Cabe de sobra en los 128 KB de un estado.
     */
    fun estado(libro: Libro, hoy: LocalDate, aparato: String, generado: String, dias: Int = 60): JSONObject {
        val dia = Progreso.dia(libro, hoy)
        val desde = hoy.minusDays(dias.toLong() - 1)
        val hs = JSONArray()
        for (h in libro.activos) {
            val hoyH = dia.habitos.firstOrNull { it.habito.id == h.id }
            val regs = libro.registros.filter { it.habito == h.id && !it.fecha.isBefore(desde) && !it.fecha.isAfter(hoy) }.sortedBy { it.fecha }
            hs.put(
                JSONObject()
                    .put("id", h.id).put("nombre", h.nombre).put("icono", h.icono)
                    .put("color", "#%06x".format(h.color and 0xFFFFFF))
                    .put("tipo", h.tipo.name.lowercase()).put("meta", h.meta).put("unidad", h.unidad)
                    .put("frecuencia", h.frecuencia.texto)
                    // como en glaux.resumen (antes lucero.resumen): los días que toca (1 = lunes) y la primera hora
                    .put("dias", JSONArray((h.frecuencia as? Frecuencia.Dias)?.dias?.map { it.value }?.sorted() ?: (1..7).toList()))
                    .put("hora", h.recordatorios.firstOrNull()?.let { Sincro.hhmm(it) } ?: JSONObject.NULL)
                    .put("momento", h.momento.name.lowercase())
                    .put("racha", Rachas.actual(libro, h, hoy))
                    .put("tocaHoy", hoyH != null)
                    .put("hoy", JSONObject().put("valor", libro.valor(h.id, hoy)).put("hecho", h.cumple(libro.valor(h.id, hoy))))
                    .put("hechos", JSONArray(regs.filter { h.cumple(it.valor) && h.tipo != Habito.Tipo.DEJAR }.map { it.fecha.toString() }))
                    .put("valores", JSONObject().apply { if (h.tipo == Habito.Tipo.CANTIDAD || h.tipo == Habito.Tipo.TIEMPO || h.tipo == Habito.Tipo.DEJAR) regs.forEach { put(it.fecha.toString(), it.valor) } })
            )
        }
        return JSONObject()
            .put("v", 1).put("generado", generado).put("aparato", aparato).put("hoy", hoy.toString())
            .put("anillo", Math.round(dia.anillo * 100) / 100.0).put("hechos", dia.hechos).put("total", dia.total)
            .put("habitos", hs)
    }
}
