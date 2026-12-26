package com.nocheconfy.kosmia.pc

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.kosmia.ui.tema.Colores
import com.nocheconfy.kosmia.ui.tema.Icono
import com.nocheconfy.kosmia.ui.tema.Iconos
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * AJUSTES en el PC, en dos columnas: a la izquierda tu casa (con qué se sincroniza) y las copias; a la derecha lo
 * propio de Windows (avisos, abrir con Windows, la bandeja) y la chuleta de atajos.
 */
@Composable
fun PaginaAjustes(e: Estado, anchura: Anchura) {
    val dos = anchura != Anchura.ESTRECHA
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 30.dp)) {
        item("t") { BasicText("Ajustes", Modifier.padding(bottom = 26.dp), style = titulo(56.sp)) }
        item("c") {
            if (dos) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) { BloqueCasa(e); BloqueCopias(e) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) { BloqueWindows(e); BloqueAtajos() }
            } else Column(verticalArrangement = Arrangement.spacedBy(16.dp)) { BloqueCasa(e); BloqueWindows(e); BloqueCopias(e); BloqueAtajos() }
        }
        item("v") {
            BasicText("Kosmia 0.3.0 para Windows · tus hábitos, en el Egeo", Modifier.padding(top = 22.dp), style = texto(13.sp, Colores.Gris2))
        }
    }
}

@Composable
private fun Bloque(t: String, contenido: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().panel(28.dp).padding(24.dp)) {
        BasicText(t, style = titulo(24.sp))
        Spacer(Modifier.height(16.dp))
        contenido()
    }
}

@Composable
private fun Opcion(icono: ImageVector, t: String, sub: String, apagada: Boolean = false, derecha: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).alpha(if (apagada) 0.45f else 1f), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).clip(CircleShape).background(Colores.Panel2), contentAlignment = Alignment.Center) { Icono(icono, Colores.Egeo, tam = 20.dp) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            BasicText(t, style = fuerte(16.sp))
            BasicText(sub, style = texto(13.sp, Colores.Gris))
        }
        Spacer(Modifier.width(12.dp))
        derecha()
    }
}

/** El interruptor de siempre (como el del móvil). */
@Composable
fun Interruptor(si: Boolean, habilitado: Boolean = true, alCambiar: (Boolean) -> Unit) {
    val fondo by animateColorAsState(if (si) Colores.Egeo else Colores.Panel3)
    val x by animateDpAsState(if (si) 22.dp else 0.dp)
    Box(Modifier.width(52.dp).height(30.dp).clip(CircleShape).background(fondo).then(if (habilitado) Modifier.clicable { alCambiar(!si) } else Modifier).padding(4.dp)) {
        Box(Modifier.offset(x = x).size(22.dp).clip(CircleShape).background(if (si) Colores.SobreEgeo else Colores.Gris))
    }
}

/** TU CASA: el PC es un aparato más de Kosmia; se une con el mismo código que el móvil (sin cuentas nuevas). */
@Composable
private fun BloqueCasa(e: Estado) {
    val c = e.casa
    val corrutinas = rememberCoroutineScope()
    var codigo by remember { mutableStateOf("") }
    var uniendo by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var seguro by remember { mutableStateOf(false) }
    Bloque("Tu casa") {
        if (c.conectada) {
            val sub = when {
                c.sincronizando -> "Sincronizando…"
                c.error != null -> c.error
                c.enCola == 0 -> "Todo enviado · ${c.hace}"
                c.enCola == 1 -> "1 cambio por enviar"
                else -> "${c.enCola} cambios por enviar"
            }
            Opcion(Iconos.casa, "Conectado como «${c.nombre}»", sub)
            Spacer(Modifier.height(8.dp))
            BasicText(if (c.aparatos.isEmpty()) "Aún no ha llegado nada de tus otros aparatos." else "Lo que marcas aquí sale en el móvil, y al revés:", style = texto(14.sp, Colores.Gris))
            Spacer(Modifier.height(10.dp))
            c.aparatos.forEach { (nombre, que) ->
                Row(Modifier.fillMaxWidth().height(46.dp), verticalAlignment = Alignment.CenterVertically) {
                    val icono = when {
                        nombre.contains("móvil", true) -> IconosPc.movil
                        nombre.contains("tablet", true) -> IconosPc.tableta
                        else -> IconosPc.pc
                    }
                    Icono(icono, Colores.Tinta2, tam = 20.dp)
                    Spacer(Modifier.width(14.dp))
                    BasicText(nombre, Modifier.weight(1f), style = texto(15.sp))
                    BasicText(que, style = texto(13.sp, Colores.Gris))
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Boton("Sincronizar ahora", Modifier.weight(1f), icono = Iconos.sincro, principal = true, tecla = "F5") { e.alSincronizar() }
                // salir pide un segundo clic: tus hábitos se quedan en el PC, pero deja de llegar lo del móvil
                Boton(if (seguro) "¿Seguro? Pulsa otra vez" else "Salir de la casa", Modifier.weight(1f), tinta = Colores.Aviso) {
                    if (!seguro) seguro = true else { seguro = false; corrutinas.launch { e.salirDeCasa() } }
                }
            }
            if (seguro) {
                LaunchedEffect(Unit) { delay(4_000); seguro = false }
                BasicText("Tus hábitos se quedan en este PC; solo deja de sincronizar.", Modifier.padding(top = 8.dp), style = texto(13.sp, Colores.Gris))
            }
        } else {
            BasicText("Junta Kosmia del PC con la del móvil y con Ágora: escribe el código de tu casa (en el móvil, Ajustes › Tu casa).", style = texto(14.sp, Colores.Gris))
            Spacer(Modifier.height(14.dp))
            val unir = {
                if (codigo.length >= 4 && !uniendo) {
                    uniendo = true; error = null
                    corrutinas.launch {
                        val r = e.unirse(codigo)
                        uniendo = false
                        if (r == null) { codigo = ""; e.avisar("Conectado a tu casa"); Sonidos.oir("crear") } else { error = r; Sonidos.oir("error") }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(54.dp).clip(CircleShape).background(Colores.Panel2).padding(horizontal = 22.dp), contentAlignment = Alignment.CenterStart) {
                if (codigo.isEmpty()) BasicText("Código de tu casa", style = texto(16.sp, Colores.Gris2))
                BasicTextField(
                    codigo, { codigo = it.trim().take(12); error = null },
                    Modifier.fillMaxWidth().onFocusChanged { e.escribiendo = it.isFocused }.onKeyEvent { k ->
                        if (k.type == KeyEventType.KeyDown && k.key == Key.Enter) { unir(); true } else false
                    },
                    textStyle = cifras(18.sp), singleLine = true, cursorBrush = SolidColor(Colores.Egeo),
                )
            }
            error?.let { BasicText(it, Modifier.padding(start = 12.dp, top = 8.dp), style = texto(13.sp, Colores.Aviso)) }
            Spacer(Modifier.height(10.dp))
            Boton(if (uniendo) "Conectando…" else "Unirme", Modifier.fillMaxWidth().alpha(if (codigo.length >= 4) 1f else 0.5f), principal = true, tecla = if (codigo.length >= 4) "Intro" else null) { unir() }
        }
    }
}

@Composable
private fun BloqueCopias(e: Estado) {
    Bloque("Copias") {
        BasicText("Sin casa también puedes llevar tus hábitos de un sitio a otro. Arrastra a la ventana un archivo de Kosmia o de Glaux y se juntan con los tuyos.", style = texto(14.sp, Colores.Gris))
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Boton("Traer una copia…", Modifier.fillMaxWidth(), icono = Iconos.traer, tecla = "Ctrl O") { e.alTraerArchivo() }
            Boton("Guardar una copia…", Modifier.fillMaxWidth(), icono = Iconos.llevar, tecla = "Ctrl S") { e.alGuardarArchivo() }
        }
    }
}

@Composable
private fun BloqueWindows(e: Estado) {
    val o = e.opciones
    Bloque("En Windows") {
        Opcion(Iconos.campana, "Avisos a su hora", "Como los del móvil, en la esquina de la pantalla.") { Interruptor(o.avisos) { e.alCambiarOpciones(o.copy(avisos = it)) } }
        Opcion(
            IconosPc.ventana, "Abrir con Windows",
            if (o.puedeArrancar) "Kosmia arranca escondida en la bandeja, solo para avisarte." else "Cuando Kosmia esté instalada (con el instalador).",
            apagada = !o.puedeArrancar,
        ) { Interruptor(o.arranque && o.puedeArrancar, habilitado = o.puedeArrancar) { e.alCambiarOpciones(o.copy(arranque = it)) } }
        Opcion(IconosPc.raton, "Quedarse en la bandeja al cerrar", "Junto al reloj: clic para abrir, clic derecho para marcar lo siguiente.") { Interruptor(o.bandeja) { e.alCambiarOpciones(o.copy(bandeja = it)) } }
        Opcion(Iconos.sonido, "Sonidos", "Cristal y agua, muy bajitos.") { Interruptor(o.sonidos) { e.alCambiarOpciones(o.copy(sonidos = it)) } }
    }
}

@Composable
private fun BloqueAtajos() {
    Bloque("Atajos de teclado") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AtajoLinea(listOf("Ctrl", "N"), "Escribir un hábito nuevo")
            AtajoLinea(listOf("↑", "↓"), "Elegir un hábito de la lista")
            AtajoLinea(listOf("Espacio"), "Hecho / deshacer")
            AtajoLinea(listOf("+", "−"), "Sumar o quitar (vasos, minutos)")
            AtajoLinea(listOf("Intro"), "Abrir su ficha")
            AtajoLinea(listOf("F2"), "Cambiar el hábito elegido")
            AtajoLinea(listOf("L"), "Recordármelo en 30 min")
            AtajoLinea(listOf("Alt", "←"), "Ver ayer (para marcar lo que se te olvidó)")
            AtajoLinea(listOf("Ctrl", "1–5"), "Ir a Hoy, Tu día, Una a una, Hábitos, Semana")
            AtajoLinea(listOf("Ctrl", "O"), "Traer una copia (o arrástrala a la ventana)")
            AtajoLinea(listOf("F5"), "Sincronizar ahora")
        }
    }
}
