package com.nocheconfy.ethia.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.nocheconfy.ethia.mudanza.Mudanza
import com.nocheconfy.ethia.ui.pantallas.FaseMudanza
import com.nocheconfy.ethia.ui.pantallas.PantallaMudanza
import com.nocheconfy.ethia.ui.pantallas.PantallaYaUsas
import com.nocheconfy.ethia.ui.tema.TemaEthia
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Las pantallas de la mudanza de Kosmia a Ethia, al tamaño del A57 (y una a letra grande), en build/capturas/mudanza/.
 * También que cada botón llama a lo suyo.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w384dp-h832dp-450dpi")
class MudanzaCapturasTest {

    @get:Rule val compose = createComposeRule()

    private val pulsados = ArrayList<String>()

    private fun montar(fase: FaseMudanza) = poner {
        PantallaMudanza(
            fase,
            alPermitirAvisos = { pulsados += "avisos" },
            alAbrirAlarmas = { pulsados += "alarmas" },
            alQuitarVieja = { pulsados += "quitar" },
            alEmpezar = { pulsados += "empezar" },
            alProbarOtraVez = { pulsados += "otra" },
            alEmpezarSinNada = { pulsados += "sinNada" },
        )
    }

    private fun poner(contenido: @Composable () -> Unit) {
        compose.setContent { TemaEthia(false, SentidosDePrueba(), bucles = false) { contenido() } }
        compose.waitForIdle()
    }

    private val traido = Mudanza.Resultado(true, habitos = 6, dias = 184, avisosAntes = true, exactasAntes = true)
    private val nada = Mudanza.Permisos(avisos = false, exactas = false)
    private val todo = Mudanza.Permisos(avisos = true, exactas = true)

    @Test fun trayendo() {
        montar(FaseMudanza.Trayendo)
        compose.onNodeWithText("Kosmia ahora es Ethia").assertExists()
        compose.foto("mudanza/1-trayendo")
    }

    @Test fun hechaConPermisosPorDar() {
        montar(FaseMudanza.Hecha(traido, antes = todo, ahora = nada, viejaInstalada = true))
        compose.onNodeWithText("6 hábitos y 184 días de historial ya están en Ethia, con tus ajustes y tu casa.").assertExists()
        compose.foto("mudanza/2-hecha-permisos")
        compose.onNodeWithText("Permitir").performClick()
        compose.onNodeWithText("Abrir ajustes").performClick()
        compose.onNodeWithText("Quitar Kosmia de antes").performClick()
        compose.onNodeWithText("Empezar").performClick()
        assertEquals(listOf("avisos", "alarmas", "quitar", "empezar"), pulsados)
    }

    @Test fun hechaConTodoDado() {
        montar(FaseMudanza.Hecha(traido, antes = todo, ahora = todo, viejaInstalada = false))
        compose.onNodeWithText("Quitar Kosmia de antes").assertDoesNotExist()
        compose.foto("mudanza/3-hecha-lista")
    }

    @Test fun hechaSoloAvisos() {
        // Kosmia no tenía las alarmas exactas: no se piden
        montar(FaseMudanza.Hecha(traido.copy(habitos = 1, dias = 1), antes = Mudanza.Permisos(true, false), ahora = nada, viejaInstalada = true))
        compose.onNodeWithText("A su hora exacta").assertDoesNotExist()
        compose.onNodeWithText("1 hábito y 1 día de historial ya están en Ethia, con tus ajustes y tu casa.").assertExists()
        compose.foto("mudanza/4-hecha-solo-avisos")
    }

    @Test fun fallo() {
        montar(FaseMudanza.Fallo("Tus datos llegaron incompletos: faltan hábitos (3 de 6). No se ha cambiado nada: vuelve a probar."))
        compose.foto("mudanza/5-fallo")
        compose.onNodeWithText("Probar otra vez").performClick()
        compose.onNodeWithText("Empezar sin traer nada").performClick()
        assertEquals(listOf("otra", "sinNada"), pulsados)
    }

    @Test fun faltaElPuente() {
        montar(FaseMudanza.FaltaPuente)
        compose.foto("mudanza/6-falta-puente")
    }

    @Test fun elPuenteYaMudado() {
        var abrir = 0
        var quitar = 0
        poner { PantallaYaUsas(true, alAbrirEthia = { abrir++ }, alQuitar = { quitar++ }) }
        compose.foto("mudanza/7-ya-usas-ethia")
        compose.onNodeWithText("Abrir Ethia").performClick()
        compose.onNodeWithText("Quitar esta app").performClick()
        assertEquals(1, abrir)
        assertEquals(1, quitar)
    }

    @Test fun elPuenteSinEthia() {
        poner { PantallaYaUsas(false, alAbrirEthia = {}, alQuitar = {}) }
        compose.onNodeWithText("Abrir Ethia").assertDoesNotExist()
        compose.foto("mudanza/8-ya-usas-sin-ethia")
    }
}
