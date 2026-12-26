// Kosmia en el ecosistema (la base de datos común, en Supabase).
// Formato y funciones: app_estudios/supabase/ECOSISTEMA.md (sección Kosmia).
//
// - Entra de forma anónima y se une a tu "casa" con el código de Glaux.
// - Lee los eventos para "kosmia" (hábito hecho desde Nemeus, Elysium, el launcher...) y los cierra.
// - Publica "kosmia.habitos" (lo de hoy y los últimos 60 días) para Elysium y los demás,
//   y "kosmia.libro.<aparato>" para que tus otras Kosmia (la tablet) se junten con esta.
// - Si no hay internet, lo que manda se guarda en una cola y sale luego.
// Sin nada de Android: lo usan el móvil (EcoAndroid.kt, con sus SharedPreferences) y Kosmia para el PC (pc/).
package com.nocheconfy.kosmia.eco

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Algo ha ido mal, con un motivo que se puede enseñar tal cual. */
class ErrorEco(motivo: String) : Exception(motivo)

class Eco(private val p: Libreta, private val nombrePorDefecto: String = "Kosmia (móvil)") {
    private val cerrojo = Mutex()

    val conectado: Boolean get() = p.getBoolean("conectado", false)
    val nombre: String get() = p.getString("nombre", null) ?: nombrePorDefecto

    /** La última vez que se habló bien con la nube (ms), o 0. */
    val ultimaVez: Long get() = p.getLong("ultimaVez", 0)

    /** Cuántos eventos esperan a que haya internet. */
    val enCola: Int get() = cola().length()

    // ------------------------------------------------------------ HTTP

    private data class Respuesta(val codigo: Int, val cuerpo: String)

    private fun pedir(metodo: String, ruta: String, cuerpo: Any? = null, sesion: String? = null, extra: Map<String, String> = emptyMap()): Respuesta {
        val c = URL(URL_BASE + ruta).openConnection() as HttpURLConnection
        try {
            c.requestMethod = metodo
            c.connectTimeout = 15_000
            c.readTimeout = 20_000
            c.setRequestProperty("apikey", CLAVE)
            c.setRequestProperty("Content-Type", "application/json")
            if (sesion != null) c.setRequestProperty("Authorization", "Bearer $sesion")
            for ((k, v) in extra) c.setRequestProperty(k, v)
            if (cuerpo != null) {
                c.doOutput = true
                c.outputStream.use { it.write(cuerpo.toString().toByteArray()) }
            }
            val codigo = c.responseCode
            val texto = (if (codigo in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            return Respuesta(codigo, texto)
        } finally {
            c.disconnect()
        }
    }

    /** Una sesión válida (la crea o la renueva si hace falta). */
    private fun sesion(): String {
        val token = p.getString("access", null)
        val caduca = p.getLong("caduca", 0)
        if (token != null && System.currentTimeMillis() < caduca - 60_000) return token
        val refresco = p.getString("refresh", null)
        val r = if (refresco != null) {
            pedir("POST", "/auth/v1/token?grant_type=refresh_token", JSONObject().put("refresh_token", refresco))
        } else {
            pedir("POST", "/auth/v1/signup", JSONObject())
        }
        if (r.codigo !in 200..299) {
            // Si el refresco ya no vale, este aparato tendría que unirse otra vez.
            if (refresco != null && r.codigo in 400..499) p.edit().remove("refresh").remove("access").apply()
            throw ErrorEco("No se ha podido entrar (${r.codigo}).")
        }
        val j = JSONObject(r.cuerpo)
        val nuevo = j.getString("access_token")
        p.edit()
            .putString("access", nuevo)
            .putString("refresh", j.getString("refresh_token"))
            .putLong("caduca", System.currentTimeMillis() + j.optLong("expires_in", 3600) * 1000)
            .apply()
        return nuevo
    }

    private fun rpc(nombre: String, params: JSONObject = JSONObject()): String {
        val r = pedir("POST", "/rest/v1/rpc/$nombre", params, sesion())
        if (r.codigo !in 200..299) throw ErrorEco(mensaje(r))
        return r.cuerpo
    }

    private fun mensaje(r: Respuesta): String = try {
        JSONObject(r.cuerpo).optString("message").ifBlank { "El servidor ha dicho que no (${r.codigo})." }
    } catch (_: Exception) {
        "El servidor ha dicho que no (${r.codigo})."
    }

    private suspend fun <T> enRed(bloque: () -> T): T = withContext(Dispatchers.IO) {
        cerrojo.withLock {
            try {
                bloque()
            } catch (e: IOException) {
                throw ErrorEco("Sin conexión a internet.")
            }
        }
    }

    // ------------------------------------------------------------ conectar

    /** Une Kosmia a tu casa con el código que da Glaux (Ajustes › Tus apps conectadas). */
    suspend fun unirse(codigo: String, nombre: String) = enRed {
        val r = JSONObject(rpc("eco_unirse", JSONObject().put("codigo", codigo).put("mi_tipo", TIPO).put("mi_nombre", nombre)))
        if (!r.optBoolean("ok")) throw ErrorEco(r.optString("error", "No se ha podido conectar."))
        p.edit().putBoolean("conectado", true).putString("nombre", nombre).putLong("ultimaVez", System.currentTimeMillis()).apply()
    }

    /** Sale de la casa. */
    suspend fun desconectar() {
        try {
            enRed {
                val yo = JSONObject(rpc("eco_hola")).optString("yo", "")
                if (yo.isNotBlank()) pedir("DELETE", "/rest/v1/eco_aparatos?usuario=eq.$yo", sesion = sesion())
            }
        } finally {
            p.edit().clear().apply()
        }
    }

    /** "Aquí sigo". Devuelve false si ya no está en la casa (lo han quitado desde otro aparato). */
    suspend fun hola(): Boolean = enRed {
        val r = JSONObject(rpc("eco_hola", JSONObject().put("mi_nombre", nombre)))
        val sigue = r.optBoolean("conectado")
        if (!sigue) p.edit().putBoolean("conectado", false).apply() else p.edit().putLong("ultimaVez", System.currentTimeMillis()).apply()
        sigue
    }

    // ------------------------------------------------------------ eventos

    private fun cola(): JSONArray = try {
        JSONArray(p.getString("cola", "[]"))
    } catch (_: Exception) {
        JSONArray()
    }

    /** Manda un evento; si no se puede ahora, queda en la cola para luego. */
    suspend fun enviar(para: String, tipo: String, datos: JSONObject) {
        if (!conectado) return
        synchronized(this) {
            val c = cola()
            c.put(JSONObject().put("para", para).put("tipo", tipo).put("datos", datos))
            // Como mucho 50 esperando (si no, algo va mal).
            while (c.length() > 50) c.remove(0)
            p.edit().putString("cola", c.toString()).apply()
        }
        vaciarCola()
    }

    /** Intenta mandar lo que esperaba. */
    suspend fun vaciarCola() {
        if (!conectado || enCola == 0) return
        try {
            enRed {
                while (true) {
                    val c = cola()
                    if (c.length() == 0) break
                    val e = c.getJSONObject(0)
                    rpc("eco_enviar", JSONObject().put("para", e.getString("para")).put("tipo", e.getString("tipo")).put("datos", e.getJSONObject("datos")))
                    synchronized(this) {
                        val ahora = cola()
                        if (ahora.length() > 0) ahora.remove(0)
                        p.edit().putString("cola", ahora.toString()).putLong("ultimaVez", System.currentTimeMillis()).apply()
                    }
                }
            }
        } catch (_: ErrorEco) {
            // Sin internet: se queda en la cola.
        }
    }

    // ------------------------------------------------------------ estado

    /** Lo que hay guardado en la casa con esa clave (null si nada). */
    suspend fun leerEstado(clave: String): JSONObject? = enRed {
        val r = pedir("GET", "/rest/v1/eco_estado?clave=eq.${java.net.URLEncoder.encode(clave, "UTF-8")}&select=datos", sesion = sesion())
        if (r.codigo !in 200..299) throw ErrorEco(mensaje(r))
        val a = JSONArray(r.cuerpo)
        if (a.length() == 0) null else a.getJSONObject(0).optJSONObject("datos")
    }

    suspend fun publicar(clave: String, datos: JSONObject) = enRed {
        rpc("eco_publicar", JSONObject().put("clave", clave).put("datos", datos))
        p.edit().putLong("ultimaVez", System.currentTimeMillis()).apply()
    }

    // ------------------------------------------------------------ lo que llega para Kosmia

    /** Un evento sin aplicar todavía ([hecho]: otro aparato ya lo cerró con eco_hecho). */
    data class Llegado(val id: Long, val tipo: String, val datos: JSONObject, val origen: String, val para: String, val hecho: Boolean = false)

    /** Los eventos para Kosmia más nuevos que [desde] (por id), como mucho 100. */
    suspend fun eventos(desde: Long): List<Llegado> = enRed {
        val r = pedir("GET", "/rest/v1/eco_eventos?para=in.($TIPO,todos)&id=gt.$desde&order=id.asc&limit=100&select=id,tipo,datos,origen,para,hecho_en", sesion = sesion())
        if (r.codigo !in 200..299) throw ErrorEco(mensaje(r))
        val a = JSONArray(r.cuerpo)
        (0 until a.length()).map { a.getJSONObject(it) }
            .map { Llegado(it.getLong("id"), it.optString("tipo"), it.optJSONObject("datos") ?: JSONObject(), it.optString("origen"), it.optString("para"), !it.isNull("hecho_en")) }
    }

    /** El id del último evento para Kosmia (0 si no hay): un aparato nuevo empieza desde ahí, sin repetir lo viejo. */
    suspend fun ultimoEvento(): Long = enRed {
        val r = pedir("GET", "/rest/v1/eco_eventos?para=in.($TIPO,todos)&order=id.desc&limit=1&select=id", sesion = sesion())
        if (r.codigo !in 200..299) throw ErrorEco(mensaje(r))
        val a = JSONArray(r.cuerpo)
        if (a.length() == 0) 0L else a.getJSONObject(0).getLong("id")
    }

    /** Cierra un evento con su resultado (el nombre del hábito o «error: …»). */
    suspend fun hecho(evento: Long, resultado: String) = enRed {
        rpc("eco_hecho", JSONObject().put("evento", evento).put("resultado", resultado.take(200)))
    }

    /** Todos los estados cuya clave empieza por [prefijo] (p. ej. las otras Kosmia): clave → datos. */
    suspend fun estados(prefijo: String): Map<String, JSONObject> = enRed {
        val r = pedir("GET", "/rest/v1/eco_estado?clave=like.${java.net.URLEncoder.encode(prefijo, "UTF-8")}*&select=clave,datos", sesion = sesion())
        if (r.codigo !in 200..299) throw ErrorEco(mensaje(r))
        val a = JSONArray(r.cuerpo)
        (0 until a.length()).map { a.getJSONObject(it) }.associate { it.getString("clave") to (it.optJSONObject("datos") ?: JSONObject()) }
    }

    companion object {
        /** El tipo de aparato en la casa (el servidor tiene que conocerlo: ver supabase/kosmia.sql). */
        const val TIPO = "kosmia"

        // La misma base que Glaux (app_estudios/lib/features/grupos/config.dart). La clave
        // "publicable" está hecha para ir dentro de las apps: lo que cada uno puede ver o
        // cambiar lo deciden las reglas del servidor.
        private const val URL_BASE = "https://qrovmrhjojparnhbgwdd.supabase.co"
        private const val CLAVE = "sb_publishable_XK_8SYiMvRRIospfKUCR-Q_mRwuh4JW"
    }
}
