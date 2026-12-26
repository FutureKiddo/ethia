package com.nocheconfy.kosmia.ui.pantallas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.kosmia.logica.Libro
import com.nocheconfy.kosmia.logica.Sincro
import com.nocheconfy.kosmia.logica.TextoNatural
import com.nocheconfy.kosmia.ui.Ambiente
import com.nocheconfy.kosmia.ui.piezas.IconoHabito
import com.nocheconfy.kosmia.ui.piezas.Pildora
import com.nocheconfy.kosmia.ui.piezas.PildoraOscura
import com.nocheconfy.kosmia.ui.piezas.panel
import com.nocheconfy.kosmia.ui.tema.Colores
import com.nocheconfy.kosmia.ui.tema.Haptica
import com.nocheconfy.kosmia.ui.tema.LocalSentidos
import com.nocheconfy.kosmia.ui.tema.Sonido
import com.nocheconfy.kosmia.ui.tema.fuerte
import com.nocheconfy.kosmia.ui.tema.texto
import com.nocheconfy.kosmia.ui.tema.titulo
import org.json.JSONObject

/** Lo que ha llegado, ya leído: de dónde viene y qué trae. */
private class Llegado(val deGlaux: Boolean, val libro: Libro)

private fun cuantos(n: Int, uno: String, varios: String) = if (n == 1) "1 $uno" else "$n $varios"

/**
 * TRAER: hábitos que llegan de otra app (el botón «Llevar a Kosmia» de Glaux, una copia compartida o
 * abierta desde Archivos). Se enseña qué viene y solo se junta si dices que sí: no se borra nada y,
 * como se guardan los ids, traer lo mismo dos veces no duplica.
 */
@Composable
fun HojaTraer(amb: Ambiente, json: String) {
    val acc = amb.acc
    val nav = amb.nav
    val sentidos = LocalSentidos.current
    val vista = LocalView.current
    val mio by acc.libro.collectAsState()
    val llegado = remember(json) {
        runCatching { val j = JSONObject(json); Llegado(Sincro.vieneDeGlaux(j), Sincro.deJson(j)) }.getOrNull()
    }

    Column {
        if (llegado == null) {
            BasicText("No se puede traer", Modifier.semantics { heading() }, style = titulo(30.sp))
            Spacer(Modifier.height(4.dp))
            BasicText("Lo que ha llegado no es una copia de Kosmia ni de Glaux.", style = texto(14.sp, Colores.Gris))
            Spacer(Modifier.height(20.dp))
            PildoraOscura("Cerrar", Modifier.fillMaxWidth()) { nav.hoja = null }
        } else {
            val habitos = llegado.libro.habitos.filter { !it.borrado }.sortedBy { it.orden }
            val ya = mio.habitos.filter { !it.borrado }.map { it.id }.toSet()
            val repetidos = habitos.count { it.id in ya }
            val de = if (llegado.deGlaux) "de Glaux" else "de otra Kosmia"
            BasicText("Traer tus hábitos", Modifier.semantics { heading() }, style = titulo(30.sp))
            Spacer(Modifier.height(4.dp))
            BasicText(
                "${cuantos(habitos.size, "hábito", "hábitos")} $de, con ${cuantos(llegado.libro.registros.size, "día hecho", "días hechos")}. " +
                    "Se juntan con los tuyos: no se borra nada." +
                    when {
                        repetidos == 0 -> ""
                        repetidos == habitos.size -> " Ya los tenías todos: solo se juntan los días hechos."
                        else -> " Ya tenías $repetidos: de esos solo se juntan los días hechos."
                    },
                style = texto(14.sp, Colores.Gris),
            )
            Spacer(Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                habitos.take(MAXIMO).forEach { h ->
                    Row(Modifier.fillMaxWidth().panel(Colores.Panel2, 22.dp).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconoHabito(h.icono, h.id in ya, tam = 40.dp, fondo = Colores.Panel3)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            BasicText(h.nombre, style = fuerte(16.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            BasicText(TextoNatural.describir(h), style = texto(13.sp, Colores.Gris), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (habitos.size > MAXIMO) BasicText("y ${habitos.size - MAXIMO} más", style = texto(14.sp, Colores.Gris))
            }
            Spacer(Modifier.height(20.dp))
            Pildora(
                if (habitos.size == 1) "Traer 1 hábito" else "Traer ${habitos.size} hábitos",
                Modifier.fillMaxWidth(), alto = 58.dp, habilitado = habitos.isNotEmpty(), sonido = null,
            ) {
                try {
                    val n = acc.importar(json)
                    sentidos.oir(Sonido.Crear)
                    sentidos.sentir(Haptica.Confirmar, vista)
                    nav.hoja = null
                    nav.avisar(if (n == 1) "Traído 1 hábito" else "Traídos $n hábitos")
                } catch (_: Exception) {
                    sentidos.oir(Sonido.Error)
                    nav.avisar("No se ha podido traer")
                }
            }
            Spacer(Modifier.height(10.dp))
            PildoraOscura("Ahora no", Modifier.fillMaxWidth()) { nav.hoja = null }
        }
    }
}

/** Cuántos se enseñan en la lista (el resto, «y N más»). */
private const val MAXIMO = 6
