package com.nocheconfy.kosmia.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import com.nocheconfy.kosmia.logica.Habito
import com.nocheconfy.kosmia.logica.Progreso
import com.nocheconfy.kosmia.ui.tema.Haptica
import com.nocheconfy.kosmia.ui.tema.Sonido
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** El botón (o lo que sea pulsable) cuya acción de toque se llama así. */
fun pulsar(etiqueta: String) = SemanticsMatcher("se pulsa como «$etiqueta»") {
    it.config.getOrNull(SemanticsActions.OnClick)?.label == etiqueta
}

fun estado(e: String) = SemanticsMatcher("estado «$e»") { it.config.getOrNull(SemanticsProperties.StateDescription) == e }

/** Recorridos completos con comprobaciones: qué cambia en los datos y qué suena. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class FlujosTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val hoy = Demo.DIA
    private fun Banco.valor(id: String) = acc.libro.value.valor(id, hoy)
    /** Baja por la lista hasta que se vea y lo toca. */
    private fun tocar(m: SemanticsMatcher) {
        compose.bajarHasta(m)
        compose.onNode(m).performClick()
    }
    private fun clic(etiqueta: String) { tocar(pulsar(etiqueta)); compose.waitForIdle() }
    private fun atrasDelSistema() { compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }; compose.waitForIdle() }

    @Test fun marcarYDesmarcar() {
        val b = compose.montar()
        clic("Marcar Leer 20 minutos")
        assertEquals(1, b.valor("leer"))
        assertTrue(Sonido.Marcar in b.sentidos.oidos)
        assertTrue(Haptica.Confirmar in b.sentidos.sentidas)
        b.sentidos.limpiar()
        clic("Desmarcar Leer 20 minutos")
        assertEquals(0, b.valor("leer"))
        assertEquals(listOf(Sonido.Desmarcar), b.sentidos.oidos)
        compose.foto("flujos/marcar-desmarcar")
    }

    @Test fun sumarHastaLaMeta() {
        val b = compose.montar()
        tocar(hasContentDescription("Sumar 1 a Beber agua"))
        compose.waitForIdle()
        assertEquals(7, b.valor("agua"))
        assertTrue("el «tic» de cada toque", Sonido.Tic in b.sentidos.oidos)
        assertFalse(Sonido.Marcar in b.sentidos.oidos)
        tocar(hasContentDescription("Sumar 1 a Beber agua"))
        compose.waitForIdle()
        assertEquals(8, b.valor("agua"))
        assertTrue("al llegar a la meta suena «hecho»", Sonido.Marcar in b.sentidos.oidos)
        // ya hecho: el +1 se convierte en el visto
        compose.onNode(pulsar("Desmarcar Beber agua")).assertExists()
        compose.foto("flujos/agua-8-de-8")
    }

    @Test fun cerrarElDia() {
        val b = compose.montar()
        compose.mainClock.autoAdvance = false
        repeat(2) { tocar(hasContentDescription("Sumar 1 a Beber agua")); compose.mainClock.advanceTimeBy(100) }
        repeat(5) { tocar(hasContentDescription("Sumar 5 a Estudiar")); compose.mainClock.advanceTimeBy(100) }
        assertEquals(60, b.valor("estudiar"))
        assertFalse(Sonido.Dia in b.sentidos.oidos)
        tocar(pulsar("Marcar Leer 20 minutos"))
        compose.mainClock.advanceTimeBy(700)
        val d = Progreso.dia(b.acc.libro.value, hoy)
        assertEquals(d.total, d.hechos)
        assertTrue("al cerrar el día suena su sonido", Sonido.Dia in b.sentidos.oidos)
        assertEquals(1, b.nav.celebrar)
        compose.onNodeWithText("Día cerrado").assertExists()
        compose.foto("flujos/dia-cerrado-celebracion")
        compose.mainClock.advanceTimeBy(3000)
        compose.onNodeWithText("Día cerrado").assertDoesNotExist()
        compose.foto("flujos/dia-cerrado-despues")
    }

    @Test fun deslizarFilas() {
        val b = compose.montar()
        compose.bajarHasta(hasText("Estudiar"))
        compose.onNodeWithText("Estudiar").performTouchInput { swipeRight(startX = left + 10f, endX = left + 520f, durationMillis = 300) }
        compose.waitForIdle()
        assertEquals("deslizar a la derecha lo completa", 60, b.valor("estudiar"))
        assertTrue(Haptica.Umbral in b.sentidos.sentidas)
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Estudiar").performTouchInput { swipeLeft(startX = right - 10f, endX = right - 520f, durationMillis = 300) }
        compose.mainClock.advanceTimeBy(600)
        assertEquals("a la izquierda lo deshace", 0, b.valor("estudiar"))
        compose.onNodeWithText("Estudiar: vuelto a 0").assertExists()
        compose.foto("flujos/deslizar-deshacer-aviso")
        compose.onNodeWithText("Deshacer").performClick()
        compose.mainClock.advanceTimeBy(600)
        assertEquals("y «Deshacer» lo devuelve", 60, b.valor("estudiar"))
    }

    @Test fun escribirYCrear() {
        val b = compose.montar()
        compose.onNode(hasSetTextAction() and hasContentDescription("Escribe un hábito")).performTextInput("leer 20 min a las 22h")
        compose.waitForIdle()
        compose.onNodeWithText("20 min").assertExists()
        compose.onNodeWithText("Aviso 22:00").assertExists()
        compose.foto("flujos/escribir-piezas")
        compose.mainClock.autoAdvance = false
        compose.onNode(pulsar("Crear hábito")).performClick()
        compose.mainClock.advanceTimeBy(500)
        val nuevo = b.acc.libro.value.activos.firstOrNull { it.nombre == "Leer" }
        assertNotNull(nuevo)
        assertEquals(Habito.Tipo.TIEMPO, nuevo!!.tipo)
        assertEquals(20, nuevo.meta)
        assertTrue(Sonido.Crear in b.sentidos.oidos)
        compose.onNodeWithText("Creado: Leer").assertExists()
        compose.foto("flujos/creado-aviso")
        compose.onNodeWithText("Deshacer").performClick()
        compose.mainClock.advanceTimeBy(500)
        assertNull("deshacer lo quita", b.acc.libro.value.habito(nuevo.id))
    }

    @Test fun navegarATodoYVolver() {
        val b = compose.montar()
        val puertas = listOf("Tus hábitos" to "Tus hábitos", "Ajustes" to "Ajustes", "Una a una" to "Hecho", "Tu día" to "Por horas", "Semana" to "Tu semana")
        for ((puerta, se) in puertas) {
            clic(puerta)
            compose.onAllNodes(hasText(se)).onFirst().assertExists()
            assertEquals(2, b.nav.pila.size)
            clic("Volver")
            assertEquals(Ruta.Hoy, b.nav.actual)
        }
        // y con el «atrás» del sistema
        clic("Tus hábitos")
        clic("Abrir Leer 20 minutos")
        assertEquals(Ruta.Detalle("leer"), b.nav.actual)
        atrasDelSistema()
        assertEquals(Ruta.Habitos, b.nav.actual)
        atrasDelSistema()
        assertEquals(Ruta.Hoy, b.nav.actual)
        assertTrue(Sonido.Cerrar in b.sentidos.oidos)
    }

    @Test fun unaAUnaCompleto() {
        val b = compose.montar(inicio = listOf(Ruta.Hoy, Ruta.UnaAUna))
        // la primera es la que tiene hora más temprana: Estudiar (18:00)
        compose.onNodeWithText("Estudiar").assertExists()
        compose.onNodeWithText("Hecho").performClick()
        compose.waitForIdle()
        assertEquals(60, b.valor("estudiar"))
        assertTrue(Sonido.Deslizar in b.sentidos.oidos)
        // la siguiente, Leer: deslizarla a la izquierda la deja para luego (vuelve al final)
        compose.onNodeWithText("Leer 20 minutos").performTouchInput { swipeLeft(startX = right, endX = right - 700f, durationMillis = 250) }
        compose.waitForIdle()
        assertEquals(0, b.valor("leer"))
        compose.onNodeWithText("Beber agua").assertExists()
        compose.onNodeWithText("En 30 min").performClick()
        compose.waitForIdle()
        assertTrue("luego:agua" in b.acc.pedidos)
        // vuelve Leer: el comodín
        compose.onNodeWithText("Usar comodín").performClick()
        compose.waitForIdle()
        assertEquals("Comodín", b.acc.libro.value.registro("leer", hoy)?.nota)
        compose.onNodeWithText("Ya está todo").assertExists()
        compose.foto("flujos/una-a-una-final")
    }

    @Test fun comodinSinComodines() {
        // Gimnasio no tiene comodines (va por semana): el botón sale apagado
        val l = Demo.tipico()
        val soloGym = com.nocheconfy.kosmia.logica.Libro(l.habitos.map { if (it.id == "gym") it else it.copy(archivado = true) }, l.registros.filterNot { it.habito == "gym" && it.fecha == hoy })
        compose.montar(soloGym, listOf(Ruta.Hoy, Ruta.UnaAUna))
        compose.onNodeWithText("Gimnasio").assertExists()
        compose.onNode(hasText("Sin comodín")).assertExists()
        compose.onAllNodes(hasText("Sin comodín")).onFirst().assertIsNotEnabled()
    }

    @Test fun mosaicoYDetalle() {
        val b = compose.montar(inicio = listOf(Ruta.Hoy, Ruta.Habitos))
        // marcar desde la esquina de la tarjeta
        compose.onAllNodes(pulsar("Sumar")).onFirst().performClick()
        compose.waitForIdle()
        assertTrue(Sonido.Marcar in b.sentidos.oidos || Sonido.Tic in b.sentidos.oidos || Sonido.Dia in b.sentidos.oidos)
        // otro día de la semana: el lunes
        clic(Textos.diaCorto(Calculos.lunes(hoy)))
        compose.onAllNodes(hasText(Textos.diaCorto(Calculos.lunes(hoy)) + " · otro día")).onFirst().assertExists()
        compose.foto("flujos/mosaico-lunes")
        clic(Textos.diaCorto(hoy))
        // abrir Leer y corregir el lunes desde su calendario
        clic("Abrir Leer 20 minutos")
        compose.onNodeWithText("Nota de hoy").assertExists()
        val lunes = Calculos.lunes(hoy)
        val antes = b.acc.libro.value.valor("leer", lunes)
        clic(Textos.diaCorto(lunes))
        assertTrue(b.acc.libro.value.valor("leer", lunes) != antes)
        compose.foto("flujos/detalle-leer")
        // borrar y deshacer
        compose.mainClock.autoAdvance = false
        tocar(hasText("Borrar"))
        compose.mainClock.advanceTimeBy(700)
        assertNull(b.acc.libro.value.habito("leer"))
        assertEquals(Ruta.Habitos, b.nav.actual)
        compose.onNodeWithText("Deshacer").performClick()
        compose.mainClock.advanceTimeBy(700)
        assertNotNull(b.acc.libro.value.habito("leer"))
    }

    @Test fun notaDeHoy() {
        val b = compose.montar(inicio = listOf(Ruta.Hoy, Ruta.Detalle("leer")))
        compose.onNode(hasSetTextAction() and hasContentDescription("Nota de hoy")).performTextInput("Capítulo 3, muy bueno")
        compose.mainClock.advanceTimeBy(1500)
        compose.waitForIdle()
        assertEquals("Capítulo 3, muy bueno", b.acc.libro.value.registro("leer", hoy)?.nota)
    }

    @Test fun editarUnHabito() {
        val b = compose.montar(inicio = listOf(Ruta.Hoy, Ruta.Detalle("leer")))
        compose.onNode(hasContentDescription("Editar")).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Cantidad").performClick()
        compose.waitForIdle()
        tocar(hasContentDescription("Más meta")); compose.waitForIdle()
        tocar(hasContentDescription("Más meta"))
        compose.waitForIdle()
        compose.foto("flujos/editar")
        tocar(hasText("Guardar"))
        compose.waitForIdle()
        val h = b.acc.libro.value.habito("leer")!!
        assertEquals(Habito.Tipo.CANTIDAD, h.tipo)
        assertEquals(10, h.meta)
        assertNull(b.nav.hoja)
    }

    @Test fun semanaYMes() {
        compose.montar(inicio = listOf(Ruta.Hoy, Ruta.Semana))
        compose.onNodeWithText("Tu semana").assertExists()
        compose.onNodeWithText("Mes").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Tu mes").assertExists()
        compose.foto("flujos/semana-mes")
    }

    @Test fun ajustesCompletos() {
        val b = compose.montar(inicio = listOf(Ruta.Hoy, Ruta.Ajustes))
        clic("Sonidos")
        assertFalse(b.sentidos.sonido.value)
        clic("Sonidos")
        assertTrue(b.sentidos.sonido.value)
        clic("Vibración")
        assertFalse(b.sentidos.vibracion.value)
        clic("Vibración")
        // la casa
        compose.onNode(hasSetTextAction() and hasContentDescription("Código de tu casa")).performTextInput("abcd12")
        compose.waitForIdle()
        tocar(hasText("Unirme"))
        compose.waitForIdle()
        assertTrue(b.acc.casa.value.conectado)
        compose.onNodeWithText("Conectado").assertExists()
        tocar(hasText("Sincronizar ahora"))
        compose.waitForIdle()
        assertTrue("sincronizar" in b.acc.pedidos)
        // copias: sin nada copiado avisa; después de copiar, trae
        tocar(hasText("Traer una copia (del portapapeles)"))
        compose.waitForIdle()
        assertTrue(Sonido.Error in b.sentidos.oidos)
        tocar(hasText("Copiar una copia"))
        compose.waitForIdle()
        assertNotNull(b.acc.portapapeles)
        tocar(hasText("Copiar para Glaux"))
        compose.waitForIdle()
        assertTrue(b.acc.portapapeles!!.contains("glaux"))
        compose.onNodeWithText("Avisos a su hora exacta").assertExists()
        tocar(hasText("Activar"))
        compose.waitForIdle()
        assertTrue("alarmas" in b.acc.pedidos)
        compose.foto("flujos/ajustes-conectado")
    }

    @Test fun primeraVezSinNada() {
        val b = compose.montar(Demo.vacio())
        compose.onNodeWithText("Empieza por uno pequeño").assertExists()
        compose.onNodeWithText("Beber 8 vasos de agua").performClick()
        compose.waitForIdle()
        compose.onNode(pulsar("Crear hábito")).performClick()
        compose.waitForIdle()
        val h = b.acc.libro.value.activos.single()
        assertEquals(Habito.Tipo.CANTIDAD, h.tipo)
        assertEquals(8, h.meta)
        compose.onAllNodes(hasText(h.nombre)).onFirst().assertExists()
        compose.foto("flujos/primera-vez-creado")
    }

    @Test fun sinAnimaciones() {
        val b = compose.montar(menos = true)
        clic("Marcar Leer 20 minutos")
        assertEquals(1, b.valor("leer"))
        clic("Tus hábitos")
        compose.onNodeWithText("Tus hábitos").assertExists()
        compose.foto("flujos/menos-movimiento")
    }

    @Test fun dejarDe() {
        val b = compose.montar()
        compose.mainClock.autoAdvance = false
        tocar(pulsar("Hoy he caído"))
        compose.mainClock.advanceTimeBy(500)
        assertEquals(1, b.valor("movil"))
        compose.onNodeWithText("Apuntado: hoy has caído. Mañana empiezas otra vez.").assertExists()
        compose.onNode(estado("Hoy has caído")).assertExists()
        compose.foto("flujos/dejar-caido")
        compose.onNodeWithText("Deshacer").performClick()
        compose.mainClock.advanceTimeBy(500)
        assertEquals(0, b.valor("movil"))
    }

    @Test fun traerHabitosDeGlaux() {
        val b = compose.montar()
        val json = """{"formato":"glaux.habitos","version":1,
            "habitos":[{"id":"leer","nombre":"Leer 20 minutos","icono":"leer","dias":[1,2,3,4,5,6,7],"hora":1320,"aviso":true,"orden":0},
                       {"id":"g-plantas","nombre":"Regar las plantas","icono":"agua","dias":[1,4],"hora":null,"aviso":false,"orden":1}],
            "registros":[{"habito":"g-plantas","fecha":"2026-12-21"}]}"""
        compose.runOnIdle { b.nav.hoja = HojaAbierta.Traer(json) }
        compose.waitForIdle()
        compose.onNodeWithText("Traer tus hábitos").assertExists()
        compose.onNodeWithText("Regar las plantas").assertExists()
        compose.foto("hojas/traer/glaux")
        compose.onNodeWithText("Traer 2 hábitos").performClick()
        compose.waitForIdle()
        assertNull(b.nav.hoja)
        assertNotNull(b.acc.libro.value.habito("g-plantas"))
        assertEquals(1, b.acc.libro.value.valor("g-plantas", java.time.LocalDate.of(2026, 12, 21)))
        assertTrue(Sonido.Crear in b.sentidos.oidos)
        // lo que no es una copia no se trae: se dice y nada más
        val antes = b.acc.libro.value
        compose.runOnIdle { b.nav.hoja = HojaAbierta.Traer("{\"hola\":1}") }
        compose.waitForIdle()
        compose.onNodeWithText("No se puede traer").assertExists()
        compose.foto("hojas/traer/no-vale")
        compose.onNodeWithText("Cerrar").performClick()
        compose.waitForIdle()
        assertNull(b.nav.hoja)
        assertEquals(antes, b.acc.libro.value)
    }
}
