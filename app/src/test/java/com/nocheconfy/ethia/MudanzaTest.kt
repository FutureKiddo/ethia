package com.nocheconfy.ethia

import com.nocheconfy.ethia.logica.Habito
import com.nocheconfy.ethia.logica.Libro
import com.nocheconfy.ethia.logica.Registro
import com.nocheconfy.ethia.logica.Sincro
import com.nocheconfy.ethia.mudanza.PaqueteMudanza
import com.nocheconfy.ethia.mudanza.PaqueteMudanza.APP
import com.nocheconfy.ethia.mudanza.PaqueteMudanza.ECO
import com.nocheconfy.ethia.mudanza.PaqueteMudanza.SENTIDOS
import com.nocheconfy.ethia.mudanza.PaqueteMudanza.Paquete
import com.nocheconfy.ethia.mudanza.PaqueteMudanza.PaqueteRoto
import com.nocheconfy.ethia.ui.Demo
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.LocalDate

/**
 * La mudanza de Kosmia a Ethia, sin Android: el paquete va y vuelve igual, lo que llega cortado no se usa,
 * y lo que se queda Ethia en cada caso (sin estrenar, ya usada, con casa).
 */
class MudanzaTest {

    /** Lo de una Kosmia de verdad: hábitos activos, uno archivado, uno borrado (lápida), notas y prefs de todo tipo. */
    private fun kosmia(): Paquete {
        val demo = Demo.tipico()
        val archivado = demo.habitos[0].copy(id = "viejo", nombre = "Hábito archivado", archivado = true, actualizado = 1_700_000_000_000)
        val borrado = demo.habitos[1].copy(id = "borrado", nombre = "Hábito borrado", borrado = true, actualizado = 1_700_000_000_500)
        val nota = Registro(demo.habitos[0].id, LocalDate.of(2026, 12, 1), 1, "Con nota «y comillas» \"dobles\"\ny salto", 1_766_000_000_000, "SM-A576B-1a2b3c")
        val libro = Libro(demo.habitos + archivado + borrado, demo.registros.filterNot { it.habito == nota.habito && it.fecha == nota.fecha } + nota)
        val prefs = mapOf(
            APP to mapOf<String, Any>("dispositivo" to "SM-A576B-1a2b3c", "ultimoEvento" to 4242L),
            ECO to mapOf<String, Any>(
                "conectado" to true, "nombre" to "Kosmia (SM-A576B)", "access" to "token-a", "refresh" to "token-r",
                "ultimaVez" to 1_766_000_000_000L, "cola" to """[{"para":"elysium","tipo":"x","datos":{}}]""",
            ),
            SENTIDOS to mapOf<String, Any>("sonido" to false, "vibracion" to true, "volumen" to 0.35f, "veces" to 7, "vistos" to setOf("b", "a")),
        )
        return Paquete(libro, prefs)
    }

    @Test fun elPaqueteVaYVuelveIgual() {
        val p = kosmia()
        val vuelta = PaqueteMudanza.deTexto(PaqueteMudanza.aTexto(p))
        assertEquals(p.libro.habitos.toSet(), vuelta.libro.habitos.toSet())
        assertEquals(p.libro.registros.toSet(), vuelta.libro.registros.toSet())
        assertEquals(p.prefs, vuelta.prefs)
        assertNull(PaqueteMudanza.comparar(p, vuelta))
        // los tipos se conservan (un Long no vuelve como Int, ni un Float como Double)
        assertTrue(vuelta.prefs.getValue(APP)["ultimoEvento"] is Long)
        assertTrue(vuelta.prefs.getValue(SENTIDOS)["volumen"] is Float)
        assertTrue(vuelta.prefs.getValue(SENTIDOS)["veces"] is Int)
        assertEquals(setOf("a", "b"), vuelta.prefs.getValue(SENTIDOS)["vistos"])
    }

    @Test fun traeTambienLoArchivadoYLasLapidas() {
        val vuelta = PaqueteMudanza.deTexto(PaqueteMudanza.aTexto(kosmia()))
        assertTrue(vuelta.libro.habitos.any { it.id == "viejo" && it.archivado })
        assertTrue(vuelta.libro.habitos.any { it.id == "borrado" && it.borrado })
        assertTrue(vuelta.libro.registros.any { it.nota.startsWith("Con nota") && it.nota.endsWith("y salto") })
    }

    @Test fun loQueLlegaCortadoNoSeUsa() {
        val texto = PaqueteMudanza.aTexto(kosmia())
        for (corte in listOf(0, 1, texto.length / 3, texto.length / 2, texto.length - 1)) {
            try {
                PaqueteMudanza.deTexto(texto.substring(0, corte))
                fail("con $corte de ${texto.length} caracteres no tenía que valer")
            } catch (e: PaqueteRoto) {
                // bien
            }
        }
    }

    @Test fun siFaltaUnHabitoOUnDiaNoSeUsa() {
        val j = JSONObject(PaqueteMudanza.aTexto(kosmia()))
        val sinHabito = JSONObject(j.toString()).also { it.getJSONObject("libro").getJSONArray("habitos").remove(0) }
        assertRoto(sinHabito.toString(), "faltan hábitos")
        val sinDia = JSONObject(j.toString()).also { it.getJSONObject("libro").getJSONArray("registros").remove(0) }
        assertRoto(sinDia.toString(), "faltan días")
        val sinAjuste = JSONObject(j.toString()).also { it.getJSONObject("prefs").getJSONObject(ECO).remove("refresh") }
        assertRoto(sinAjuste.toString(), "faltan ajustes")
        // un hábito que no se entiende (Sincro se lo saltaría sin decir nada)
        val roto = JSONObject(j.toString()).also { it.getJSONObject("libro").getJSONArray("habitos").getJSONObject(0).remove("id") }
        assertRoto(roto.toString(), "faltan hábitos")
    }

    @Test fun otraCosaNoEsUnPaquete() {
        assertRoto(Sincro.aJson(Demo.tipico()).toString(), "no es un paquete")
        assertRoto("""{"formato":"ethia.mudanza","version":99}""", "más nueva")
        assertRoto("""{"formato":"ethia.mudanza","version":1}""", "resumen")
    }

    @Test fun unaPreferenciaRaraNoSeCuela() {
        try {
            PaqueteMudanza.aTexto(Paquete(Libro(emptyList(), emptyList()), mapOf(APP to mapOf<String, Any>("x" to 1.5))))
            fail("un Double no lo guarda SharedPreferences")
        } catch (e: IllegalArgumentException) {
            // bien
        }
    }

    private fun assertRoto(texto: String, motivo: String) {
        try {
            PaqueteMudanza.deTexto(texto)
            fail("tenía que fallar ($motivo)")
        } catch (e: PaqueteRoto) {
            assertTrue("«${e.message}» tenía que decir «$motivo»", e.message!!.contains(motivo))
        }
    }

    // ------------------------------------------------------------ qué se queda Ethia

    private val vacia = mapOf(APP to mapOf<String, Any>("dispositivo" to "Pixel-ffffff"), ECO to emptyMap(), SENTIDOS to emptyMap())

    @Test fun ethiaSinEstrenarSeQuedaConTodoTalCual() {
        val k = kosmia()
        val plan = PaqueteMudanza.planear(Libro(emptyList(), emptyList()), vacia, k)
        assertEquals(k.libro, plan.libro)
        // el aparato de Kosmia (no el que Ethia se inventó al abrirse): así sigue siendo el mismo en tu casa
        assertEquals(k.prefs.getValue(APP), plan.prefs.getValue(APP))
        assertEquals(k.prefs.getValue(SENTIDOS), plan.prefs.getValue(SENTIDOS))
        val eco = plan.prefs.getValue(ECO)
        assertEquals("Ethia (SM-A576B)", eco["nombre"])
        assertEquals(k.prefs.getValue(ECO) - "nombre", eco - "nombre")
    }

    @Test fun ethiaYaUsadaJuntaLosHabitosYNoPierdeNada() {
        val k = kosmia()
        val mio = Habito(id = "mio", nombre = "Uno creado en Ethia", actualizado = 1_767_000_000_000, dispositivo = "Pixel-ffffff")
        val local = Libro(listOf(mio), listOf(Registro("mio", LocalDate.of(2026, 12, 29), 1, actualizado = 1_767_000_000_001, dispositivo = "Pixel-ffffff")))
        val localPrefs = mapOf(APP to mapOf<String, Any>("dispositivo" to "Pixel-ffffff"), ECO to emptyMap(), SENTIDOS to mapOf<String, Any>("sonido" to true))
        val plan = PaqueteMudanza.planear(local, localPrefs, k)
        assertTrue(plan.libro.habitos.any { it.id == "mio" })
        for (h in k.libro.habitos) assertTrue("falta ${h.id}", plan.libro.habitos.any { it.id == h.id })
        assertTrue(plan.libro.registros.any { it.habito == "mio" })
        // lo que Ethia ya tenía gana; lo que no tenía, llega
        assertEquals(true, plan.prefs.getValue(SENTIDOS)["sonido"])
        assertEquals(0.35f, plan.prefs.getValue(SENTIDOS)["volumen"])
        // Ethia no estaba en ninguna casa: se trae la de Kosmia con su aparato y su último evento
        assertEquals(true, plan.prefs.getValue(ECO)["conectado"])
        assertEquals("SM-A576B-1a2b3c", plan.prefs.getValue(APP)["dispositivo"])
        assertEquals(4242L, plan.prefs.getValue(APP)["ultimoEvento"])
    }

    @Test fun siEthiaYaTieneCasaSeQuedaLaSuya() {
        val k = kosmia()
        val localPrefs = mapOf(
            APP to mapOf<String, Any>("dispositivo" to "Pixel-ffffff", "ultimoEvento" to 9000L),
            ECO to mapOf<String, Any>("conectado" to true, "nombre" to "Ethia (Pixel)", "access" to "suyo"),
            SENTIDOS to emptyMap(),
        )
        val plan = PaqueteMudanza.planear(Libro(emptyList(), emptyList()), localPrefs, k)
        assertEquals("suyo", plan.prefs.getValue(ECO)["access"])
        assertEquals("Ethia (Pixel)", plan.prefs.getValue(ECO)["nombre"])
        assertEquals("Pixel-ffffff", plan.prefs.getValue(APP)["dispositivo"])
        assertEquals(9000L, plan.prefs.getValue(APP)["ultimoEvento"])
        // los hábitos de Kosmia llegan igual
        assertEquals(k.libro.habitos.size, plan.libro.habitos.size)
    }

    @Test fun compararVeLoQueNoQuedoGuardado() {
        val k = kosmia()
        assertNull(PaqueteMudanza.comparar(k, k))
        assertNotNull(PaqueteMudanza.comparar(k, k.copy(libro = k.libro.copy(habitos = k.libro.habitos.drop(1)))))
        assertNotNull(PaqueteMudanza.comparar(k, k.copy(libro = k.libro.copy(registros = k.libro.registros.drop(1)))))
        assertNotNull(PaqueteMudanza.comparar(k, k.copy(prefs = k.prefs + (ECO to emptyMap()))))
        assertFalse(PaqueteMudanza.comparar(k, k.copy(prefs = k.prefs + (SENTIDOS to (k.prefs.getValue(SENTIDOS) + ("sonido" to true))))) == null)
    }

    @Test fun lasCopiasSeLeenConLosDosNombres() {
        val j = Sincro.aJson(Demo.tipico())
        assertEquals("kosmia", j.getString("formato")) // lo que entienden las Kosmia que queden
        val ethia = JSONObject(j.toString()).put("formato", "ethia")
        assertEquals(Demo.tipico().habitos.size, Sincro.deJson(ethia).habitos.size)
    }
}
