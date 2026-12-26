package com.nocheconfy.kosmia.ui.pantallas

import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.kosmia.logica.Habito
import com.nocheconfy.kosmia.logica.Progreso
import com.nocheconfy.kosmia.ui.Ambiente
import com.nocheconfy.kosmia.ui.Calculos
import com.nocheconfy.kosmia.ui.Ruta
import com.nocheconfy.kosmia.ui.Textos
import com.nocheconfy.kosmia.ui.piezas.AlHacer
import com.nocheconfy.kosmia.ui.piezas.AnilloDia
import com.nocheconfy.kosmia.ui.piezas.BotonRedondo
import com.nocheconfy.kosmia.ui.piezas.Escribir
import com.nocheconfy.kosmia.ui.piezas.Etiqueta
import com.nocheconfy.kosmia.ui.piezas.FilaHabito
import com.nocheconfy.kosmia.ui.piezas.MeandroRacha
import com.nocheconfy.kosmia.ui.piezas.PiezasEntendidas
import com.nocheconfy.kosmia.ui.piezas.Seccion
import com.nocheconfy.kosmia.ui.piezas.TextoQueCambia
import com.nocheconfy.kosmia.ui.piezas.panel
import com.nocheconfy.kosmia.ui.tema.Colores
import com.nocheconfy.kosmia.ui.tema.Haptica
import com.nocheconfy.kosmia.ui.tema.Icono
import com.nocheconfy.kosmia.ui.tema.Iconos
import com.nocheconfy.kosmia.ui.tema.LocalSentidos
import com.nocheconfy.kosmia.ui.tema.Muelles
import com.nocheconfy.kosmia.ui.tema.Sonido
import com.nocheconfy.kosmia.ui.tema.entrada
import com.nocheconfy.kosmia.ui.tema.fuerte
import com.nocheconfy.kosmia.ui.tema.pulsable
import com.nocheconfy.kosmia.ui.tema.texto
import com.nocheconfy.kosmia.ui.tema.titulo

val EJEMPLOS = listOf("Beber 8 vasos de agua", "Leer 20 min a las 22h", "Gimnasio L X V a las 18", "Sin móvil en la cama", "Meditar 10 min por la mañana")

/** Las acciones de una fila, ya con su sonido (y para el día que toque). */
fun Ambiente.alHacer(h: Habito, fecha: java.time.LocalDate, abrir: () -> Unit = { nav.ir(Ruta.Detalle(h.id)) }) = AlHacer(
    alternar = { hacer.alternar(h, fecha) },
    sumar = { hacer.sumar(h, fecha, it) },
    completar = { hacer.completar(h, fecha) },
    vaciar = { hacer.vaciar(h, fecha) },
    abrir = abrir,
)

/**
 * HOY: el centro de Kosmia. Arriba, el día (aro + greca de los últimos 7 días); debajo, escribir un
 * hábito nuevo; tres puertas a las otras vistas; y la lista por momentos del día.
 */
@Composable
fun PantallaHoy(amb: Ambiente) {
    val acc = amb.acc
    val nav = amb.nav
    val libro by acc.libro.collectAsState()
    val hoy = acc.hoy()
    val dia = remember(libro, hoy) { Progreso.dia(libro, hoy) }
    val semana = remember(libro, hoy) { Calculos.ultimosDias(libro, hoy, 7).map { it >= 0.999f } }
    val resumen = remember(libro, hoy) { Calculos.resumen(libro, Calculos.lunes(hoy), Calculos.lunes(hoy).plusDays(6), hoy) }
    val siguiente = remember(dia) { Calculos.siguiente(dia, acc.ahora()) }
    var escrito by rememberSaveable { mutableStateOf("") }
    val sentidos = LocalSentidos.current
    val vista = LocalView.current
    val recien = recienAbierta()

    // lo que llega compartido desde otra app se queda escrito, listo para crear
    LaunchedEffect(nav.compartido) {
        if (nav.compartido.isNotBlank()) { escrito = nav.compartido; nav.compartido = "" }
    }

    fun crear() {
        if (escrito.isBlank()) return
        val h = acc.crear(escrito)
        escrito = ""
        sentidos.oir(Sonido.Crear)
        sentidos.sentir(Haptica.Confirmar, vista)
        val cuando = if (h.toca(hoy)) "" else " · ${h.frecuencia.texto.lowercase()}"
        nav.avisar("Creado: ${h.nombre}$cuando", "Deshacer") { acc.borrar(h) }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = rellenoPagina(abajo = 40.dp)) {
        item("cabecera") {
            Row(Modifier.fillMaxWidth().padding(bottom = 14.dp).entrada(0, recien), verticalAlignment = Alignment.CenterVertically) {
                Icono(Iconos.meandro, Colores.Egeo, tam = 20.dp)
                Spacer(Modifier.width(10.dp))
                BasicText(Textos.fechaLarga(hoy), Modifier.weight(1f), style = texto(15.sp, Colores.Gris), maxLines = 1, overflow = TextOverflow.Ellipsis)
                BotonRedondo(Iconos.mosaico, "Tus hábitos", sonido = Sonido.Abrir) { nav.ir(Ruta.Habitos) }
                Spacer(Modifier.width(8.dp))
                BotonRedondo(Iconos.ajustes, "Ajustes", sonido = Sonido.Abrir) { nav.ir(Ruta.Ajustes) }
            }
        }
        item("heroe") {
            Row(Modifier.fillMaxWidth().entrada(1, recien), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    BasicText("Hoy", Modifier.semantics { heading() }, style = titulo(64.sp))
                    Spacer(Modifier.height(8.dp))
                    TextoQueCambia(Textos.resumenHoy(dia), texto(15.sp, Colores.Tinta2), lineas = 3)
                    Spacer(Modifier.height(12.dp))
                    MeandroRacha(semana, alto = 16.dp)
                }
                Spacer(Modifier.width(12.dp))
                AnilloDia(dia.anillo, dia.total, tam = 128.dp)
            }
        }
        item("escribir") {
            Column(Modifier.padding(top = 22.dp).entrada(2, recien)) {
                Escribir(escrito, { escrito = it }, hoy, ::crear)
                PiezasEntendidas(escrito, hoy)
            }
        }
        item("puertas") {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp).entrada(3, recien), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val quedan = dia.total - dia.hechos
                Puerta(Iconos.cartas, "Una a una", if (dia.total == 0) "Nada hoy" else if (quedan == 0) "Todo hecho" else "Quedan $quedan", Modifier.weight(1f)) { nav.ir(Ruta.UnaAUna) }
                Puerta(Iconos.horario, "Tu día", siguiente?.let { s -> Calculos.horaDe(s.habito)?.let { Textos.hora(it) + " " + s.habito.nombre } ?: s.habito.nombre } ?: "Nada más", Modifier.weight(1f)) { nav.ir(Ruta.Dia) }
                Puerta(Iconos.grafica, "Semana", "${resumen.porcentaje} %", Modifier.weight(1f)) { nav.ir(Ruta.Semana) }
            }
        }
        if (dia.total == 0) {
            item("vacio") {
                Column(Modifier.padding(top = 26.dp).fillMaxWidth().panel().padding(20.dp).entrada(4, recien)) {
                    BasicText(if (libro.activos.isEmpty()) "Empieza por uno pequeño" else "Hoy toca descansar", style = fuerte(18.sp))
                    Spacer(Modifier.height(6.dp))
                    BasicText(
                        if (libro.activos.isEmpty()) "Escríbelo arriba como lo dirías. Kosmia entiende horas, días y cantidades. Prueba con uno de estos:"
                        else "Ninguno de tus hábitos toca hoy. Si quieres empezar otro, escríbelo arriba.",
                        style = texto(14.sp, Colores.Gris),
                    )
                    if (libro.activos.isEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(EJEMPLOS) { e ->
                                Etiqueta(e, Modifier.pulsable(Sonido.Tic, Haptica.Tic) { escrito = e }, fondo = Colores.Panel3)
                            }
                        }
                    }
                }
            }
        }
        dia.porMomento().forEach { (momento, lista) ->
            item("m-${momento.name}") {
                Seccion(if (momento == Habito.Momento.CUALQUIERA) "Cuando quieras" else momento.nombre, Modifier.animateItem().entrada(4, recien))
            }
            lista.forEachIndexed { i, hh ->
                item(hh.habito.id) {
                    FilaHabito(
                        hh, Textos.subtitulo(hh), amb.alHacer(hh.habito, hoy),
                        Modifier
                            .padding(bottom = 8.dp)
                            .animateItem(fadeInSpec = Muelles.efecto(), placementSpec = Muelles.espacial(IntOffset.VisibilityThreshold), fadeOutSpec = Muelles.efectoRapido())
                            .entrada(5 + i, recien),
                    )
                }
            }
        }
    }
}

/** Una de las tres puertas de Hoy: icono, nombre y un dato vivo. */
@Composable
private fun Puerta(icono: ImageVector, nombre: String, dato: String, modifier: Modifier = Modifier, alPulsar: () -> Unit) {
    Column(
        modifier
            .height(104.dp)
            .pulsable(Sonido.Abrir, Haptica.Toque, escala = 0.95f, etiqueta = nombre, alPulsar = alPulsar)
            .panel(radio = 24.dp)
            .padding(14.dp),
    ) {
        Icono(icono, Colores.Egeo, tam = 22.dp)
        Spacer(Modifier.weight(1f))
        BasicText(nombre, style = fuerte(15.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.fillMaxWidth()) {
            TextoQueCambia(dato, texto(12.sp, Colores.Gris))
        }
    }
}

