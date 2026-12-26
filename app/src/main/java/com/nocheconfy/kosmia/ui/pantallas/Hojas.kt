package com.nocheconfy.kosmia.ui.pantallas

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.kosmia.logica.Frecuencia
import com.nocheconfy.kosmia.logica.Habito
import com.nocheconfy.kosmia.logica.TextoNatural
import com.nocheconfy.kosmia.ui.Ambiente
import com.nocheconfy.kosmia.ui.Textos
import com.nocheconfy.kosmia.ui.piezas.Escribir
import com.nocheconfy.kosmia.ui.piezas.Etiqueta
import com.nocheconfy.kosmia.ui.piezas.IconoHabito
import com.nocheconfy.kosmia.ui.piezas.Interruptor
import com.nocheconfy.kosmia.ui.piezas.Paso
import com.nocheconfy.kosmia.ui.piezas.Pildora
import com.nocheconfy.kosmia.ui.piezas.PiezasEntendidas
import com.nocheconfy.kosmia.ui.piezas.Segmentado
import com.nocheconfy.kosmia.ui.piezas.panel
import com.nocheconfy.kosmia.ui.tema.Colores
import com.nocheconfy.kosmia.ui.tema.Haptica
import com.nocheconfy.kosmia.ui.tema.LocalSentidos
import com.nocheconfy.kosmia.ui.tema.Muelles
import com.nocheconfy.kosmia.ui.tema.Sonido
import com.nocheconfy.kosmia.ui.tema.fuerte
import com.nocheconfy.kosmia.ui.tema.pulsable
import com.nocheconfy.kosmia.ui.tema.texto
import com.nocheconfy.kosmia.ui.tema.titulo
import java.time.DayOfWeek
import java.time.LocalTime

/**
 * NUEVO HÁBITO: se escribe como se diría. Debajo, en directo, cómo queda (el icono cambia con un
 * giro cuando Kosmia reconoce otra cosa) y las piezas entendidas.
 */
@Composable
fun HojaNuevo(amb: Ambiente, inicial: String) {
    val acc = amb.acc
    val hoy = acc.hoy()
    var texto by rememberSaveable { mutableStateOf(inicial) }
    val sentidos = LocalSentidos.current
    val vista = LocalView.current
    val foco = remember { FocusRequester() }
    val lectura = remember(texto) { if (texto.isBlank()) null else TextoNatural.leer(texto, hoy, id = "vista") }
    LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }

    fun crear() {
        if (texto.isBlank()) return
        val h = acc.crear(texto)
        sentidos.oir(Sonido.Crear)
        sentidos.sentir(Haptica.Confirmar, vista)
        amb.nav.hoja = null
        amb.nav.avisar("Creado: ${h.nombre}", "Deshacer") { acc.borrar(h) }
    }

    Column {
        BasicText("Nuevo hábito", Modifier.semantics { heading() }, style = titulo(30.sp))
        Spacer(Modifier.height(4.dp))
        BasicText("Escríbelo como lo dirías: cuánto, qué días, a qué hora.", style = texto(14.sp, Colores.Gris))
        Spacer(Modifier.height(16.dp))
        Escribir(texto, { texto = it }, hoy, ::crear, foco = foco, pista = "meditar 10 min por la mañana")
        PiezasEntendidas(texto, hoy)
        AnimatedVisibility(lectura != null, enter = expandVertically(Muelles.espacial()) + fadeIn(), exit = shrinkVertically(Muelles.efecto()) + fadeOut()) {
            val h = lectura?.habito
            if (h != null) {
                Row(Modifier.padding(top = 12.dp).fillMaxWidth().panel(Colores.Panel2, 22.dp).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    AnimatedContent(h.icono, label = "icono", transitionSpec = { scaleIn(Muelles.rebote(), initialScale = 0.5f) + fadeIn() togetherWith scaleOut(tween(120), targetScale = 0.5f) + fadeOut(tween(120)) }) {
                        IconoHabito(it, false, tam = 46.dp, fondo = Colores.Panel3)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        BasicText(h.nombre, style = fuerte(17.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        BasicText(TextoNatural.describir(h) + if (h.momento != Habito.Momento.CUALQUIERA) " · ${h.momento.nombre.lowercase()}" else "", style = texto(13.sp, Colores.Gris), maxLines = 2)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        BasicText("Prueba con", style = fuerte(14.sp, Colores.Gris))
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(EJEMPLOS) { e -> Etiqueta(e, Modifier.pulsable(Sonido.Tic, Haptica.Tic) { texto = e }, fondo = Colores.Panel2) }
        }
        Spacer(Modifier.height(20.dp))
        Pildora("Crear hábito", Modifier.fillMaxWidth(), habilitado = texto.isNotBlank(), alto = 58.dp, sonido = null) { crear() }
    }
}

/** EDITAR: todo lo de un hábito, a mano (para lo que no se dice escribiendo). */
@Composable
fun HojaEditar(amb: Ambiente, id: String) {
    val acc = amb.acc
    val original = remember(id) { acc.libro.value.habito(id) } ?: return
    var h by remember(id) { mutableStateOf(original) }
    val sentidos = LocalSentidos.current
    val alto = LocalConfiguration.current.screenHeightDp.dp * 0.72f

    Column(Modifier.heightIn(max = alto)) {
        BasicText("Editar", Modifier.semantics { heading() }, style = titulo(30.sp))
        Spacer(Modifier.height(14.dp))
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Campo("Nombre", h.nombre) { h = h.copy(nombre = it.take(60), icono = TextoNatural.icono(it).takeIf { k -> k != "diario" } ?: h.icono) }
            Grupo("Tipo") {
                val tipos = Habito.Tipo.entries
                Segmentado(listOf("Hecho", "Cantidad", "Tiempo", "Dejar"), tipos.indexOf(h.tipo), Modifier.fillMaxWidth()) {
                    val t = tipos[it]
                    h = h.copy(tipo = t, meta = when (t) { Habito.Tipo.TIEMPO -> if (h.tipo == t) h.meta else 20; Habito.Tipo.CANTIDAD -> if (h.tipo == t) h.meta else 8; else -> 1 }, unidad = when (t) { Habito.Tipo.TIEMPO -> "min"; Habito.Tipo.CANTIDAD -> h.unidad.ifBlank { "veces" }; else -> "" })
                }
            }
            AnimatedVisibility(h.tipo == Habito.Tipo.CANTIDAD || h.tipo == Habito.Tipo.TIEMPO, enter = expandVertically(Muelles.espacial()) + fadeIn(), exit = shrinkVertically(Muelles.efecto()) + fadeOut()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicText("Meta", Modifier.weight(1f), style = fuerte(15.sp))
                    val paso = if (h.tipo == Habito.Tipo.TIEMPO) 5 else 1
                    Paso("${h.meta} ${if (h.tipo == Habito.Tipo.TIEMPO) "min" else h.unidad}", que = "meta", alMenos = { h = h.copy(meta = (h.meta - paso).coerceAtLeast(paso)) }, alMas = { h = h.copy(meta = (h.meta + paso).coerceAtMost(999)) })
                }
            }
            if (h.tipo == Habito.Tipo.CANTIDAD) Campo("Unidad", h.unidad) { h = h.copy(unidad = it.take(20)) }
            Grupo("Cuándo") {
                val momentos = Habito.Momento.entries
                Segmentado(listOf("Mañana", "Tarde", "Noche", "Libre"), momentos.indexOf(h.momento), Modifier.fillMaxWidth()) { h = h.copy(momento = momentos[it]) }
            }
            Grupo("Qué días") {
                val modo = when (h.frecuencia) { is Frecuencia.Dias -> 1; is Frecuencia.VecesSemana -> 2; else -> 0 }
                Segmentado(listOf("Cada día", "Unos días", "Por semana"), modo, Modifier.fillMaxWidth()) {
                    h = h.copy(frecuencia = when (it) {
                        1 -> Frecuencia.Dias(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY))
                        2 -> Frecuencia.VecesSemana(3)
                        else -> Frecuencia.Diario
                    })
                }
                AnimatedContent(modo, label = "dias", transitionSpec = { fadeIn(tween(180, 60)) togetherWith fadeOut(tween(100)) }) { m ->
                    when (m) {
                        1 -> {
                            val dias = (h.frecuencia as? Frecuencia.Dias)?.dias ?: emptySet()
                            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                DayOfWeek.entries.forEachIndexed { i, d ->
                                    val si = d in dias
                                    val fondo by animateColorAsState(if (si) Colores.Egeo else Colores.Panel2, Muelles.efecto(), label = "dia")
                                    Box(
                                        Modifier
                                            .size(40.dp)
                                            .pulsable(Sonido.Tic, Haptica.Tic, escala = 0.88f, etiqueta = Textos.es.let { d.getDisplayName(java.time.format.TextStyle.FULL, it) }) {
                                                val nuevos = if (si) dias - d else dias + d
                                                if (nuevos.isNotEmpty()) h = h.copy(frecuencia = Frecuencia.Dias(nuevos))
                                            }
                                            .semantics { selected = si }
                                            .clip(CircleShape)
                                            .background(fondo),
                                        contentAlignment = Alignment.Center,
                                    ) { BasicText(Frecuencia.INICIALES[i], style = fuerte(14.sp, if (si) Colores.SobreEgeo else Colores.Tinta)) }
                                }
                            }
                        }
                        2 -> Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            val veces = (h.frecuencia as? Frecuencia.VecesSemana)?.veces ?: 3
                            BasicText("Veces por semana", Modifier.weight(1f), style = texto(15.sp))
                            Paso("$veces", que = "veces por semana", alMenos = { h = h.copy(frecuencia = Frecuencia.VecesSemana((veces - 1).coerceAtLeast(1))) }, alMas = { h = h.copy(frecuencia = Frecuencia.VecesSemana((veces + 1).coerceAtMost(7))) })
                        }
                        else -> Spacer(Modifier.height(0.dp))
                    }
                }
            }
            Grupo("Aviso") {
                val hora = h.recordatorios.firstOrNull()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicText(if (hora == null) "Sin aviso" else "A las ${Textos.hora(hora)}", Modifier.weight(1f), style = texto(15.sp))
                    Interruptor(hora != null, "Aviso") { si -> h = h.copy(recordatorios = if (si) listOf(com.nocheconfy.kosmia.logica.Recordatorios.horaDe(h.momento)) else emptyList()) }
                }
                AnimatedVisibility(hora != null, enter = expandVertically(Muelles.espacial()) + fadeIn(), exit = shrinkVertically(Muelles.efecto()) + fadeOut()) {
                    Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        BasicText("Hora", Modifier.weight(1f), style = texto(15.sp, Colores.Gris))
                        val t = hora ?: LocalTime.of(19, 0)
                        Paso(Textos.hora(t), que = "hora del aviso", alMenos = { h = h.copy(recordatorios = listOf(t.minusMinutes(15))) }, alMas = { h = h.copy(recordatorios = listOf(t.plusMinutes(15))) })
                    }
                }
            }
            if (h.tipo != Habito.Tipo.DEJAR && !h.frecuencia.flexible) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        BasicText("Comodines por semana", style = fuerte(15.sp))
                        BasicText("Días que puedes saltarte sin romper la racha", style = texto(12.sp, Colores.Gris))
                    }
                    Paso("${h.comodines}", que = "comodines", alMenos = { h = h.copy(comodines = (h.comodines - 1).coerceAtLeast(0)) }, alMas = { h = h.copy(comodines = (h.comodines + 1).coerceAtMost(3)) })
                }
            }
            Campo("Por qué (te lo recuerda)", h.motivo, lineas = 3) { h = h.copy(motivo = it.take(140)) }
        }
        Spacer(Modifier.height(16.dp))
        Pildora("Guardar", Modifier.fillMaxWidth(), habilitado = h.nombre.isNotBlank() && h != original, alto = 58.dp, sonido = null) {
            acc.guardar(h)
            sentidos.oir(Sonido.Crear)
            amb.nav.hoja = null
            amb.nav.avisar("Guardado")
        }
    }
}

@Composable
private fun Grupo(titulo: String, contenido: @Composable ColumnScope.() -> Unit) {
    Column {
        BasicText(titulo, Modifier.padding(bottom = 8.dp), style = fuerte(14.sp, Colores.Gris))
        contenido()
    }
}

@Composable
private fun Campo(titulo: String, valor: String, lineas: Int = 1, alCambiar: (String) -> Unit) {
    Grupo(titulo) {
        Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).panel(Colores.Panel2, 18.dp).padding(horizontal = 18.dp, vertical = 15.dp)) {
            BasicTextField(
                valor, alCambiar,
                Modifier.fillMaxWidth().semantics { contentDescription = titulo },
                textStyle = texto(16.sp),
                singleLine = lineas == 1,
                maxLines = lineas,
                cursorBrush = SolidColor(Colores.Egeo),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        }
    }
}
