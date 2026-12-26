package com.nocheconfy.kosmia.pc

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.kosmia.logica.Habito
import com.nocheconfy.kosmia.logica.Rachas
import com.nocheconfy.kosmia.logica.TextoNatural
import com.nocheconfy.kosmia.ui.Calculos
import com.nocheconfy.kosmia.ui.Textos
import com.nocheconfy.kosmia.ui.tema.Colores
import com.nocheconfy.kosmia.ui.tema.Icono
import com.nocheconfy.kosmia.ui.tema.Iconos
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters

/**
 * TUS HÁBITOS en el PC: la lista como una tabla (cuándo, racha, últimos 30 días) y, al lado, la ficha del elegido.
 * En el móvil la ficha es otra página; aquí se ven a la vez y se pasa de uno a otro con las flechas.
 */
@Composable
fun PaginaHabitos(e: Estado, anchura: Anchura) {
    val libro = e.libro
    val hoy = e.hoy()
    var filtro by remember { mutableStateOf<Habito.Momento?>(null) }
    // los archivados, aparte: para verlos y recuperarlos
    var verArchivados by remember { mutableStateOf(false) }
    val todos = libro.activos
    val guardados = libro.habitos.filter { it.archivado && !it.borrado }.sortedBy { it.nombre.lowercase() }
    // (si recuperas el último, se vuelve solo a «Todos»)
    val archivados = verArchivados && guardados.isNotEmpty()
    val lista = if (archivados) guardados else todos.filter { filtro == null || it.momento == filtro }
    val elegido = e.habito(e.elegido)?.takeIf { it in (if (archivados) guardados else todos) } ?: lista.firstOrNull()
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(30.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    BasicText("Tus hábitos", style = titulo(56.sp))
                    Spacer(Modifier.height(10.dp))
                    BasicText("${todos.size} activos · ${libro.habitos.count { it.archivado && !it.borrado }} archivados · en el orden de Hoy", style = texto(16.sp, Colores.Tinta2))
                }
                Boton("Nuevo hábito", icono = Iconos.mas, principal = true) { e.hoja = Hoja.Editar(null) }
            }
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Filtro("Todos", todos.size, filtro == null && !archivados) { filtro = null; verArchivados = false }
                Habito.Momento.entries.forEach { m ->
                    val n = todos.count { it.momento == m }
                    if (n > 0) Filtro(if (m == Habito.Momento.CUALQUIERA) "Cuando quieras" else m.nombre, n, filtro == m && !archivados) { filtro = m; verArchivados = false }
                }
                if (guardados.isNotEmpty()) Filtro("Archivados", guardados.size, archivados) { verArchivados = true; filtro = null }
            }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp)) {
                BasicText("Hábito", Modifier.weight(1f), style = fuerte(13.sp, Colores.Gris2))
                BasicText("Cuándo", Modifier.width(170.dp), style = fuerte(13.sp, Colores.Gris2))
                BasicText("Racha", Modifier.width(96.dp), style = fuerte(13.sp, Colores.Gris2))
                BasicText("Últimos 30 días", Modifier.width(170.dp), style = fuerte(13.sp, Colores.Gris2))
            }
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(lista, key = { it.id }) { h ->
                    val racha = remember(libro, h) { Rachas.actual(libro, h, hoy) }
                    val mes = remember(libro, h) { Calculos.mes(libro, h, hoy) }
                    FilaTabla(
                        h, racha, mes, h == elegido, e.encima == "tabla:${h.id}",
                        alElegir = { e.elegido = h.id },
                        alMenu = { p -> e.elegido = h.id; e.menu = Menu(h.id, p) },
                    )
                }
            }
        }
        if (elegido != null && anchura != Anchura.ESTRECHA) Ficha(e, elegido, Modifier.width(if (anchura == Anchura.ANCHA) 470.dp else 400.dp))
    }
}

@Composable
private fun Filtro(t: String, n: Int, elegido: Boolean, alPulsar: () -> Unit) {
    val (hover, si) = encima()
    Row(
        Modifier.height(38.dp).clip(CircleShape).background(if (elegido) Colores.Tinta else if (si) Colores.Panel2 else Colores.Panel)
            .then(hover).clicable(alPulsar = alPulsar).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(t, style = fuerte(14.sp, if (elegido) Colores.Fondo else Colores.Tinta))
        Spacer(Modifier.width(8.dp))
        BasicText("$n", style = cifras(13.sp, if (elegido) Colores.Fondo.copy(alpha = 0.55f) else Colores.Gris))
    }
}

@Composable
private fun FilaTabla(h: Habito, racha: Int, mes: Int, elegida: Boolean, forzado: Boolean, alElegir: () -> Unit, alMenu: (androidx.compose.ui.geometry.Offset) -> Unit) {
    val (hover, si) = encima(forzado)
    Row(
        Modifier.fillMaxWidth().height(70.dp).padding(bottom = 6.dp).clip(RoundedCornerShape(20.dp))
            .background(if (elegida) Colores.EgeoNoche else if (si) Colores.Panel2 else Colores.Panel)
            .then(hover).clicable(alDerecho = alMenu, alPulsar = alElegir).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconoHabito(h.icono, elegida, 40.dp, if (elegida) Colores.EgeoHondo else Colores.Panel2)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            BasicText(h.nombre, style = fuerte(16.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(TextoNatural.describir(h), style = texto(13.sp, Colores.Gris), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        BasicText(Textos.cuando(h), Modifier.width(170.dp), style = texto(14.sp, Colores.Tinta2), maxLines = 1, overflow = TextOverflow.Ellipsis)
        BasicText(
            when {
                h.tipo == Habito.Tipo.DEJAR -> "${Textos.dias(racha)} sin"
                h.frecuencia.flexible -> if (racha == 1) "1 semana" else "$racha semanas"
                else -> Textos.dias(racha)
            },
            Modifier.width(96.dp), style = fuerte(14.sp, if (racha >= 7) Colores.Egeo else Colores.Tinta2),
        )
        Row(Modifier.width(170.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(110.dp).height(6.dp).clip(CircleShape).background(Colores.Panel3)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(mes / 100f).clip(CircleShape).background(if (mes >= 80) Colores.Egeo else Colores.EgeoMedio))
            }
            Spacer(Modifier.width(12.dp))
            BasicText("$mes %", style = cifras(14.sp, Colores.Tinta2))
        }
    }
}

/** La ficha del hábito elegido: su porqué, sus números y sus últimas 18 semanas día a día. */
@Composable
private fun Ficha(e: Estado, h: Habito, modifier: Modifier) {
    val libro = e.libro
    val hoy = e.hoy()
    val racha = remember(libro, h) { Rachas.actual(libro, h, hoy) }
    val mejor = remember(libro, h) { Rachas.mejor(libro, h, hoy) }
    val mes = remember(libro, h) { Calculos.mes(libro, h, hoy) }
    LazyColumn(modifier.fillMaxHeight().panel(30.dp), contentPadding = PaddingValues(26.dp)) {
        item("cab") { Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconoHabito(h.icono, true, 60.dp, Colores.EgeoNoche)
                Spacer(Modifier.weight(1f))
                Etiqueta(Textos.cuando(h))
            }
            Spacer(Modifier.height(22.dp))
            BasicText(h.nombre, style = titulo(40.sp))
            Spacer(Modifier.height(10.dp))
            BasicText(TextoNatural.describir(h), style = texto(15.sp, Colores.Gris))
            if (h.motivo.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth().panel(18.dp, Colores.Panel2).padding(16.dp)) {
                    Icono(Iconos.nota, Colores.Egeo, tam = 18.dp)
                    Spacer(Modifier.width(12.dp))
                    BasicText(h.motivo, style = texto(15.sp, Colores.Tinta2))
                }
            }
        } }
        item("datos") {
            Row(Modifier.padding(top = 22.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val unidad = if (h.frecuencia.flexible && h.tipo != Habito.Tipo.DEJAR) "semanas" else "días"
                DatoFicha("$racha", if (h.tipo == Habito.Tipo.DEJAR) "días sin" else "$unidad seguidos", Modifier.weight(1f))
                DatoFicha("$mejor", "tu mejor racha", Modifier.weight(1f))
                DatoFicha("$mes %", "este mes", Modifier.weight(1f))
            }
        }
        item("semanas") {
            Column(Modifier.padding(top = 24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicText("Sus últimas semanas", Modifier.weight(1f), style = titulo(20.sp))
                    BasicText("cada cuadro, un día", style = texto(13.sp, Colores.Gris2))
                }
                Spacer(Modifier.height(14.dp))
                val semanas = 18
                val primerLunes = hoy.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks((semanas - 1).toLong())
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(semanas) { s ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            repeat(7) { d ->
                                val f = primerLunes.plusDays((s * 7 + d).toLong())
                                val p: Float? = when {
                                    f.isAfter(hoy) -> null
                                    !h.toca(f) -> -1f
                                    else -> h.progreso(libro.valor(h.id, f))
                                }
                                Box(Modifier.size(19.dp).clip(RoundedCornerShape(5.dp)).background(if (p == null) Color.Transparent else colorDe(p)))
                            }
                        }
                    }
                }
            }
        }
        item("botones") {
            Column(Modifier.padding(top = 26.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Boton("Cambiar", Modifier.weight(1f), icono = Iconos.lapiz, tecla = "F2") { e.hoja = Hoja.Editar(h.id) }
                    if (h.archivado) Boton("Recuperar", Modifier.weight(1f), icono = Iconos.deshacer) { e.archivar(h, false) }
                    else Boton("Archivar", Modifier.weight(1f), icono = Iconos.archivar) { e.archivar(h) }
                }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Teclas("↑", "↓")
                    Spacer(Modifier.width(10.dp))
                    BasicText("para pasar de un hábito a otro · clic derecho, más cosas", style = texto(13.sp, Colores.Gris2))
                }
            }
        }
    }
}

@Composable
private fun DatoFicha(cifra: String, que: String, modifier: Modifier) {
    Column(modifier.panel(20.dp, Colores.Panel2).padding(horizontal = 16.dp, vertical = 14.dp)) {
        BasicText(cifra, style = cifras(30.sp))
        Spacer(Modifier.height(2.dp))
        BasicText(que, style = texto(13.sp, Colores.Gris), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
