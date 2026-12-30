package com.nocheconfy.ethia.pc

import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant

/**
 * Kosmia para Windows ahora es Ethia: la primera vez, Ethia COPIA la carpeta de datos de Kosmia
 * (%APPDATA%\Noche Confy\Kosmia) a la suya (%APPDATA%\Noche Confy\Ethia), sin mover ni borrar nada; lo comprueba
 * archivo a archivo (tamaño y bytes) y deja la marca [MARCA]. Ágora espera esa marca con "ok": true para quitar
 * Kosmia (su desinstalador deja la carpeta de datos, así que no se pierde nada aunque algo falle).
 *
 * Se hace en la pasada sin ventana del instalador (--arranque=on|off) y, si entonces no salió, en el siguiente
 * arranque normal. Si Ethia ya tiene datos suyos (libro.json), no se pisan.
 */
object MudanzaPc {
    const val MARCA = "mudanza-kosmia.json"

    /** Lo que Kosmia tiene en su carpeta y no es un dato: su cerrojo, su señal de «abrir» y los .tmp a medias. */
    private val FUERA = setOf("kosmia.lock", "abrir")

    fun carpetaKosmia(): File = System.getProperty("ethia.kosmia")?.let { File(it) }
        ?: File(System.getenv("APPDATA") ?: (System.getProperty("user.home") + "/AppData/Roaming"), "Noche Confy/Kosmia")

    data class Hecho(
        val ok: Boolean,
        val copiados: Int = 0,
        /** Había datos de Kosmia que traer. */
        val habia: Boolean = false,
        /** Ethia ya tenía datos suyos: no se ha copiado nada encima. */
        val yaTenia: Boolean = false,
        val motivo: String? = null,
    )

    /** ¿Hay que hacerla? Sí si no está la marca o si la última vez salió mal. */
    fun pendiente(ethia: File): Boolean = leerMarca(ethia)?.optBoolean("ok") != true

    fun leerMarca(ethia: File): JSONObject? = runCatching { JSONObject(File(ethia, MARCA).readText()) }.getOrNull()

    /**
     * La mudanza, si toca (null si ya estaba hecha). Siempre deja la marca: con "ok": true también si no había
     * nada que traer ("habia": false) o si Ethia ya tenía lo suyo ("yaTenia": true).
     */
    fun hacer(ethia: File, kosmia: File = carpetaKosmia()): Hecho? {
        if (!pendiente(ethia)) return null
        ethia.mkdirs()
        val r = try {
            copiar(kosmia, ethia)
        } catch (e: Exception) {
            Hecho(false, habia = true, motivo = e.message ?: e.javaClass.simpleName)
        }
        val marca = JSONObject()
            .put("ok", r.ok).put("copiados", r.copiados).put("habia", r.habia).put("yaTenia", r.yaTenia)
            .put("de", kosmia.name).put("cuando", Instant.now().toString())
            // la ventana dice «ya están aquí tus hábitos de Kosmia» la primera vez que se abre
            .put("visto", !(r.ok && r.copiados > 0))
        if (r.motivo != null) marca.put("motivo", r.motivo)
        Almacen.escribir(File(ethia, MARCA), marca.toString(2))
        return r
    }

    /** Copia lo de [kosmia] a [ethia] y lo comprueba. Si algo no cuadra, quita lo copiado y lanza el error. */
    fun copiar(kosmia: File, ethia: File): Hecho {
        val archivos = if (kosmia.isDirectory) {
            kosmia.walkTopDown().filter { it.isFile && seLleva(it.relativeTo(kosmia).invariantSeparatorsPath) }.toList()
        } else emptyList()
        if (archivos.isEmpty()) return Hecho(true, habia = false)
        if (File(ethia, "libro.json").exists()) return Hecho(true, habia = true, yaTenia = true)

        val copiados = ArrayList<File>()
        try {
            for (f in archivos) {
                val destino = File(ethia, f.relativeTo(kosmia).path)
                destino.parentFile?.mkdirs()
                Files.copy(f.toPath(), destino.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES)
                copiados += destino
                // comprobado: el mismo tamaño y los mismos bytes
                if (Files.mismatch(f.toPath(), destino.toPath()) != -1L) throw IllegalStateException("${f.name} no se copió bien")
            }
            renombrarEnLaCasa(File(ethia, "casa.json"))
        } catch (e: Exception) {
            copiados.forEach { it.delete() }
            throw e
        }
        return Hecho(true, copiados.size, habia = true)
    }

    private fun seLleva(ruta: String): Boolean = ruta !in FUERA && !ruta.endsWith(".tmp")

    /** El nombre de este PC en la casa: «Kosmia (PC)» → «Ethia (PC)» (lo manda el próximo «aquí sigo»). */
    private fun renombrarEnLaCasa(casa: File) {
        if (!casa.exists()) return
        val j = JSONObject(casa.readText())
        val nombre = j.optString("nombre", "")
        if (nombre.startsWith("Kosmia")) {
            j.put("nombre", "Ethia" + nombre.removePrefix("Kosmia"))
            Almacen.escribir(casa, j.toString(2))
        }
    }

    /** ¿Kosmia sigue abierta (en la bandeja)? Tiene su cerrojo cogido. */
    fun kosmiaAbierta(kosmia: File = carpetaKosmia()): Boolean {
        val f = File(kosmia, "kosmia.lock")
        if (!f.exists()) return false
        return runCatching {
            RandomAccessFile(f, "rw").use { raf ->
                val cerrojo = raf.channel.tryLock()
                if (cerrojo == null) true else { cerrojo.release(); false }
            }
        }.getOrDefault(true)
    }

    /** La primera vez que se abre la ventana tras traer lo de Kosmia: el aviso (y no vuelve a salir). */
    fun avisoPendiente(ethia: File): Boolean {
        val m = leerMarca(ethia) ?: return false
        if (m.optBoolean("visto", true)) return false
        Almacen.escribir(File(ethia, MARCA), m.put("visto", true).toString(2))
        return true
    }

    /**
     * «Abrir con Windows» pasa a Ethia: si Kosmia arrancaba con Windows, ahora arranca Ethia (y Kosmia ya no, para
     * que no salgan dos iconos en la bandeja). Solo con Ethia instalada y la mudanza bien hecha.
     */
    fun heredarArranque(hecho: Hecho?): Boolean {
        if (hecho?.ok != true || ConWindows.exe == null || !ConWindows.kosmiaArranca()) return false
        if (!ConWindows.poner(true)) return false
        ConWindows.quitarElDeKosmia()
        return true
    }
}
