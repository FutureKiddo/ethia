package com.nocheconfy.ethia.ui.pantallas

import com.nocheconfy.ethia.BuildConfig
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import com.nocheconfy.ethia.ui.Ambiente
import com.nocheconfy.ethia.ui.piezas.Interruptor
import com.nocheconfy.ethia.ui.piezas.Pildora
import com.nocheconfy.ethia.ui.piezas.PildoraOscura
import com.nocheconfy.ethia.ui.piezas.Seccion
import com.nocheconfy.ethia.ui.piezas.panel
import com.nocheconfy.ethia.ui.tema.Colores
import com.nocheconfy.ethia.ui.tema.Curvas
import com.nocheconfy.ethia.ui.tema.Icono
import com.nocheconfy.ethia.ui.tema.Iconos
import com.nocheconfy.ethia.ui.tema.LocalSentidos
import com.nocheconfy.ethia.ui.tema.Sonido
import com.nocheconfy.ethia.ui.tema.entrada
import com.nocheconfy.ethia.ui.tema.fuerte
import com.nocheconfy.ethia.ui.tema.texto
import com.nocheconfy.ethia.ui.tema.titulo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** AJUSTES: sonidos y vibración, avisos, la casa (Ágora/Elysium), copias y lo archivado. */
@Composable
fun PantallaAjustes(amb: Ambiente) {
    val acc = amb.acc
    val nav = amb.nav
    val sentidos = LocalSentidos.current
    val sonido by sentidos.sonido.collectAsState()
    val vibracion by sentidos.vibracion.collectAsState()
    val casa by acc.casa.collectAsState()
    val libro by acc.libro.collectAsState()
    val scope = rememberCoroutineScope()
    var codigo by rememberSaveable { mutableStateOf("") }
    var uniendo by remember { mutableStateOf(false) }
    var exactas by remember { mutableStateOf(acc.alarmasExactas) }
    val giro = remember { Animatable(0f) }
    val recien = recienAbierta()
    val archivados = libro.habitos.filter { it.archivado && !it.borrado }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = rellenoPagina(abajo = 40.dp)) {
        item("cabecera") { Cabecera(amb, Modifier.entrada(0, recien)) }
        item("titulo") { BasicText("Ajustes", Modifier.semantics { heading() }.entrada(1, recien), style = titulo(44.sp)) }

        item("sentidos") {
            Bloque("Sonido y vibración", Modifier.entrada(2, recien)) {
                Opcion(Iconos.sonido, "Sonidos", "Cristal y agua, muy bajitos. Callan si el móvil está en silencio.") {
                    Interruptor(sonido, "Sonidos") { sentidos.ponerSonido(it); if (it) sentidos.oir(Sonido.Marcar) }
                }
                Opcion(Iconos.vibrar, "Vibración", "Un toque suave en cada acción.") {
                    Interruptor(vibracion, "Vibración") { sentidos.ponerVibracion(it) }
                }
                PildoraOscura("Escuchar los sonidos", Modifier.fillMaxWidth().padding(top = 6.dp), icono = Iconos.sonido, sonido = null) {
                    scope.launch {
                        listOf(Sonido.Toque, Sonido.Marcar, Sonido.Crear, Sonido.Racha, Sonido.Dia).forEach { s -> sentidos.oir(s); delay(if (s == Sonido.Racha) 1500 else 700) }
                    }
                }
            }
        }

        item("avisos") {
            Bloque("Avisos", Modifier.entrada(3, recien)) {
                Opcion(Iconos.campana, "Avisos a su hora exacta", if (exactas) "Activados: llegan al minuto." else "Sin este permiso pueden llegar unos minutos tarde.") {
                    if (!exactas) PildoraOscura("Activar", alto = 40.dp) { acc.pedirAlarmasExactas(); exactas = acc.alarmasExactas }
                    else Icono(Iconos.hecho, Colores.Egeo, tam = 22.dp)
                }
            }
        }

        item("casa") {
            Bloque("Tu casa", Modifier.entrada(4, recien)) {
                AnimatedContent(casa.conectado, label = "casa", transitionSpec = { fadeIn(tween(220, 80)) togetherWith fadeOut(tween(120)) }) { dentro ->
                    if (dentro) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Opcion(Iconos.casa, "Conectado", "Como «${casa.nombre}». " + if (casa.enCola == 0) "Todo enviado." else "${casa.enCola} cambios por enviar.") {}
                            Pildora("Sincronizar ahora", Modifier.fillMaxWidth(), icono = null, sonido = Sonido.Toque) {
                                acc.sincronizar()
                                scope.launch { giro.snapTo(0f); giro.animateTo(360f, tween(700, easing = Curvas.normal)) }
                                nav.avisar("Sincronizando con tu casa…")
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                                Icono(Iconos.sincro, Colores.Gris, Modifier.graphicsLayer { rotationZ = giro.value }, tam = 18.dp)
                                Spacer(Modifier.width(8.dp))
                                BasicText("Se sincroniza sola cada rato", style = texto(13.sp, Colores.Gris))
                            }
                            PildoraOscura("Salir de la casa", Modifier.fillMaxWidth(), tinta = Colores.Aviso) {
                                scope.launch { acc.salirDeCasa(); nav.avisar("Has salido de tu casa") }
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            BasicText("Junta Ethia con Ágora (Elysium) y tus otros aparatos con el código de tu casa.", style = texto(14.sp, Colores.Gris))
                            Box(Modifier.fillMaxWidth().height(54.dp).clip(CircleShape).background(Colores.Panel2).padding(horizontal = 20.dp), contentAlignment = Alignment.CenterStart) {
                                if (codigo.isEmpty()) BasicText("Código de tu casa", style = texto(16.sp, Colores.Gris2))
                                BasicTextField(
                                    codigo, { codigo = it.trim().take(12) },
                                    Modifier.fillMaxWidth().semantics { contentDescription = "Código de tu casa" },
                                    textStyle = fuerte(17.sp).copy(letterSpacing = 2.sp),
                                    singleLine = true,
                                    cursorBrush = SolidColor(Colores.Egeo),
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                )
                            }
                            Pildora(if (uniendo) "Conectando…" else "Unirme", Modifier.fillMaxWidth(), habilitado = codigo.length >= 4 && !uniendo, sonido = null) {
                                uniendo = true
                                scope.launch {
                                    val error = acc.unirse(codigo)
                                    uniendo = false
                                    if (error == null) { sentidos.oir(Sonido.Crear); codigo = ""; nav.avisar("Conectado a tu casa") }
                                    else { sentidos.oir(Sonido.Error); nav.avisar(error) }
                                }
                            }
                        }
                    }
                }
            }
        }

        item("copias") {
            Bloque("Copias", Modifier.entrada(5, recien)) {
                PildoraOscura("Traer una copia (del portapapeles)", Modifier.fillMaxWidth(), icono = Iconos.traer) {
                    val t = acc.pegado()
                    if (t.isNullOrBlank()) { sentidos.oir(Sonido.Error); nav.avisar("Copia primero el texto de la copia") }
                    else try {
                        val n = acc.importar(t)
                        sentidos.oir(Sonido.Crear)
                        nav.avisar(if (n == 1) "Traído 1 hábito" else "Traídos $n hábitos")
                    } catch (e: Exception) {
                        sentidos.oir(Sonido.Error)
                        nav.avisar("Eso no es una copia de Ethia ni de Glaux")
                    }
                }
                PildoraOscura("Copiar una copia", Modifier.fillMaxWidth(), icono = Iconos.copiar) { acc.copiar(acc.exportar()); nav.avisar("Copia en el portapapeles") }
                PildoraOscura("Copiar para Glaux", Modifier.fillMaxWidth(), icono = Iconos.llevar) { acc.copiar(acc.exportarParaGlaux()); nav.avisar("Listo para pegar en Glaux") }
            }
        }

        if (archivados.isNotEmpty()) {
            item("archivados") {
                Bloque("Archivados", Modifier.entrada(6, recien)) {
                    archivados.forEach { h ->
                        Opcion(Iconos.deHabito(h.icono), h.nombre, null) {
                            PildoraOscura("Recuperar", alto = 40.dp, sonido = Sonido.Crear) { acc.archivar(h, false); nav.avisar("${h.nombre} vuelve a tu lista") }
                        }
                    }
                }
            }
        }

        item("pie") {
            Row(Modifier.fillMaxWidth().padding(top = 30.dp).entrada(7, recien), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Icono(Iconos.brote, Colores.Egeo, tam = 18.dp)
                Spacer(Modifier.width(10.dp))
                BasicText("${if (BuildConfig.PUENTE) "Ethia (antes)" else "Ethia"} ${BuildConfig.VERSION_NAME} · tus hábitos, en el Egeo", style = texto(13.sp, Colores.Gris))
            }
        }
    }
}

@Composable
private fun Bloque(titulo: String, modifier: Modifier = Modifier, contenido: @Composable ColumnScope.() -> Unit) {
    Column(modifier) {
        Seccion(titulo)
        Column(Modifier.fillMaxWidth().panel().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = contenido)
    }
}

@Composable
private fun Opcion(icono: ImageVector, nombre: String, detalle: String?, derecha: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.padding(end = 14.dp)) { Icono(icono, Colores.Egeo, tam = 22.dp) }
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            BasicText(nombre, style = fuerte(16.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (detalle != null) BasicText(detalle, style = texto(13.sp, Colores.Gris))
        }
        derecha()
    }
}

