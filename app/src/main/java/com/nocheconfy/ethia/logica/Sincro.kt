package com.nocheconfy.ethia.logica

import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Juntar los datos de dos aparatos (móvil y tablet) y pasarlos a/desde JSON.
 * Regla: por cada hábito y cada (hábito, día), gana el cambio más nuevo; si empatan, el
 * aparato de nombre mayor (así los dos llegan al mismo resultado). Los borrados viajan
 * como «lápidas» (borrado = true) para que no resuciten.
 */
object Sincro {

    fun fusionar(a: Libro, b: Libro): Libro {
        val habitos = LinkedHashMap<String, Habito>()
        for (h in a.habitos + b.habitos) {
            val ya = habitos[h.id]
            if (ya == null || gana(h.actualizado, h.dispositivo, ya.actualizado, ya.dispositivo)) habitos[h.id] = h
        }
        val registros = LinkedHashMap<Pair<String, LocalDate>, Registro>()
        for (r in a.registros + b.registros) {
            val k = r.habito to r.fecha
            val ya = registros[k]
            if (ya == null || gana(r.actualizado, r.dispositivo, ya.actualizado, ya.dispositivo)) registros[k] = r
        }
        // los registros de hábitos borrados ya no hacen falta
        val vivos = habitos.values.filter { !it.borrado }.map { it.id }.toSet()
        return Libro(habitos.values.toList(), registros.values.filter { it.habito in vivos })
    }

    private fun gana(t1: Long, d1: String, t2: Long, d2: String) = t1 > t2 || (t1 == t2 && d1 > d2)

    // ------------------------------------------------------------ JSON propio

    /**
     * El formato de las copias y de lo que se cuelga en la casa. Sigue siendo «kosmia» (como el tipo eco), para que
     * se entienda con las Kosmia que queden (la tablet, el PC) mientras se pasan a Ethia; se leen los dos.
     */
    const val FORMATO = "kosmia"
    val FORMATOS = setOf(FORMATO, "ethia")

    fun aJson(libro: Libro): JSONObject = JSONObject()
        .put("formato", FORMATO).put("version", 1)
        .put("habitos", JSONArray().apply { libro.habitos.forEach { put(habito(it)) } })
        .put("registros", JSONArray().apply { libro.registros.forEach { put(registro(it)) } })

    /**
     * Cualquier cosa que se puede traer a Ethia: su propio formato (copias y lo de tus otras Ethia),
     * «Llevar a Ethia» de Glaux (glaux.habitos), la lista de hábitos del resumen de Glaux (sin formato)
     * y las copias o archivos de partes de Glaux. Si no es nada de eso, IllegalArgumentException.
     */
    fun deJson(j: JSONObject): Libro {
        if (vieneDeGlaux(j)) {
            return if (esCopiaDeGlaux(j)) deCopiaGlaux(j, LocalDate.now(), "glaux") else deGlaux(j, LocalDate.now(), "glaux")
        }
        require(j.optString("formato") in FORMATOS) { "Este archivo no es de Ethia." }
        val hs = j.optJSONArray("habitos") ?: JSONArray()
        val rs = j.optJSONArray("registros") ?: JSONArray()
        return Libro(
            (0 until hs.length()).mapNotNull { runCatching { habito(hs.getJSONObject(it)) }.getOrNull() },
            (0 until rs.length()).mapNotNull { runCatching { registro(rs.getJSONObject(it)) }.getOrNull() },
        )
    }

    fun habito(h: Habito): JSONObject = JSONObject()
        .put("id", h.id).put("nombre", h.nombre).put("icono", h.icono).put("color", h.color)
        .put("tipo", h.tipo.name).put("meta", h.meta).put("unidad", h.unidad)
        .put("frecuencia", frecuencia(h.frecuencia)).put("momento", h.momento.name)
        .put("recordatorios", JSONArray().apply { h.recordatorios.forEach { put(hhmm(it)) } })
        .put("motivo", h.motivo).put("comodines", h.comodines)
        .put("inicio", h.inicio.toString()).put("fin", h.fin?.toString() ?: JSONObject.NULL)
        .put("archivado", h.archivado).put("borrado", h.borrado).put("orden", h.orden)
        .put("actualizado", h.actualizado).put("dispositivo", h.dispositivo)

    fun habito(j: JSONObject): Habito = Habito(
        id = j.getString("id"),
        nombre = j.optString("nombre", "Hábito"),
        icono = j.optString("icono", "diario"),
        color = j.optInt("color", 0xFFE2E2E7.toInt()),
        tipo = runCatching { Habito.Tipo.valueOf(j.optString("tipo")) }.getOrDefault(Habito.Tipo.SI_NO),
        meta = j.optInt("meta", 1).coerceAtLeast(1),
        unidad = j.optString("unidad", ""),
        frecuencia = j.optJSONObject("frecuencia")?.let { frecuencia(it) } ?: Frecuencia.Diario,
        momento = runCatching { Habito.Momento.valueOf(j.optString("momento")) }.getOrDefault(Habito.Momento.CUALQUIERA),
        recordatorios = j.optJSONArray("recordatorios")?.let { a -> (0 until a.length()).mapNotNull { hora(a.optString(it)) } } ?: emptyList(),
        motivo = j.optString("motivo", ""),
        comodines = j.optInt("comodines", 1),
        inicio = fecha(j.optString("inicio")) ?: LocalDate.now(),
        fin = if (j.isNull("fin")) null else fecha(j.optString("fin")),
        archivado = j.optBoolean("archivado"),
        borrado = j.optBoolean("borrado"),
        orden = j.optInt("orden"),
        actualizado = j.optLong("actualizado", 0),
        dispositivo = j.optString("dispositivo", ""),
    )

    fun registro(r: Registro): JSONObject = JSONObject()
        .put("h", r.habito).put("f", r.fecha.toString()).put("v", r.valor)
        .put("n", r.nota).put("a", r.actualizado).put("d", r.dispositivo)

    fun registro(j: JSONObject) = Registro(
        habito = j.getString("h"), fecha = LocalDate.parse(j.getString("f")), valor = j.optInt("v", 1),
        nota = j.optString("n", ""), actualizado = j.optLong("a", 0), dispositivo = j.optString("d", ""),
    )

    fun frecuencia(f: Frecuencia): JSONObject = when (f) {
        Frecuencia.Diario -> JSONObject().put("tipo", "diario")
        is Frecuencia.Dias -> JSONObject().put("tipo", "dias").put("dias", JSONArray(f.dias.map { it.value }.sorted()))
        is Frecuencia.CadaNDias -> JSONObject().put("tipo", "cada").put("n", f.n)
        is Frecuencia.VecesSemana -> JSONObject().put("tipo", "semana").put("n", f.veces)
        is Frecuencia.VecesMes -> JSONObject().put("tipo", "mes").put("n", f.veces)
    }

    fun frecuencia(j: JSONObject): Frecuencia = when (j.optString("tipo")) {
        "dias" -> dias(j.optJSONArray("dias"))
        "cada" -> Frecuencia.CadaNDias(j.optInt("n", 2).coerceAtLeast(2))
        "semana" -> Frecuencia.VecesSemana(j.optInt("n", 3).coerceIn(1, 7))
        "mes" -> Frecuencia.VecesMes(j.optInt("n", 4).coerceIn(1, 31))
        else -> Frecuencia.Diario
    }

    /** [1,3,5] (1 = lunes) → frecuencia; vacío o los 7 → cada día. */
    fun dias(a: JSONArray?): Frecuencia {
        val d = (0 until (a?.length() ?: 0)).mapNotNull { a!!.optInt(it).takeIf { n -> n in 1..7 }?.let { n -> DayOfWeek.of(n) } }.toSet()
        return if (d.isEmpty() || d.size == 7) Frecuencia.Diario else Frecuencia.Dias(d)
    }

    // ------------------------------------------------------------ Glaux

    const val GLAUX = "glaux.habitos"

    /**
     * Trae los hábitos de Glaux. Acepta su exportación
     * `{"formato":"glaux.habitos","habitos":[{id,nombre,icono,dias:[1,3,5],hora,aviso,orden}],"registros":[{habito,fecha}]}`
     * y también la lista `habitos` del estado `glaux.resumen` (antes `lucero.resumen`) (con `hora: "18:30"` y `hechos: [fechas]`).
     * Conserva los ids, así que traerlo dos veces no duplica nada.
     */
    fun deGlaux(j: JSONObject, hoy: LocalDate, dispositivo: String, ahora: Long = 1L): Libro {
        val hs = j.optJSONArray("habitos") ?: JSONArray()
        val habitos = ArrayList<Habito>()
        val registros = ArrayList<Registro>()
        for (i in 0 until hs.length()) {
            val o = hs.optJSONObject(i) ?: continue
            val id = o.optString("id")
            if (id.isBlank()) continue
            val hora = when (val v = o.opt("hora")) {
                is Number -> v.toInt().takeIf { it in 0 until 24 * 60 }?.let { LocalTime.of(it / 60, it % 60) }
                is String -> hora(v)
                else -> null
            }
            val aviso = if (o.has("aviso")) o.optBoolean("aviso") else hora != null
            val nombre = o.optString("nombre", "Hábito")
            val icono = o.optString("icono").ifBlank { TextoNatural.icono(nombre) }
            habitos += Habito(
                id = id, nombre = nombre, icono = icono,
                frecuencia = dias(o.optJSONArray("dias")),
                recordatorios = if (aviso && hora != null) listOf(hora) else emptyList(),
                momento = hora?.let { if (it.hour < 12) Habito.Momento.MANANA else if (it.hour < 20) Habito.Momento.TARDE else Habito.Momento.NOCHE } ?: Habito.Momento.CUALQUIERA,
                orden = o.optInt("orden", i), inicio = hoy.minusDays(365),
                actualizado = ahora, dispositivo = dispositivo,
            )
            o.optJSONArray("hechos")?.let { a -> for (k in 0 until a.length()) fecha(a.optString(k))?.let { registros += Registro(id, it, 1, "", ahora, dispositivo) } }
        }
        val rs = j.optJSONArray("registros") ?: JSONArray()
        for (i in 0 until rs.length()) {
            val o = rs.optJSONObject(i) ?: continue
            val f = fecha(o.optString("fecha")) ?: continue
            registros += Registro(o.optString("habito"), f, 1, "", ahora, dispositivo)
        }
        // el inicio de cada hábito: su primer registro (o hoy si no tiene)
        val primero = registros.groupBy { it.habito }.mapValues { (_, l) -> l.minOf { it.fecha } }
        return Libro(
            habitos.map { it.copy(inicio = minOf(primero[it.id] ?: hoy, hoy)) },
            registros.filter { r -> habitos.any { it.id == r.habito } }.distinctBy { it.habito to it.fecha },
        )
    }

    /**
     * Cómo firma Glaux sus copias y sus archivos de partes (`"app"`): «Lucero» hasta el cambio de nombre y
     * «Glaux» después. Se leen los dos.
     */
    val APPS_GLAUX = setOf("Glaux", "Lucero")

    fun esCopiaDeGlaux(j: JSONObject) = j.optString("app") in APPS_GLAUX && j.optJSONObject("tablas") != null

    /** Si lo que llega es de Glaux (y no una copia de Ethia): para decir «de Glaux» al traerlo. */
    fun vieneDeGlaux(j: JSONObject) = esCopiaDeGlaux(j) || j.optString("formato") == GLAUX ||
        (!j.has("formato") && j.optJSONArray("habitos") != null)

    /**
     * Los hábitos de una copia entera de Glaux o de su archivo de partes (Ajustes › Exportar e importar):
     * `{"app":"Glaux","formato":1,"tablas":{"habitos":[{id,nombre,icono,dias:"1,3,5",hora,aviso,orden,borrado}],
     * "registros_habito":[{id,habito_id,fecha,borrado}]}}` (las fechas, en segundos desde 1970, a medianoche de allí).
     * Lo borrado no se trae.
     */
    fun deCopiaGlaux(j: JSONObject, hoy: LocalDate, dispositivo: String, zona: ZoneId = ZoneId.systemDefault()): Libro {
        val t = j.optJSONObject("tablas") ?: JSONObject()
        val hs = t.optJSONArray("habitos") ?: JSONArray()
        val habitos = JSONArray()
        for (i in 0 until hs.length()) {
            val o = hs.optJSONObject(i) ?: continue
            if (verdad(o.opt("borrado"))) continue
            val dias = o.optString("dias").split(',').mapNotNull { it.trim().toIntOrNull() }
            habitos.put(
                JSONObject().put("id", o.optString("id")).put("nombre", o.optString("nombre", "Hábito"))
                    .put("icono", o.optString("icono")).put("dias", JSONArray(dias))
                    .put("hora", if (o.isNull("hora")) JSONObject.NULL else o.opt("hora"))
                    .put("aviso", verdad(o.opt("aviso"))).put("orden", o.optInt("orden", i))
            )
        }
        val rs = t.optJSONArray("registros_habito") ?: JSONArray()
        val registros = JSONArray()
        for (i in 0 until rs.length()) {
            val o = rs.optJSONObject(i) ?: continue
            if (verdad(o.opt("borrado"))) continue
            val f = fechaGlaux(o.opt("fecha"), zona) ?: continue
            registros.put(JSONObject().put("habito", o.optString("habito_id")).put("fecha", f.toString()))
        }
        return deGlaux(JSONObject().put("habitos", habitos).put("registros", registros), hoy, dispositivo)
    }

    /** Los «sí» de SQLite: 1, true o "1". */
    private fun verdad(v: Any?) = when (v) {
        is Boolean -> v
        is Number -> v.toInt() != 0
        is String -> v == "1" || v.equals("true", ignoreCase = true)
        else -> false
    }

    /** Una fecha de Glaux: segundos desde 1970 (o milisegundos, por si acaso) o un texto «2026-12-24…». */
    private fun fechaGlaux(v: Any?, zona: ZoneId): LocalDate? = when (v) {
        is Number -> v.toLong().let { n -> if (n > 100_000_000_000L) Instant.ofEpochMilli(n) else Instant.ofEpochSecond(n) }.atZone(zona).toLocalDate()
        is String -> v.toLongOrNull()?.let { fechaGlaux(it, zona) } ?: fecha(v)
        else -> null
    }

    /** Al revés: lo que Glaux entiende (los flexibles salen como «cada día»). */
    fun aGlaux(libro: Libro): JSONObject {
        val hs = JSONArray()
        for (h in libro.activos) {
            val dias = (h.frecuencia as? Frecuencia.Dias)?.dias?.map { it.value }?.sorted() ?: (1..7).toList()
            val hora = h.recordatorios.firstOrNull()
            hs.put(
                JSONObject().put("id", h.id).put("nombre", h.nombre).put("icono", h.icono)
                    .put("dias", JSONArray(dias)).put("hora", hora?.let { it.hour * 60 + it.minute } ?: JSONObject.NULL)
                    .put("aviso", hora != null).put("orden", h.orden)
            )
        }
        val rs = JSONArray()
        for (r in libro.registros) {
            val h = libro.habito(r.habito) ?: continue
            if (h.archivado || !h.cumple(r.valor) || (h.tipo == Habito.Tipo.DEJAR)) continue
            rs.put(JSONObject().put("habito", r.habito).put("fecha", r.fecha.toString()))
        }
        return JSONObject().put("formato", GLAUX).put("version", 1).put("habitos", hs).put("registros", rs)
    }

    /** El estado de cada Ethia en la casa: «kosmia.libro.<aparato>» (las demás Ethia lo juntan con lo suyo). */
    const val CLAVE_LIBRO = "kosmia.libro."

    fun claveLibro(dispositivo: String) = CLAVE_LIBRO + dispositivo.lowercase().replace(Regex("[^a-z0-9]"), "").take(40).ifEmpty { "kosmia" }

    /** Lo que se comparte con tus otras Ethia: todos los hábitos y los registros de los últimos 120 días (cabe en 128 KB). */
    fun recortado(libro: Libro, hoy: LocalDate): JSONObject {
        val desde = hoy.minusDays(120)
        var j = aJson(libro.copy(registros = libro.registros.filter { !it.fecha.isBefore(desde) }))
        // por si acaso: si se pasa de tamaño, menos días
        var dias = 120L
        while (j.toString().length > 120_000 && dias > 14) {
            dias /= 2
            val d = hoy.minusDays(dias)
            j = aJson(libro.copy(registros = libro.registros.filter { !it.fecha.isBefore(d) }))
        }
        return j
    }

    fun hhmm(t: LocalTime) = "%02d:%02d".format(t.hour, t.minute)
    fun hora(s: String?): LocalTime? = s?.let { Regex("^(\\d{1,2}):(\\d{2})").find(it.trim()) }?.let {
        val h = it.groupValues[1].toInt(); val m = it.groupValues[2].toInt()
        if (h in 0..23 && m in 0..59) LocalTime.of(h, m) else null
    }
    fun fecha(s: String?): LocalDate? = s?.takeIf { it.length >= 10 }?.let { runCatching { LocalDate.parse(it.substring(0, 10)) }.getOrNull() }
}
