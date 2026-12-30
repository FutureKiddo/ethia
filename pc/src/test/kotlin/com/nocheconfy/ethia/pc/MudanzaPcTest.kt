package com.nocheconfy.ethia.pc

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Kosmia para Windows → Ethia: se copia (no se mueve), se comprueba y deja la marca que espera Ágora. */
class MudanzaPcTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun kosmia(): File = tmp.newFolder("Kosmia").also { k ->
        File(k, "libro.json").writeText("""{"formato":"kosmia","version":1,"habitos":[{"id":"agua"}],"registros":[]}""")
        File(k, "libro-ayer.json").writeText("""{"formato":"kosmia","version":1,"habitos":[],"registros":[]}""")
        File(k, "ajustes.json").writeText("""{"dispositivo":"PC-1a2b3c","avisos":true}""")
        File(k, "casa.json").writeText("""{"conectado":true,"nombre":"Kosmia (PC)","refresh":"r"}""")
        File(k, "kosmia.lock").writeText("")
        File(k, "abrir").writeText("123")
        File(k, "libro.json.tmp").writeText("a medias")
    }

    private fun marca(ethia: File) = JSONObject(File(ethia, MudanzaPc.MARCA).readText())

    @Test fun copiaTodoSinTocarKosmiaYDejaLaMarca() {
        val k = kosmia()
        val antes = k.listFiles()!!.associate { it.name to it.readBytes().toList() }
        val ethia = File(tmp.root, "Ethia")
        val r = MudanzaPc.hacer(ethia, k)!!
        assertTrue(r.ok)
        assertEquals(4, r.copiados)
        // lo de Kosmia, igual que estaba (copiar, no mover)
        assertEquals(antes, k.listFiles()!!.associate { it.name to it.readBytes().toList() })
        // en Ethia, los datos (no el cerrojo, ni la señal, ni el .tmp)
        assertEquals(setOf("libro.json", "libro-ayer.json", "ajustes.json", "casa.json", MudanzaPc.MARCA), ethia.list()!!.toSet())
        assertEquals(File(k, "libro.json").readText(), File(ethia, "libro.json").readText())
        assertEquals(File(k, "ajustes.json").readText(), File(ethia, "ajustes.json").readText())
        // el nombre en la casa ya es el nuevo; la sesión, la misma
        val casa = JSONObject(File(ethia, "casa.json").readText())
        assertEquals("Ethia (PC)", casa.getString("nombre"))
        assertEquals("r", casa.getString("refresh"))
        val m = marca(ethia)
        assertTrue(m.getBoolean("ok"))
        assertTrue(m.getBoolean("habia"))
        assertEquals(4, m.getInt("copiados"))
        // y la segunda vez ya no hace nada
        assertNull(MudanzaPc.hacer(ethia, k))
    }

    @Test fun sinKosmiaLaMarcaDiceOkIgual() {
        val ethia = File(tmp.root, "Ethia")
        val r = MudanzaPc.hacer(ethia, File(tmp.root, "no-existe"))!!
        assertTrue(r.ok)
        val m = marca(ethia)
        assertTrue(m.getBoolean("ok"))
        assertFalse(m.getBoolean("habia"))
        assertEquals(0, m.getInt("copiados"))
        assertFalse(MudanzaPc.avisoPendiente(ethia))
    }

    @Test fun siEthiaYaTieneLoSuyoNoSePisa() {
        val k = kosmia()
        val ethia = tmp.newFolder("Ethia")
        File(ethia, "libro.json").writeText("lo mío")
        val r = MudanzaPc.hacer(ethia, k)!!
        assertTrue(r.ok)
        assertTrue(r.yaTenia)
        assertEquals("lo mío", File(ethia, "libro.json").readText())
        assertTrue(marca(ethia).getBoolean("yaTenia"))
    }

    @Test fun siSalioMalSeVuelveAProbar() {
        val k = kosmia()
        val ethia = tmp.newFolder("Ethia")
        File(ethia, MudanzaPc.MARCA).writeText("""{"ok":false,"motivo":"algo"}""")
        assertTrue(MudanzaPc.pendiente(ethia))
        val r = MudanzaPc.hacer(ethia, k)
        assertNotNull(r)
        assertTrue(r!!.ok)
        assertTrue(marca(ethia).getBoolean("ok"))
        assertFalse(MudanzaPc.pendiente(ethia))
    }

    @Test fun elAvisoSaleUnaSolaVez() {
        val ethia = File(tmp.root, "Ethia")
        MudanzaPc.hacer(ethia, kosmia())
        assertTrue(MudanzaPc.avisoPendiente(ethia))
        assertFalse(MudanzaPc.avisoPendiente(ethia))
        // la marca sigue diciendo ok para Ágora
        assertTrue(marca(ethia).getBoolean("ok"))
    }

    @Test fun kosmiaCerradaNoTieneElCerrojoCogido() {
        assertFalse(MudanzaPc.kosmiaAbierta(kosmia()))
    }
}
