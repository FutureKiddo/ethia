package com.nocheconfy.kosmia.logica

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

/**
 * Crear un hábito escribiendo como hablas:
 * «Leer 20 min L X V», «Gym 4 veces por semana», «Beber 8 vasos de agua»,
 * «Meditar 10 min por la mañana a las 7:30», «Dejar de fumar», «Correr cada 2 días»,
 * «Inglés entre semana a las 18:00», «Sin azúcar durante 30 días».
 */
object TextoNatural {

    /** Lo que se ha entendido (para enseñarlo debajo mientras escribes). */
    data class Lectura(val habito: Habito, val piezas: List<String>)

    fun leer(texto: String, hoy: LocalDate, id: String = UUID.randomUUID().toString(), dispositivo: String = ""): Lectura {
        val original = texto.trim().replace(Regex("\\s+"), " ")
        val t = sinTildes(original.lowercase())
        val quitar = ArrayList<IntRange>()
        val piezas = ArrayList<String>()
        fun quita(m: MatchResult) { quitar += m.range }
        fun libre(m: MatchResult) = quitar.none { it.first <= m.range.last && m.range.first <= it.last }

        // ---- dejar de
        var tipo = Habito.Tipo.SI_NO
        Regex("^(dejar de|no |sin |nada de |cero )").find(t)?.let { tipo = Habito.Tipo.DEJAR; piezas += "Dejar de" }

        // ---- hora del aviso
        val recordatorios = ArrayList<LocalTime>()
        Regex("\\b(?:a las|a la|sobre las|aviso a las)\\s+(\\d{1,2})(?:[:h.](\\d{2}))?\\s*(?:h\\b)?").findAll(t).forEach { m ->
            hora(m.groupValues[1], m.groupValues[2])?.let { recordatorios += it; quita(m) }
        }
        if (recordatorios.isEmpty()) Regex("\\b(\\d{1,2})[:.](\\d{2})\\b").findAll(t).forEach { m ->
            hora(m.groupValues[1], m.groupValues[2])?.let { recordatorios += it; quita(m) }
        }

        // ---- momento del día
        var momento: Habito.Momento? = null
        for ((r, mo) in listOf(
            "(?:por la|cada|de|todas las|por las) manana(?:s)?|al despertar(?:me)?|al levantarme|en ayunas" to Habito.Momento.MANANA,
            "(?:por la|cada|de|todas las|por las) tarde(?:s)?|despues de clase|al salir de clase" to Habito.Momento.TARDE,
            "(?:por la|cada|de|todas las|por las) noche(?:s)?|antes de dormir|antes de acostarme|al acostarme" to Habito.Momento.NOCHE,
        )) Regex("\\b(?:$r)\\b").find(t)?.let { momento = mo; quita(it) }
        if (momento == null && recordatorios.isNotEmpty()) momento = when (recordatorios[0].hour) {
            in 4..11 -> Habito.Momento.MANANA
            in 12..19 -> Habito.Momento.TARDE
            else -> Habito.Momento.NOCHE
        }

        // ---- reto con fin
        var fin: LocalDate? = null
        Regex("\\b(?:durante|reto de|por|en)\\s+(\\d{1,3}|$NUMEROS)\\s+dias(?:\\s+seguidos)?\\b").find(t)?.let { m ->
            numero(m.groupValues[1])?.let { n -> fin = hoy.plusDays(n.toLong() - 1); quita(m); piezas += "Reto de $n días" }
        }

        // ---- frecuencia
        var frecuencia: Frecuencia = Frecuencia.Diario
        val veces = "(\\d{1,2}|una|$NUMEROS)\\s+(?:veces|vez)"
        Regex("\\b$veces\\s+(?:por|a la|cada|/|en la|la)\\s*semana\\b|\\b$veces\\s+semanales?\\b").find(t)?.let { m ->
            numero(m.groupValues[1].ifEmpty { m.groupValues[2] })?.let { frecuencia = Frecuencia.VecesSemana(it.coerceIn(1, 7)); quita(m) }
        }
        if (frecuencia == Frecuencia.Diario) Regex("\\b$veces\\s+(?:al|por|cada|/|en el)\\s*mes\\b").find(t)?.let { m ->
            numero(m.groupValues[1])?.let { frecuencia = Frecuencia.VecesMes(it.coerceIn(1, 31)); quita(m) }
        }
        if (frecuencia == Frecuencia.Diario) Regex("\\bcada\\s+(\\d{1,2}|$NUMEROS)\\s+dias\\b").findAll(t).firstOrNull { libre(it) }?.let { m ->
            numero(m.groupValues[1])?.let { frecuencia = if (it <= 1) Frecuencia.Diario else Frecuencia.CadaNDias(it); quita(m) }
        }
        if (frecuencia == Frecuencia.Diario) Regex("\\bun dia si y (?:otro|un dia) no\\b|\\bdias alternos\\b").find(t)?.let { frecuencia = Frecuencia.CadaNDias(2); quita(it) }
        if (frecuencia == Frecuencia.Diario) Regex("\\b(?:una vez )?(?:a la|por|cada) semana\\b|\\bsemanal(?:mente)?\\b").find(t)?.let { frecuencia = Frecuencia.VecesSemana(1); quita(it) }
        if (frecuencia == Frecuencia.Diario) {
            Regex("\\b(?:entre semana|de lunes a viernes|dias laborables|laborables)\\b").find(t)?.let {
                frecuencia = Frecuencia.Dias(DayOfWeek.entries.take(5).toSet()); quita(it)
            } ?: Regex("\\b(?:los )?(?:fines de semana|fin de semana|findes?)\\b").find(t)?.let {
                frecuencia = Frecuencia.Dias(setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)); quita(it)
            }
        }
        if (frecuencia == Frecuencia.Diario) {
            val dias = LinkedHashSet<DayOfWeek>()
            // nombres de día («lunes y miércoles», «los martes»)
            Regex("\\b(?:(?:los|el|y|,)\\s+)?(lunes|martes|miercoles|jueves|viernes|sabados?|domingos?)\\b").findAll(t).filter { libre(it) }.forEach { m ->
                dias += DIA_POR_NOMBRE.getValue(m.groupValues[1].take(3))
                quita(m)
            }
            // iniciales en mayúscula del original: «L X V» (al menos dos, para no tomar «vitamina D» por domingo)
            val iniciales = Regex("(?<![\\p{L}])([LMXJVSD])(?![\\p{L}])").findAll(original).filter { libre(it) }.toList()
            if (iniciales.size >= 2 || (iniciales.isNotEmpty() && dias.isNotEmpty())) iniciales.forEach { m ->
                dias += DayOfWeek.of("LMXJVSD".indexOf(m.groupValues[1]) + 1); quita(m)
            }
            if (dias.isNotEmpty()) frecuencia = if (dias.size == 7) Frecuencia.Diario else Frecuencia.Dias(dias)
        }
        Regex("\\b(?:todos los dias|a diario|cada dia|diariamente|siempre)\\b").find(t)?.let { quita(it) }

        // ---- cantidad o tiempo
        var meta = 1
        var unidad = ""
        val tiempo = Regex("\\b(\\d{1,3}|$NUMEROS|media|una|un cuarto de)\\s*(minutos?|mins?|horas?|h\\b|hora)\\b")
        tiempo.findAll(t).firstOrNull { libre(it) }?.takeIf { tipo != Habito.Tipo.DEJAR }?.let { m ->
            val n = when (m.groupValues[1]) { "media" -> 30; "un cuarto de" -> 15; else -> numero(m.groupValues[1]) ?: 0 }
            val enHoras = m.groupValues[2].startsWith("h") && m.groupValues[1] != "media" && m.groupValues[1] != "un cuarto de"
            val minutos = if (enHoras) n * 60 else n
            if (minutos > 0) { tipo = Habito.Tipo.TIEMPO; meta = minutos; unidad = "min"; quita(m) }
        }
        if (tipo == Habito.Tipo.SI_NO) {
            Regex("\\b(\\d{1,5}|$NUMEROS)\\s+([a-z]{2,})(\\s+de\\b)?").findAll(t).firstOrNull { m ->
                val u = m.groupValues[2]
                if (!libre(m)) return@firstOrNull false
                u !in NO_SON_UNIDADES && !u.startsWith("vez") && !u.startsWith("vece")
            }?.let { m ->
                numero(m.groupValues[1])?.takeIf { it >= 2 }?.let { n ->
                    tipo = Habito.Tipo.CANTIDAD
                    meta = n
                    unidad = original.substring(m.groups[2]!!.range).lowercase()
                    quita(m)
                }
            }
        }

        // ---- el nombre: lo que queda
        val marca = BooleanArray(original.length)
        for (r in quitar) for (i in r) if (i in marca.indices) marca[i] = true
        var nombre = buildString { for (i in original.indices) append(if (marca[i]) ' ' else original[i]) }
            .replace(Regex("\\s+"), " ")
            .replace(Regex("\\s+([,.;:])"), "$1")
            .trim()
        // restos sueltos al final («Leer y», «Gym los», «Correr,»)
        repeat(3) {
            nombre = nombre.replace(Regex("(?i)[\\s,.;:-]+(y|e|o|los|las|el|la|de|a|al|en|por|cada|todos|todas)$"), "").trim(' ', ',', '.', ';', ':', '-')
        }
        if (nombre.isEmpty()) nombre = original.ifEmpty { "Hábito" }
        nombre = nombre.replaceFirstChar { it.uppercase() }
        val icono = icono(sinTildes(nombre.lowercase()) + " " + unidad)

        if (tipo == Habito.Tipo.TIEMPO) piezas += "$meta min"
        if (tipo == Habito.Tipo.CANTIDAD) piezas += "$meta $unidad"
        piezas += frecuencia.texto
        momento?.let { if (it != Habito.Momento.CUALQUIERA) piezas += it.nombre }
        recordatorios.forEach { piezas += "Aviso ${"%02d:%02d".format(it.hour, it.minute)}" }

        val h = Habito(
            id = id, nombre = nombre, icono = icono, tipo = tipo, meta = meta, unidad = unidad,
            frecuencia = frecuencia, momento = momento ?: Habito.Momento.CUALQUIERA,
            recordatorios = recordatorios.distinct().sorted(), inicio = hoy, fin = fin,
            comodines = if (frecuencia is Frecuencia.Diario) 1 else 0, dispositivo = dispositivo,
        )
        return Lectura(h, piezas)
    }

    /** Resumen corto de un hábito: «20 min · L X V · 19:00». */
    fun describir(h: Habito): String = buildList {
        when (h.tipo) {
            Habito.Tipo.TIEMPO -> add("${h.meta} min")
            Habito.Tipo.CANTIDAD -> add("${h.meta} ${h.unidad}".trim())
            Habito.Tipo.DEJAR -> add("Dejar de")
            Habito.Tipo.SI_NO -> {}
        }
        add(h.frecuencia.texto)
        h.recordatorios.forEach { add("%02d:%02d".format(it.hour, it.minute)) }
    }.joinToString(" · ")

    /** La clave de icono que mejor encaja (las mismas que Glaux). */
    fun icono(t: String): String {
        val s = sinTildes(t.lowercase())
        for ((clave, palabras) in ICONOS) if (palabras.any { Regex("\\b$it").containsMatchIn(s) }) return clave
        return "diario"
    }

    fun sinTildes(s: String): String = buildString(s.length) {
        for (c in s) append(
            when (c) {
                'á', 'à', 'ä', 'â' -> 'a'; 'é', 'è', 'ë', 'ê' -> 'e'; 'í', 'ì', 'ï', 'î' -> 'i'
                'ó', 'ò', 'ö', 'ô' -> 'o'; 'ú', 'ù', 'ü', 'û' -> 'u'; 'ñ' -> 'n'
                'Á', 'À', 'Ä', 'Â' -> 'A'; 'É', 'È', 'Ë', 'Ê' -> 'E'; 'Í', 'Ì', 'Ï', 'Î' -> 'I'
                'Ó', 'Ò', 'Ö', 'Ô' -> 'O'; 'Ú', 'Ù', 'Ü', 'Û' -> 'U'; 'Ñ' -> 'N'
                else -> c
            }
        )
    }

    private fun hora(h: String, m: String): LocalTime? {
        val hh = h.toIntOrNull() ?: return null
        val mm = m.toIntOrNull() ?: 0
        return if (hh in 0..23 && mm in 0..59) LocalTime.of(hh, mm) else null
    }

    private fun numero(s: String): Int? = s.trim().toIntOrNull() ?: PALABRAS[s.trim()]

    private val PALABRAS = mapOf(
        "un" to 1, "una" to 1, "uno" to 1, "dos" to 2, "tres" to 3, "cuatro" to 4, "cinco" to 5, "seis" to 6,
        "siete" to 7, "ocho" to 8, "nueve" to 9, "diez" to 10, "once" to 11, "doce" to 12, "quince" to 15,
        "veinte" to 20, "treinta" to 30, "cuarenta" to 40, "sesenta" to 60, "cien" to 100,
    )
    private val NUMEROS = PALABRAS.keys.sortedByDescending { it.length }.joinToString("|")

    private val NO_SON_UNIDADES = setOf("dias", "dia", "semanas", "semana", "meses", "mes", "anos", "ano", "de", "los", "las", "por", "minutos", "horas")

    private val DIA_POR_NOMBRE = mapOf(
        "lun" to DayOfWeek.MONDAY, "mar" to DayOfWeek.TUESDAY, "mie" to DayOfWeek.WEDNESDAY,
        "jue" to DayOfWeek.THURSDAY, "vie" to DayOfWeek.FRIDAY, "sab" to DayOfWeek.SATURDAY, "dom" to DayOfWeek.SUNDAY,
    )

    /** Claves de icono (las de Glaux) y palabras que las delatan. El orden importa: lo más concreto antes. */
    val ICONOS: List<Pair<String, List<String>>> = listOf(
        "gimnasio" to listOf("gym", "gimnasio", "pesas", "entren", "musculac", "nemeus"),
        "agua" to listOf("agua", "beber", "vaso", "hidrat"),
        "medicina" to listOf("pastilla", "medicin", "vitamina", "medicament", "creatina", "suplement"),
        "fruta" to listOf("fruta", "verdura", "ensalada", "manzana"),
        "comer" to listOf("comer", "desayun", "cena", "comida", "almuerz", "azucar", "dulce", "comida basura"),
        "idiomas" to listOf("ingles", "frances", "aleman", "italiano", "idioma", "duolingo", "japones", "chino"),
        "estudiar" to listOf("estudi", "deberes", "repasar", "repaso", "tarea", "apuntes", "examen", "glaux"),
        "leer" to listOf("leer", "lectura", "libro", "pagina", "capitulo"),
        "meditar" to listOf("meditar", "meditac", "respirar", "respirac", "mindful", "yoga"),
        "dormir" to listOf("dormir", "acostar", "suen", "siesta", "madrugar"),
        "desconectar" to listOf("movil", "pantalla", "redes", "instagram", "tiktok", "desconect", "reels", "scroll", "videojuego", "jugar"),
        "musica" to listOf("guitarra", "piano", "musica", "cantar", "bateria", "tocar", "violin"),
        "ordenar" to listOf("ordenar", "limpiar", "cama", "habitacion", "colada", "platos", "recoger"),
        "pasear" to listOf("pasear", "caminar", "andar", "pasos", "paseo", "perro"),
        "deporte" to listOf("correr", "deporte", "bici", "nadar", "futbol", "voley", "voleibol", "baloncesto", "estirar", "flexiones", "abdominales", "running", "km"),
        "diario" to listOf("diario", "escribir", "journal", "gratitud", "agradec"),
    )
}
