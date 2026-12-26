package com.nocheconfy.kosmia.pc

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.kosmia.logica.Frecuencia
import com.nocheconfy.kosmia.logica.Habito
import com.nocheconfy.kosmia.logica.Recordatorios
import com.nocheconfy.kosmia.logica.Sincro
import com.nocheconfy.kosmia.logica.TextoNatural
import com.nocheconfy.kosmia.ui.Textos
import com.nocheconfy.kosmia.ui.tema.Colores
import com.nocheconfy.kosmia.ui.tema.Icono
import com.nocheconfy.kosmia.ui.tema.Iconos
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalTime

/** Lo que tapa la página (la hoja de la derecha o un aviso en el centro), con el fondo oscurecido. */
@Composable
fun HojaAbierta(e: Estado) {
    val h = e.hoja ?: return
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clicable { e.hoja = null }) {
        // lo de dentro no cierra al pulsar
        val dentro = Modifier.clicable { }
        when (h) {
            is Hoja.Editar -> Lateral(dentro) { HojaEditar(e, h.id) }
            is Hoja.Traer -> Centro(dentro) { HojaTraer(e, h) }
            is Hoja.Borrar -> Centro(dentro) { HojaBorrar(e, h.id) }
        }
    }
}

@Composable
private fun BoxScope.Lateral(dentro: Modifier, contenido: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.align(Alignment.CenterEnd).padding(14.dp).fillMaxHeight().width(500.dp).clip(RoundedCornerShape(30.dp)).background(Colores.Panel)
            .then(dentro).padding(28.dp),
        content = contenido,
    )
}

@Composable
private fun BoxScope.Centro(dentro: Modifier, contenido: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.align(Alignment.Center).width(560.dp).clip(RoundedCornerShape(30.dp)).background(Colores.Panel).then(dentro).padding(30.dp), content = contenido)
}

/**
 * NUEVO / CAMBIAR: todo lo de un hábito a mano, como la hoja «Editar» del móvil. Arriba se puede escribir como se
 * diría («leer 20 min a las 22h») y se rellena solo.
 */
@Composable
private fun ColumnScope.HojaEditar(e: Estado, id: String?) {
    val original = remember(id) { id?.let { e.libro.habito(it) } }
    var h by remember(id) { mutableStateOf(original ?: Habito("h-" + java.util.UUID.randomUUID().toString().take(8), "", inicio = e.hoy(), dispositivo = e.dispositivo)) }
    var frase by remember(id) { mutableStateOf("") }
    val foco = remember { FocusRequester() }
    LaunchedEffect(id) { runCatching { foco.requestFocus() } }

    fun guardar() {
        if (h.nombre.isBlank()) return
        if (original == null) {
            val nuevo = h.copy(orden = (e.libro.habitos.maxOfOrNull { it.orden } ?: -1) + 1, actualizado = System.currentTimeMillis())
            e.cambiar(e.libro.copy(habitos = e.libro.habitos + nuevo))
            e.avisar("Creado: ${nuevo.nombre}")
        } else {
            e.guardar(h)
            e.avisar("Guardado")
        }
        Sonidos.oir("crear")
        e.hoja = null
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        BasicText(if (original == null) "Nuevo hábito" else "Cambiar", Modifier.weight(1f), style = titulo(34.sp))
        BotonRedondo(Iconos.cerrar) { e.hoja = null }
    }
    Spacer(Modifier.height(18.dp))
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        if (original == null) {
            Campo(e, "Escríbelo como lo dirías", frase, foco = foco, ejemplo = "leer 20 min a las 22h") {
                frase = it
                if (it.isNotBlank()) h = TextoNatural.leer(it, e.hoy(), h.id, e.dispositivo).habito
            }
        }
        Campo(e, "Nombre", h.nombre, foco = if (original != null) foco else null) {
            h = h.copy(nombre = it.take(60), icono = TextoNatural.icono(it).takeIf { k -> k != "diario" } ?: h.icono)
        }
        Grupo("Icono") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Iconos.claves.take(8).forEach { k -> Ficha(k, h.icono == k) { h = h.copy(icono = k) } }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Iconos.claves.drop(8).forEach { k -> Ficha(k, h.icono == k) { h = h.copy(icono = k) } }
            }
        }
        Grupo("Tipo") {
            val tipos = Habito.Tipo.entries
            Segmentado(listOf("Hecho", "Cantidad", "Tiempo", "Dejar"), tipos.indexOf(h.tipo)) {
                val t = tipos[it]
                h = h.copy(
                    tipo = t,
                    meta = when (t) { Habito.Tipo.TIEMPO -> if (h.tipo == t) h.meta else 20; Habito.Tipo.CANTIDAD -> if (h.tipo == t) h.meta else 8; else -> 1 },
                    unidad = when (t) { Habito.Tipo.TIEMPO -> "min"; Habito.Tipo.CANTIDAD -> h.unidad.ifBlank { "veces" }; else -> "" },
                )
            }
        }
        if (h.tipo == Habito.Tipo.CANTIDAD || h.tipo == Habito.Tipo.TIEMPO) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText("Meta", Modifier.weight(1f), style = fuerte(15.sp))
                val paso = if (h.tipo == Habito.Tipo.TIEMPO) 5 else 1
                Paso("${h.meta} ${if (h.tipo == Habito.Tipo.TIEMPO) "min" else h.unidad}", { h = h.copy(meta = (h.meta - paso).coerceAtLeast(paso)) }) { h = h.copy(meta = (h.meta + paso).coerceAtMost(999)) }
            }
            if (h.tipo == Habito.Tipo.CANTIDAD) Campo(e, "Unidad", h.unidad) { h = h.copy(unidad = it.take(20)) }
        }
        Grupo("Cuándo") {
            val momentos = Habito.Momento.entries
            Segmentado(listOf("Mañana", "Tarde", "Noche", "Libre"), momentos.indexOf(h.momento)) { h = h.copy(momento = momentos[it]) }
        }
        Grupo("Qué días") {
            val modo = when (h.frecuencia) { is Frecuencia.Dias -> 1; is Frecuencia.VecesSemana -> 2; else -> 0 }
            Segmentado(listOf("Cada día", "Unos días", "Por semana"), modo) {
                h = h.copy(frecuencia = when (it) {
                    1 -> Frecuencia.Dias(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY))
                    2 -> Frecuencia.VecesSemana(3)
                    else -> Frecuencia.Diario
                })
            }
            when (modo) {
                1 -> {
                    val dias = (h.frecuencia as? Frecuencia.Dias)?.dias ?: emptySet()
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        DayOfWeek.entries.forEachIndexed { i, d ->
                            val si = d in dias
                            Box(
                                Modifier.size(44.dp).clip(CircleShape).background(if (si) Colores.Egeo else Colores.Panel2).clicable {
                                    val nuevos = if (si) dias - d else dias + d
                                    if (nuevos.isNotEmpty()) h = h.copy(frecuencia = Frecuencia.Dias(nuevos))
                                },
                                contentAlignment = Alignment.Center,
                            ) { BasicText(Frecuencia.INICIALES[i], style = fuerte(14.sp, if (si) Colores.SobreEgeo else Colores.Tinta)) }
                        }
                    }
                }
                2 -> Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    val veces = (h.frecuencia as? Frecuencia.VecesSemana)?.veces ?: 3
                    BasicText("Veces por semana", Modifier.weight(1f), style = texto(15.sp))
                    Paso("$veces", { h = h.copy(frecuencia = Frecuencia.VecesSemana((veces - 1).coerceAtLeast(1))) }) { h = h.copy(frecuencia = Frecuencia.VecesSemana((veces + 1).coerceAtMost(7))) }
                }
            }
        }
        Grupo("Aviso") {
            val hora = h.recordatorios.firstOrNull()
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText(if (hora == null) "Sin aviso" else "A las ${Textos.hora(hora)}", Modifier.weight(1f), style = texto(15.sp))
                if (hora != null) {
                    Paso(Textos.hora(hora), { h = h.copy(recordatorios = listOf(hora.minusMinutes(15))) }) { h = h.copy(recordatorios = listOf(hora.plusMinutes(15))) }
                    Spacer(Modifier.width(12.dp))
                }
                Interruptor(hora != null) { si -> h = h.copy(recordatorios = if (si) listOf(Recordatorios.horaDe(h.momento)) else emptyList()) }
            }
        }
        if (h.tipo != Habito.Tipo.DEJAR && !h.frecuencia.flexible) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    BasicText("Comodines por semana", style = fuerte(15.sp))
                    BasicText("Días que puedes saltarte sin romper la racha", style = texto(12.sp, Colores.Gris))
                }
                Paso("${h.comodines}", { h = h.copy(comodines = (h.comodines - 1).coerceAtLeast(0)) }) { h = h.copy(comodines = (h.comodines + 1).coerceAtMost(3)) }
            }
        }
        Campo(e, "Por qué (te lo recuerda cuando flojeas)", h.motivo, lineas = 3) { h = h.copy(motivo = it.take(140)) }
    }
    Spacer(Modifier.height(18.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Boton("Cancelar", Modifier.weight(1f), tecla = "Esc", alto = 54.dp) { e.hoja = null }
        Boton(if (original == null) "Crear" else "Guardar", Modifier.weight(1.4f), icono = Iconos.hecho, principal = true, tecla = "Ctrl Intro", alto = 54.dp) { guardar() }
    }
    // Ctrl + Intro guarda desde cualquier cuadro
    DisposableEffect(id) {
        e.alGuardarHoja = ::guardar
        onDispose { e.alGuardarHoja = null }
    }
}

@Composable
private fun Grupo(t: String, contenido: @Composable ColumnScope.() -> Unit) {
    Column {
        BasicText(t, Modifier.padding(bottom = 8.dp), style = fuerte(14.sp, Colores.Gris))
        contenido()
    }
}

@Composable
private fun Campo(e: Estado, t: String, valor: String, lineas: Int = 1, foco: FocusRequester? = null, ejemplo: String? = null, alCambiar: (String) -> Unit) {
    Grupo(t) {
        Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(18.dp)).background(Colores.Panel2).padding(horizontal = 18.dp, vertical = 15.dp)) {
            if (valor.isEmpty() && ejemplo != null) BasicText(ejemplo, style = texto(16.sp, Colores.Gris2))
            BasicTextField(
                valor, alCambiar,
                Modifier.fillMaxWidth().then(if (foco != null) Modifier.focusRequester(foco) else Modifier).onFocusChanged { e.escribiendo = it.isFocused },
                textStyle = texto(16.sp), singleLine = lineas == 1, maxLines = lineas, cursorBrush = SolidColor(Colores.Egeo),
            )
        }
    }
}

@Composable
private fun Ficha(clave: String, elegida: Boolean, alPulsar: () -> Unit) {
    val (hover, si) = encima()
    Box(
        Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(if (elegida) Colores.EgeoNoche else if (si) Colores.Panel3 else Colores.Panel2)
            .then(if (elegida) Modifier.border(2.dp, Colores.Egeo, RoundedCornerShape(14.dp)) else Modifier).then(hover).clicable(alPulsar = alPulsar),
        contentAlignment = Alignment.Center,
    ) { Icono(Iconos.deHabito(clave), if (elegida) Colores.Egeo else Colores.Tinta2, tam = 22.dp) }
}

/** Unas pestañas seguidas (la elegida, en blanco), como las del móvil. */
@Composable
fun Segmentado(opciones: List<String>, elegida: Int, alElegir: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().height(46.dp).clip(CircleShape).background(Colores.Panel2).padding(4.dp)) {
        opciones.forEachIndexed { i, t ->
            val (hover, si) = encima()
            Box(
                Modifier.weight(1f).fillMaxHeight().clip(CircleShape).background(if (i == elegida) Colores.Tinta else if (si) Colores.Panel3 else Color.Transparent)
                    .then(hover).clicable { alElegir(i) },
                contentAlignment = Alignment.Center,
            ) { BasicText(t, style = fuerte(14.sp, if (i == elegida) Colores.Fondo else Colores.Tinta)) }
        }
    }
}

/** Menos · valor · más. */
@Composable
fun Paso(valor: String, alMenos: () -> Unit, alMas: () -> Unit) {
    Row(Modifier.height(44.dp).clip(CircleShape).background(Colores.Panel2), verticalAlignment = Alignment.CenterVertically) {
        BotonRedondo(Iconos.menos, tam = 44.dp, fondo = Colores.Panel2, alPulsar = alMenos)
        BasicText(valor, Modifier.padding(horizontal = 8.dp), style = cifras(16.sp))
        BotonRedondo(Iconos.mas, tam = 44.dp, fondo = Colores.Panel2, alPulsar = alMas)
    }
}

/** TRAER: lo de un archivo (arrastrado o elegido), con lo que trae, antes de juntarlo con lo tuyo. */
@Composable
private fun ColumnScope.HojaTraer(e: Estado, t: Hoja.Traer) {
    val otro = remember(t) { runCatching { Sincro.deJson(JSONObject(t.json)) }.getOrNull() }
    val deGlaux = remember(t) { runCatching { Sincro.vieneDeGlaux(JSONObject(t.json)) }.getOrDefault(false) }
    if (otro == null || otro.habitos.none { !it.borrado }) {
        BasicText("No se puede traer", style = titulo(30.sp))
        Spacer(Modifier.height(10.dp))
        BasicText("«${t.desde}» no es una copia de Kosmia ni de Glaux, o no trae ningún hábito.", style = texto(15.sp, Colores.Gris))
        Spacer(Modifier.height(22.dp))
        Boton("Cerrar", Modifier.fillMaxWidth(), tecla = "Esc") { e.hoja = null }
        return
    }
    val hs = otro.habitos.filter { !it.borrado }
    val tuyos = e.libro.habitos.filter { !it.borrado }.map { it.id }.toSet()
    val repetidos = hs.count { it.id in tuyos }
    val dias = otro.registros.map { it.fecha }.toSet().size
    BasicText("Traer tus hábitos", style = titulo(32.sp))
    Spacer(Modifier.height(10.dp))
    BasicText(
        "${if (hs.size == 1) "1 hábito" else "${hs.size} hábitos"} ${if (deGlaux) "de Glaux" else "de otra Kosmia"}, con $dias días hechos. Se juntan con los tuyos: no se borra nada.",
        style = texto(15.sp, Colores.Tinta2),
    )
    if (repetidos > 0) {
        Spacer(Modifier.height(6.dp))
        BasicText(if (repetidos == hs.size) "Ya los tenías todos: se queda lo más nuevo de cada uno." else "Ya tenías $repetidos: de esos se queda lo más nuevo.", style = texto(14.sp, Colores.Gris))
    }
    Spacer(Modifier.height(16.dp))
    hs.take(6).forEach { h ->
        Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
            IconoHabito(h.icono, false, 36.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                BasicText(h.nombre, style = fuerte(15.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicText(TextoNatural.describir(h), style = texto(12.sp, Colores.Gris), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    if (hs.size > 6) BasicText("y ${hs.size - 6} más", style = texto(14.sp, Colores.Gris))
    Spacer(Modifier.height(20.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Boton("Ahora no", Modifier.weight(1f), tecla = "Esc") { e.hoja = null }
        Boton("Traer ${hs.size}", Modifier.weight(1.3f), icono = Iconos.traer, principal = true, tecla = "Intro") { traer(e, t) }
    }
}

fun traer(e: Estado, t: Hoja.Traer) {
    val n = runCatching { e.importar(t.json) }.getOrNull()
    e.hoja = null
    if (n == null) { Sonidos.oir("error"); e.avisar("Eso no es una copia de Kosmia ni de Glaux") }
    else { Sonidos.oir("crear"); e.avisar(if (n == 1) "Traído 1 hábito" else "Traídos $n hábitos") }
}

/** BORRAR: se pregunta antes (y se ofrece archivar, que no pierde nada). */
@Composable
private fun ColumnScope.HojaBorrar(e: Estado, id: String) {
    val h = e.habito(id) ?: run { e.hoja = null; return }
    BasicText("¿Borrar «${h.nombre}»?", style = titulo(30.sp))
    Spacer(Modifier.height(10.dp))
    BasicText("Se borra también en el móvil, con todos sus días. Si solo quieres dejarlo un tiempo, archívalo: no se pierde nada.", style = texto(15.sp, Colores.Tinta2))
    Spacer(Modifier.height(22.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Boton("Cancelar", Modifier.weight(1f), tecla = "Esc") { e.hoja = null }
        Boton("Archivar", Modifier.weight(1f), icono = Iconos.archivar) { e.hoja = null; e.archivar(h) }
        Boton("Borrar", Modifier.weight(1.3f), icono = Iconos.papelera, tinta = Colores.Aviso, tecla = "Intro") { e.hoja = null; e.borrar(h) }
    }
}
