package com.nocheconfy.kosmia.pc

import com.nocheconfy.kosmia.eco.Libreta
import com.nocheconfy.kosmia.logica.Libro
import com.nocheconfy.kosmia.logica.Sincro
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDate
import java.util.UUID

/**
 * Lo que Kosmia guarda en el PC, en %APPDATA%\Noche Confy\Kosmia (o en -Dkosmia.datos=<carpeta>, para probar):
 * - libro.json: tus hábitos y registros (el mismo formato que las copias del móvil, Sincro.aJson);
 * - libro-ayer.json: la copia del día anterior (por si algo sale mal);
 * - ajustes.json: lo del PC (este aparato, avisos, bandeja…);
 * - casa.json: la sesión con la casa (Eco).
 * Todo se escribe primero en un .tmp y luego se cambia de nombre: así nunca queda un archivo a medias.
 */
class Almacen(val carpeta: File = carpetaPorDefecto()) {
    init { carpeta.mkdirs() }

    private val archivoLibro = File(carpeta, "libro.json")
    private val archivoAyer = File(carpeta, "libro-ayer.json")
    val ajustes = Ajustes(File(carpeta, "ajustes.json"))
    val casa: Libreta = LibretaArchivo(File(carpeta, "casa.json"))

    /** Tus hábitos (vacío la primera vez; si libro.json está roto, la copia de ayer). */
    fun leer(): Libro {
        for (f in listOf(archivoLibro, archivoAyer)) {
            if (!f.exists()) continue
            runCatching { return Sincro.deJson(JSONObject(f.readText())) }
        }
        return Libro(emptyList(), emptyList())
    }

    fun guardar(libro: Libro) {
        synchronized(this) {
            // la copia de ayer: la primera vez que se guarda cada día, lo de antes pasa a ser «ayer»
            val hoy = LocalDate.now().toString()
            if (archivoLibro.exists() && ajustes.texto("copiaDel") != hoy) {
                runCatching { Files.copy(archivoLibro.toPath(), archivoAyer.toPath(), StandardCopyOption.REPLACE_EXISTING) }
                ajustes.poner("copiaDel", hoy)
            }
            escribir(archivoLibro, Sincro.aJson(libro).toString())
        }
    }

    companion object {
        fun carpetaPorDefecto(): File = System.getProperty("kosmia.datos")?.let { File(it) }
            ?: File(System.getenv("APPDATA") ?: (System.getProperty("user.home") + "/AppData/Roaming"), "Noche Confy/Kosmia")

        /** Escribe sin dejarlo nunca a medias: primero a un .tmp, luego se cambia de nombre. */
        fun escribir(f: File, texto: String) {
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(texto, Charsets.UTF_8)
            runCatching { Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE) }
                .onFailure { Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING) }
        }
    }
}

/** Un JSON de claves y valores en un archivo (para los ajustes y para la casa). */
open class ArchivoClaves(private val f: File) {
    protected val datos: JSONObject = runCatching { JSONObject(f.readText()) }.getOrElse { JSONObject() }

    @Synchronized fun guardar() = Almacen.escribir(f, datos.toString(2))
    @Synchronized fun texto(clave: String): String? = if (datos.has(clave) && !datos.isNull(clave)) datos.optString(clave) else null
    @Synchronized fun numero(clave: String, porDefecto: Long = 0): Long = datos.optLong(clave, porDefecto)
    @Synchronized fun si(clave: String, porDefecto: Boolean): Boolean = datos.optBoolean(clave, porDefecto)
    @Synchronized fun poner(clave: String, v: Any?) { if (v == null) datos.remove(clave) else datos.put(clave, v); guardar() }
    @Synchronized fun quitarTodo() { datos.keySet().toList().forEach { datos.remove(it) }; guardar() }
}

/** Lo del PC: este aparato y las opciones de Ajustes › En Windows. */
class Ajustes(f: File) : ArchivoClaves(f) {
    /** Este aparato en la casa («PC-xxxxxx»: sin el nombre del ordenador, que puede llevar tu nombre). */
    val dispositivo: String = texto("dispositivo") ?: ("PC-" + UUID.randomUUID().toString().take(6)).also { poner("dispositivo", it) }

    var avisos: Boolean
        get() = si("avisos", true)
        set(v) = poner("avisos", v)
    var bandeja: Boolean
        get() = si("bandeja", true)
        set(v) = poner("bandeja", v)
    var sonidos: Boolean
        get() = si("sonidos", true)
        set(v) = poner("sonidos", v)
    var ultimoEvento: Long
        get() = numero("ultimoEvento", -1)
        set(v) = poner("ultimoEvento", v)
}

/** La libreta de la casa (Eco.kt) en un archivo: lo mismo que las SharedPreferences del móvil. */
class LibretaArchivo(f: File) : ArchivoClaves(f), Libreta {
    override fun getString(clave: String, porDefecto: String?) = texto(clave) ?: porDefecto
    override fun getLong(clave: String, porDefecto: Long) = numero(clave, porDefecto)
    override fun getBoolean(clave: String, porDefecto: Boolean) = si(clave, porDefecto)

    override fun edit(): Libreta.Edicion = object : Libreta.Edicion {
        private val cambios = ArrayList<() -> Unit>()
        override fun putString(clave: String, valor: String?): Libreta.Edicion { cambios += { if (valor == null) datos.remove(clave) else datos.put(clave, valor) }; return this }
        override fun putLong(clave: String, valor: Long): Libreta.Edicion { cambios += { datos.put(clave, valor) }; return this }
        override fun putBoolean(clave: String, valor: Boolean): Libreta.Edicion { cambios += { datos.put(clave, valor) }; return this }
        override fun remove(clave: String): Libreta.Edicion { cambios += { datos.remove(clave) }; return this }
        override fun clear(): Libreta.Edicion { cambios += { datos.keySet().toList().forEach { datos.remove(it) } }; return this }
        override fun apply() {
            synchronized(this@LibretaArchivo) { cambios.forEach { it() }; guardar() }
        }
    }
}
