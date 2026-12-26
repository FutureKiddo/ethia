package com.nocheconfy.kosmia.logica

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Lo de Kosmia para los widgets «Hábitos» y «Un hábito», que dibuja Elysium Móvil
 * (contrato v1: elysium-movil/docs/widgets-contrato.md). Sin Android, para poder probarlo.
 */
object ParaElysium {
    const val HECHO = "habito_hecho"
    const val DESHACER = "habito_deshacer"

    /**
     * `{"fecha":"2026-12-26","habitos":[{id,nombre,icono,tocaHoy,hecho,racha,progreso,objetivo,tipo,unidad}]}`
     * con todos los hábitos activos, en el orden de Hoy. `icono` es la clave de Kosmia (la misma que Glaux).
     * `progreso`/`objetivo`: vasos o minutos de hoy y la meta; en sí/no y en «dejar de», 0 o 1 de 1.
     * `tipo` (si_no, cantidad, tiempo, dejar) y `unidad` van de más, por si Elysium los quiere.
     */
    fun datos(libro: Libro, hoy: LocalDate): JSONObject {
        val tocan = Progreso.dia(libro, hoy).habitos.map { it.habito.id }.toSet()
        val hs = JSONArray()
        // en el orden de Hoy: mañana, tarde, noche y cuando quieras, y dentro de cada uno el tuyo
        for (h in libro.activos) {
            val v = libro.valor(h.id, hoy)
            val hecho = h.cumple(v)
            val (progreso, objetivo) = when (h.tipo) {
                Habito.Tipo.CANTIDAD, Habito.Tipo.TIEMPO -> v to h.meta
                else -> (if (hecho) 1 else 0) to 1
            }
            hs.put(
                JSONObject()
                    .put("id", h.id).put("nombre", h.nombre).put("icono", h.icono)
                    .put("tocaHoy", h.id in tocan).put("hecho", hecho)
                    .put("racha", Rachas.actual(libro, h, hoy))
                    .put("progreso", progreso).put("objetivo", objetivo)
                    .put("tipo", h.tipo.name.lowercase()).put("unidad", h.unidad)
            )
        }
        return JSONObject().put("fecha", hoy.toString()).put("habitos", hs)
    }

    /**
     * Una orden de un widget de Elysium → el registro que hay que guardar, o null si no hay nada que hacer
     * (orden desconocida, hábito que no existe o ya estaba así). Nunca borra un hábito:
     * - sí/no: hecho = 1, deshacer = 0;
     * - cantidad (vasos…): hecho = uno más, deshacer = uno menos;
     * - tiempo: hecho = llegar a la meta, deshacer = 0 (solo si estaba hecho);
     * - «dejar de»: hecho = hoy sin recaer (0); deshacer no hace nada (una recaída se apunta en Kosmia, no con un toque sin querer).
     */
    fun orden(libro: Libro, orden: String?, id: String?, hoy: LocalDate, dispositivo: String, ahora: Long = System.currentTimeMillis()): Registro? {
        val h = id?.let { libro.habito(it) }?.takeIf { !it.archivado && !it.borrado } ?: return null
        val antes = libro.valor(h.id, hoy)
        val nuevo = when (orden) {
            HECHO -> when (h.tipo) {
                Habito.Tipo.SI_NO -> 1
                Habito.Tipo.DEJAR -> 0
                Habito.Tipo.CANTIDAD -> antes + 1
                Habito.Tipo.TIEMPO -> maxOf(antes, h.meta)
            }
            DESHACER -> when (h.tipo) {
                Habito.Tipo.SI_NO -> 0
                Habito.Tipo.DEJAR -> return null
                Habito.Tipo.CANTIDAD -> (antes - 1).coerceAtLeast(0)
                Habito.Tipo.TIEMPO -> if (h.cumple(antes)) 0 else return null
            }
            else -> return null
        }
        if (nuevo == antes && libro.registro(h.id, hoy) != null) return null
        return Progreso.poner(libro, h, hoy, nuevo, dispositivo, ahora)
    }
}
