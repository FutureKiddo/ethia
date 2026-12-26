package com.nocheconfy.kosmia.ui

import androidx.compose.ui.test.junit4.createComposeRule
import com.nocheconfy.kosmia.logica.Libro
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Las 5 capturas de la ficha de la tienda: al tamaño real del A57 (1080 × 2340 px = 384 × 832 dp a 450 ppp),
 * letra 1.0, con los datos inventados de la demo (nada de nadie de verdad).
 * Salen en build/capturas/tienda/; se copian a mano a tienda-nueva/kosmia/capturas.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w384dp-h832dp-450dpi")
class TiendaTest {

    @get:Rule val compose = createComposeRule()

    private fun captura(nombre: String, inicio: List<Ruta>, libro: Libro = Demo.tipico()) {
        compose.montar(libro, inicio, 1f)
        compose.waitForIdle()
        compose.foto("tienda/$nombre")
    }

    @Test fun hoy() = captura("01-hoy", listOf(Ruta.Hoy))
    @Test fun unaAUna() = captura("02-una-a-una", listOf(Ruta.Hoy, Ruta.UnaAUna))
    @Test fun tuDia() = captura("03-tu-dia", listOf(Ruta.Hoy, Ruta.Dia))
    @Test fun semana() = captura("04-tu-semana", listOf(Ruta.Hoy, Ruta.Semana))
    @Test fun habito() = captura("05-habito", listOf(Ruta.Hoy, Ruta.Detalle("leer")))
}
