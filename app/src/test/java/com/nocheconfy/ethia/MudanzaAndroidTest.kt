package com.nocheconfy.ethia

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.nocheconfy.ethia.datos.Base
import com.nocheconfy.ethia.datos.Ethia
import com.nocheconfy.ethia.eco.Eco
import com.nocheconfy.ethia.eco.EcoAndroid
import com.nocheconfy.ethia.eco.de
import com.nocheconfy.ethia.mudanza.Contenido
import com.nocheconfy.ethia.mudanza.Mudanza
import com.nocheconfy.ethia.mudanza.PaqueteMudanza
import com.nocheconfy.ethia.mudanza.PaqueteMudanza.APP
import com.nocheconfy.ethia.mudanza.PaqueteMudanza.ECO
import com.nocheconfy.ethia.mudanza.PaqueteMudanza.SENTIDOS
import com.nocheconfy.ethia.ui.Demo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.app.Application
import android.app.PendingIntent

/**
 * La mudanza con el Android de Robolectric: una «Kosmia» (su base y sus preferencias, con otros nombres dentro de
 * la misma app) → paquete → Ethia (la base y las preferencias de verdad de esta app). Lo que hace el puente y lo que
 * hace Ethia, menos el ContentProvider entre las dos (que solo existe con dos apps instaladas: eso, en BlueStacks).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MudanzaAndroidTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()

    @Before fun deCero() {
        // lo que guardan las otras pruebas en memoria apunta a otra app de Robolectric
        Base.olvidar()
        Ethia.olvidar()
        EcoAndroid.unico = null
    }

    private val nombresKosmia = mapOf(APP to "kosmia_prueba", ECO to "eco_prueba", SENTIDOS to "sentidos_prueba")

    private fun kosmia(): Contenido {
        val base = Base.aparte(ctx, "kosmia_prueba.db")
        val libro = Demo.tipico()
        base.reemplazar(libro)
        ctx.getSharedPreferences("kosmia_prueba", Context.MODE_PRIVATE).edit()
            .putString("dispositivo", "SM-A576B-1a2b3c").putLong("ultimoEvento", 77L).commit()
        ctx.getSharedPreferences("eco_prueba", Context.MODE_PRIVATE).edit()
            .putBoolean("conectado", true).putString("nombre", "Kosmia (SM-A576B)").putString("access", "a").putString("refresh", "r")
            .putLong("ultimaVez", 1_766_000_000_000L).commit()
        ctx.getSharedPreferences("sentidos_prueba", Context.MODE_PRIVATE).edit()
            .putBoolean("sonido", false).putFloat("volumen", 0.5f).putStringSet("vistos", setOf("x")).commit()
        return Contenido(ctx, base, nombresKosmia)
    }

    @Test fun deKosmiaAEthiaLlegaTodo() {
        val vieja = kosmia().leer()
        assertEquals(Demo.tipico().habitos.size, vieja.libro.habitos.size)
        val texto = PaqueteMudanza.aTexto(vieja)              // lo que da el puente
        val llega = PaqueteMudanza.deTexto(texto)             // lo que lee Ethia
        val ethia = Contenido.deEstaApp(ctx)
        val plan = PaqueteMudanza.planear(ethia.leer().libro, ethia.leer().prefs, llega)
        ethia.escribir(plan)
        assertNull(PaqueteMudanza.comparar(plan, ethia.leer()))

        // y la app de verdad lo ve: los hábitos, el aparato y la casa (con su nombre nuevo)
        Ethia.olvidar()
        val e = Ethia.de(ctx)
        assertEquals(vieja.libro.habitos.toSet(), e.libro.value.habitos.toSet())
        assertEquals(vieja.libro.registros.toSet(), e.libro.value.registros.toSet())
        assertEquals("SM-A576B-1a2b3c", e.dispositivo)
        assertEquals(77L, e.ultimoEvento)
        val eco = Eco.de(ctx)
        assertTrue(eco.conectado)
        assertEquals("Ethia (SM-A576B)", eco.nombre)
        val sentidos = ctx.getSharedPreferences("sentidos", Context.MODE_PRIVATE)
        assertFalse(sentidos.getBoolean("sonido", true))
        assertEquals(0.5f, sentidos.getFloat("volumen", 0f))
        assertEquals(setOf("x"), sentidos.getStringSet("vistos", null))
    }

    @Test fun escribirDejaLosAjustesExactos() {
        val ethia = Contenido.deEstaApp(ctx)
        ctx.getSharedPreferences("sentidos", Context.MODE_PRIVATE).edit().putBoolean("sobra", true).commit()
        val p = kosmia().leer()
        ethia.escribir(p)
        // lo que no viene en el paquete se quita (si no, «comparar» no cuadraría nunca)
        assertFalse(ctx.getSharedPreferences("sentidos", Context.MODE_PRIVATE).contains("sobra"))
        assertNull(PaqueteMudanza.comparar(p, ethia.leer()))
    }

    @Test fun sinKosmiaNoTocaNada() {
        // en las pruebas no hay ninguna com.nocheconfy.kosmia instalada
        assertEquals(Mudanza.Vieja.NO, Mudanza.vieja(ctx))
        assertNull(Mudanza.queToca(ctx))
        assertFalse(Mudanza.faltanPermisos(ctx))
    }

    /** Lo que recibe Elysium Móvil al acabar: MUDANZA_HECHA solo para él, de Kosmia a Ethia y con «quien». */
    @Test fun avisaAElysium() {
        Mudanza.avisarAElysium(ctx)
        val i = shadowOf(ctx as Application).broadcastIntents.last { it.action == "com.nocheconfy.elysium.MUDANZA_HECHA" }
        assertEquals("com.nocheconfy.elysium", i.`package`)
        assertEquals("com.nocheconfy.kosmia", i.getStringExtra("de"))
        assertEquals("com.nocheconfy.ethia", i.getStringExtra("a"))
        @Suppress("DEPRECATION")
        assertTrue(i.getParcelableExtra<PendingIntent>("quien") != null)
    }
}
