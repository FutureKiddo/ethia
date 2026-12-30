package com.nocheconfy.ethia.mudanza

import com.nocheconfy.ethia.logica.Libro
import com.nocheconfy.ethia.logica.Sincro
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/** Un archivo de preferencias: String, Int, Long, Float, Boolean o Set<String> (lo que guarda SharedPreferences). */
typealias Prefs = Map<String, Any>

/**
 * El paquete de la mudanza de Kosmia (com.nocheconfy.kosmia, su versión puente) a Ethia (com.nocheconfy.ethia):
 * un JSON con TODO lo de la app. Sin nada de Android, para poder probarlo en el ordenador (MudanzaTest).
 *
 * - libro: los hábitos (también los archivados y los borrados) y todos los registros, en el formato de Sincro,
 *   que ya lo guarda todo (notas, quién y cuándo cambió cada cosa).
 * - prefs: las preferencias, cada una con su tipo, por lo que son y no por su archivo: «app» (este aparato, el
 *   último evento de la casa), «eco» (la casa: su sesión y su nombre) y «sentidos» (sonidos y vibraciones).
 * - resumen: cuántos hábitos, registros y preferencias van. La nueva lo comprueba al leerlo: si no cuadra (llegó
 *   cortado, algo no se entendió), no se usa nada.
 *
 * La vieja lo escribe desde su ContentProvider (PuenteMudanza.kt); la nueva lo lee y lo coloca (Mudanza.kt).
 */
object PaqueteMudanza {
    const val FORMATO = "ethia.mudanza"
    const val VERSION = 1

    /** Los archivos de preferencias, por lo que son (en cada versión se llaman como diga datos/Almacenes.kt). */
    const val APP = "app"
    const val ECO = "eco"
    const val SENTIDOS = "sentidos"
    val PAPELES = listOf(APP, ECO, SENTIDOS)

    data class Paquete(val libro: Libro, val prefs: Map<String, Prefs>)

    class PaqueteRoto(motivo: String) : IOException(motivo)

    // ------------------------------------------------------------ escribir y leer

    fun aTexto(p: Paquete): String {
        val prefs = JSONObject()
        var n = 0
        for ((papel, mapa) in p.prefs) {
            val j = JSONObject()
            for ((clave, v) in mapa) { j.put(clave, valor(v)); n++ }
            prefs.put(papel, j)
        }
        return JSONObject()
            .put("formato", FORMATO).put("version", VERSION)
            .put("libro", Sincro.aJson(p.libro))
            .put("prefs", prefs)
            .put("resumen", JSONObject().put("habitos", p.libro.habitos.size).put("registros", p.libro.registros.size).put("prefs", n))
            .toString()
    }

    /** Lee un paquete y comprueba que está entero. Si no, [PaqueteRoto] (y no se usa nada). */
    fun deTexto(texto: String): Paquete {
        val j = try {
            JSONObject(texto)
        } catch (e: Exception) {
            throw PaqueteRoto("el paquete llegó cortado")
        }
        if (j.optString("formato") != FORMATO) throw PaqueteRoto("esto no es un paquete de mudanza")
        if (j.optInt("version", 0) > VERSION) throw PaqueteRoto("el paquete es de una versión más nueva")
        val resumen = j.optJSONObject("resumen") ?: throw PaqueteRoto("el paquete llegó cortado (no está el resumen)")
        val libroJ = j.optJSONObject("libro") ?: throw PaqueteRoto("no vienen los hábitos")
        val libro = try {
            Sincro.deJson(libroJ)
        } catch (e: Exception) {
            throw PaqueteRoto("los hábitos no se entienden")
        }
        // Sincro.deJson se salta lo que no entiende: aquí tiene que llegar todo
        if (libro.habitos.size != resumen.optInt("habitos", -1)) throw PaqueteRoto("faltan hábitos (${libro.habitos.size} de ${resumen.optInt("habitos")})")
        if (libro.registros.size != resumen.optInt("registros", -1)) throw PaqueteRoto("faltan días del historial (${libro.registros.size} de ${resumen.optInt("registros")})")
        val prefsJ = j.optJSONObject("prefs") ?: JSONObject()
        val prefs = LinkedHashMap<String, Prefs>()
        var n = 0
        for (papel in prefsJ.keys()) {
            val pj = prefsJ.getJSONObject(papel)
            val mapa = LinkedHashMap<String, Any>()
            for (clave in pj.keys()) { mapa[clave] = deValor(pj.getJSONObject(clave)); n++ }
            prefs[papel] = mapa
        }
        if (n != resumen.optInt("prefs", -1)) throw PaqueteRoto("faltan ajustes")
        return Paquete(libro, prefs)
    }

    private fun valor(v: Any): JSONObject = when (v) {
        is Boolean -> JSONObject().put("t", "b").put("v", v)
        is Int -> JSONObject().put("t", "i").put("v", v)
        is Long -> JSONObject().put("t", "l").put("v", v)
        // como texto: así vuelve el mismo Float, sin pasar por Double
        is Float -> JSONObject().put("t", "f").put("v", v.toString())
        is String -> JSONObject().put("t", "s").put("v", v)
        is Set<*> -> JSONObject().put("t", "ss").put("v", JSONArray(v.map { it.toString() }.sorted()))
        else -> throw IllegalArgumentException("una preferencia de un tipo que no conozco: ${v.javaClass.simpleName}")
    }

    private fun deValor(j: JSONObject): Any = when (j.optString("t")) {
        "b" -> j.getBoolean("v")
        "i" -> j.getInt("v")
        "l" -> j.getLong("v")
        "f" -> j.getString("v").toFloat()
        "s" -> j.getString("v")
        "ss" -> j.getJSONArray("v").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
        else -> throw PaqueteRoto("un ajuste de un tipo que no conozco")
    }

    // ------------------------------------------------------------ qué se queda en Ethia

    /**
     * Lo que Ethia tiene que quedarse, con lo que ya tenía ([local], [localPrefs]) y lo que llega de Kosmia.
     *
     * - Ethia sin estrenar (sin hábitos y sin casa, lo normal: se instala y se abre): se queda con todo lo de
     *   Kosmia tal cual, también el aparato y la sesión de la casa (así sigue siendo el mismo en tu casa).
     * - Ethia ya usada (la abriste antes y creaste algo): los hábitos se juntan como con tus otros aparatos
     *   (gana lo último que cambiaste) y de los ajustes solo se añade lo que Ethia no tenga. La casa: si Ethia
     *   no estaba en ninguna, se trae la de Kosmia, con su aparato; si ya estaba, se queda la suya.
     * - El nombre del aparato en la casa pasa de «Kosmia (…)» a «Ethia (…)» (lo manda el próximo «aquí sigo»).
     */
    fun planear(local: Libro, localPrefs: Map<String, Prefs>, llega: Paquete): Paquete {
        val estaEnCasa = localPrefs[ECO]?.get("conectado") == true
        val sinEstrenar = local.habitos.isEmpty() && !estaEnCasa
        val llegaPrefs = PAPELES.associateWith { llega.prefs[it].orEmpty() }
        val prefs = if (sinEstrenar) llegaPrefs.toMutableMap() else {
            val m = LinkedHashMap<String, Prefs>()
            for (papel in PAPELES) m[papel] = llegaPrefs.getValue(papel) + localPrefs[papel].orEmpty() // lo de Ethia gana
            if (!estaEnCasa && llegaPrefs.getValue(ECO)["conectado"] == true) {
                // la casa de Kosmia, entera, con su aparato y su último evento (van juntos)
                m[ECO] = llegaPrefs.getValue(ECO)
                m[APP] = m.getValue(APP) + llegaPrefs.getValue(APP).filterKeys { it == "dispositivo" || it == "ultimoEvento" }
            }
            m
        }
        prefs[ECO] = prefs[ECO].orEmpty().let { eco ->
            val nombre = eco["nombre"] as? String
            if (nombre != null && nombre.startsWith("Kosmia")) eco + ("nombre" to "Ethia" + nombre.removePrefix("Kosmia")) else eco
        }
        val libro = if (sinEstrenar) llega.libro else Sincro.fusionar(local, llega.libro)
        return Paquete(libro, prefs)
    }

    /** ¿Quedó escrito lo que tocaba? Lo que falte o sobre, dicho para la pantalla; null si todo cuadra. */
    fun comparar(esperado: Paquete, leido: Paquete): String? {
        if (esperado.libro.habitos.toSet() != leido.libro.habitos.toSet()) return "los hábitos no quedaron bien guardados"
        if (esperado.libro.registros.toSet() != leido.libro.registros.toSet()) return "el historial no quedó bien guardado"
        for (papel in PAPELES) {
            if (esperado.prefs[papel].orEmpty() != leido.prefs[papel].orEmpty()) return "los ajustes no quedaron bien guardados"
        }
        return null
    }
}
