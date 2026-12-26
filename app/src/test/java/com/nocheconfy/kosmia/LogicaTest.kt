package com.nocheconfy.kosmia

import com.nocheconfy.kosmia.logica.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class LogicaTest {
    // un lunes
    private val hoy = LocalDate.of(2026, 12, 21)

    private fun h(id: String, vararg cambios: (Habito) -> Habito): Habito {
        var x = Habito(id = id, nombre = id, inicio = hoy.minusDays(60), actualizado = 1)
        for (c in cambios) x = c(x)
        return x
    }

    private fun hechos(habito: String, vararg dias: LocalDate, valor: Int = 1) = dias.map { Registro(habito, it, valor, actualizado = 1) }

    // ------------------------------------------------------------ hábitos y días

    @Test fun cumpleSegunTipo() {
        assertTrue(h("a").cumple(1))
        assertFalse(h("a").cumple(0))
        val agua = h("agua", { it.copy(tipo = Habito.Tipo.CANTIDAD, meta = 8) })
        assertFalse(agua.cumple(7)); assertTrue(agua.cumple(8))
        assertEquals(0.5f, agua.progreso(4), 1e-6f)
        val fumar = h("fumar", { it.copy(tipo = Habito.Tipo.DEJAR) })
        assertTrue(fumar.cumple(0)); assertFalse(fumar.cumple(1))
    }

    @Test fun frecuencias() {
        val lxv = Frecuencia.Dias(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY))
        assertTrue(lxv.toca(hoy, hoy)); assertFalse(lxv.toca(hoy.plusDays(1), hoy))
        assertEquals("L X V", lxv.texto)
        val cada3 = Frecuencia.CadaNDias(3)
        assertTrue(cada3.toca(hoy.plusDays(6), hoy)); assertFalse(cada3.toca(hoy.plusDays(4), hoy))
        assertEquals("Entre semana", Frecuencia.Dias(DayOfWeek.entries.take(5).toSet()).texto)
    }

    @Test fun diaYAnillo() {
        val a = h("a")
        val b = h("agua", { it.copy(tipo = Habito.Tipo.CANTIDAD, meta = 4) })
        val martes = h("m", { it.copy(frecuencia = Frecuencia.Dias(setOf(DayOfWeek.TUESDAY))) })
        val libro = Libro(listOf(a, b, martes), hechos("a", hoy) + hechos("agua", hoy, valor = 2))
        val dia = Progreso.dia(libro, hoy)
        assertEquals(2, dia.total) // el de los martes no toca
        assertEquals(1, dia.hechos)
        assertEquals(0.75f, dia.anillo, 1e-6f)
    }

    @Test fun flexibleSaleHastaCumplirLaSemana() {
        val gym = h("gym", { it.copy(frecuencia = Frecuencia.VecesSemana(2)) })
        // lunes 21 y martes 22 hechos → el miércoles ya no sale
        val libro = Libro(listOf(gym), hechos("gym", hoy, hoy.plusDays(1)))
        assertEquals(2 to 2, Progreso.periodo(libro, gym, hoy.plusDays(2)))
        assertEquals(0, Progreso.dia(libro, hoy.plusDays(2)).total)
        // el lunes siguiente vuelve
        assertEquals(1, Progreso.dia(libro, hoy.plusDays(7)).total)
    }

    @Test fun marcarYSumar() {
        val a = h("a")
        val agua = h("agua", { it.copy(tipo = Habito.Tipo.CANTIDAD, meta = 8) })
        val vacio = Libro(listOf(a, agua), emptyList())
        assertEquals(1, Progreso.marcar(vacio, a, hoy).valor)
        val conUno = Libro(listOf(a, agua), hechos("a", hoy))
        assertEquals(0, Progreso.marcar(conUno, a, hoy).valor) // desmarcar
        val conAgua = Libro(listOf(a, agua), hechos("agua", hoy, valor = 3))
        assertEquals(5, Progreso.marcar(conAgua, agua, hoy, 2).valor)
        assertEquals(0, Progreso.marcar(conAgua, agua, hoy, -10).valor)
    }

    // ------------------------------------------------------------ rachas

    @Test fun rachaNoSeRompePorHoyNiPorUnComodin() {
        val a = h("a", { it.copy(comodines = 1) })
        // hecho de jueves 10 a domingo 20 menos el martes 15 (comodín de esa semana); hoy (lunes 21) aún no
        val dias = (11..20).map { LocalDate.of(2026, 12, it) }.filter { it.dayOfMonth != 15 }
        val libro = Libro(listOf(a), hechos("a", *dias.toTypedArray()))
        assertEquals(9, Rachas.actual(libro, a, hoy))
        // sin comodines se corta en el martes
        val sin = a.copy(comodines = 0)
        assertEquals(5, Rachas.actual(Libro(listOf(sin), libro.registros), sin, hoy))
    }

    @Test fun rachaSoloCuentaDiasQueTocan() {
        val lxv = h("l", { it.copy(frecuencia = Frecuencia.Dias(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)), comodines = 0) })
        val libro = Libro(listOf(lxv), hechos("l", hoy, hoy.minusDays(3), hoy.minusDays(5), hoy.minusDays(7)))
        assertEquals(4, Rachas.actual(libro, lxv, hoy))
    }

    @Test fun diasSinYMejorRacha() {
        val fumar = h("f", { it.copy(tipo = Habito.Tipo.DEJAR, inicio = hoy.minusDays(30)) })
        val libro = Libro(listOf(fumar), hechos("f", hoy.minusDays(10)))
        assertEquals(10, Rachas.actual(libro, fumar, hoy)) // del 12 al 21
        assertEquals(20, Rachas.mejor(libro, fumar, hoy)) // del inicio a la recaída
    }

    @Test fun rachaDeSemanas() {
        val gym = h("g", { it.copy(frecuencia = Frecuencia.VecesSemana(2)) })
        val libro = Libro(listOf(gym), hechos("g", hoy.minusDays(7), hoy.minusDays(6), hoy.minusDays(14), hoy.minusDays(12)))
        // esta semana aún no, pero las dos anteriores sí
        assertEquals(2, Rachas.actual(libro, gym, hoy))
    }

    // ------------------------------------------------------------ estadísticas y avisos

    @Test fun cumplimientoYAno() {
        val a = h("a", { it.copy(inicio = hoy.minusDays(9)) })
        val libro = Libro(listOf(a), hechos("a", *(0..4).map { hoy.minusDays(it.toLong()) }.toTypedArray()))
        assertEquals(0.5f, Estadisticas.cumplimiento(libro, a, hoy.minusDays(9), hoy), 1e-6f)
        val ano = Estadisticas.ano(libro, 2026, hoy)
        assertEquals(365, ano.size)
        assertEquals(1f, ano[hoy]!!, 1e-6f)
        assertEquals(-1f, ano[hoy.plusDays(1)]!!, 1e-6f)
    }

    @Test fun siguienteAvisoSeSaltaLosHechos() {
        val a = h("a", { it.copy(recordatorios = listOf(LocalTime.of(9, 0))) })
        val b = h("b", { it.copy(recordatorios = listOf(LocalTime.of(20, 0))) })
        val libro = Libro(listOf(a, b), hechos("b", hoy))
        val (cuando, cual) = Recordatorios.siguiente(libro, hoy.atTime(8, 0))!!
        assertEquals(hoy.atTime(9, 0), cuando); assertEquals("a", cual.id)
        // pasadas las 9: b ya está hecho hoy → el de mañana a las 9
        val (c2, h2) = Recordatorios.siguiente(libro, hoy.atTime(10, 0))!!
        assertEquals(LocalDateTime.of(hoy.plusDays(1), LocalTime.of(9, 0)), c2); assertEquals("a", h2.id)
    }

    @Test fun pendientesAEseMinuto() {
        val a = h("a", { it.copy(recordatorios = listOf(LocalTime.of(9, 0))) })
        val b = h("b", { it.copy(recordatorios = listOf(LocalTime.of(9, 0))) })
        val c = h("c", { it.copy(recordatorios = listOf(LocalTime.of(10, 0))) })
        val libro = Libro(listOf(a, b, c), hechos("b", hoy))
        assertEquals(listOf("a"), Recordatorios.pendientesA(libro, hoy.atTime(9, 0)).map { it.id })
    }

    // ------------------------------------------------------------ texto natural

    @Test fun textoLeerMinutosYDias() {
        val x = TextoNatural.leer("Leer 20 min L X V", hoy, "x").habito
        assertEquals("Leer", x.nombre)
        assertEquals(Habito.Tipo.TIEMPO, x.tipo); assertEquals(20, x.meta)
        assertEquals(Frecuencia.Dias(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)), x.frecuencia)
        assertEquals("leer", x.icono)
    }

    @Test fun textoGymVecesPorSemana() {
        val x = TextoNatural.leer("Gym 4 veces por semana", hoy, "x").habito
        assertEquals("Gym", x.nombre); assertEquals(Frecuencia.VecesSemana(4), x.frecuencia)
        assertEquals(Habito.Tipo.SI_NO, x.tipo); assertEquals("gimnasio", x.icono)
    }

    @Test fun textoCantidadConHora() {
        val x = TextoNatural.leer("Beber 8 vasos de agua a las 10", hoy, "x").habito
        assertEquals("Beber agua", x.nombre)
        assertEquals(Habito.Tipo.CANTIDAD, x.tipo); assertEquals(8, x.meta); assertEquals("vasos", x.unidad)
        assertEquals(listOf(LocalTime.of(10, 0)), x.recordatorios)
        assertEquals(Habito.Momento.MANANA, x.momento); assertEquals("agua", x.icono)
    }

    @Test fun textoMomentoHoraYTiempo() {
        val x = TextoNatural.leer("Meditar 10 min por la mañana a las 7:30", hoy, "x").habito
        assertEquals("Meditar", x.nombre); assertEquals(10, x.meta); assertEquals(Habito.Tipo.TIEMPO, x.tipo)
        assertEquals(listOf(LocalTime.of(7, 30)), x.recordatorios); assertEquals(Habito.Momento.MANANA, x.momento)
    }

    @Test fun textoHoraConHNoEsDuracion() {
        val x = TextoNatural.leer("Estudiar a las 17h entre semana", hoy, "x").habito
        assertEquals(Habito.Tipo.SI_NO, x.tipo)
        assertEquals(listOf(LocalTime.of(17, 0)), x.recordatorios)
        assertEquals(Frecuencia.Dias(DayOfWeek.entries.take(5).toSet()), x.frecuencia)
        assertEquals("Estudiar", x.nombre)
    }

    @Test fun textoDejarYReto() {
        val x = TextoNatural.leer("Sin azúcar durante 30 días", hoy, "x").habito
        assertEquals(Habito.Tipo.DEJAR, x.tipo); assertEquals("Sin azúcar", x.nombre)
        assertEquals(hoy.plusDays(29), x.fin); assertEquals("comer", x.icono)
        val y = TextoNatural.leer("Dejar de fumar", hoy, "y").habito
        assertEquals(Habito.Tipo.DEJAR, y.tipo); assertEquals("Dejar de fumar", y.nombre)
    }

    @Test fun textoCadaNDiasYNombresDeDia() {
        assertEquals(Frecuencia.CadaNDias(2), TextoNatural.leer("Correr cada 2 días", hoy, "x").habito.frecuencia)
        val y = TextoNatural.leer("Guitarra los martes y jueves", hoy, "y").habito
        assertEquals(Frecuencia.Dias(setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY)), y.frecuencia)
        assertEquals("Guitarra", y.nombre); assertEquals("musica", y.icono)
        // «vitamina D» no es «los domingos»
        val z = TextoNatural.leer("Tomar vitamina D", hoy, "z").habito
        assertEquals(Frecuencia.Diario, z.frecuencia); assertEquals("Tomar vitamina D", z.nombre); assertEquals("medicina", z.icono)
    }

    @Test fun textoHoras() {
        val x = TextoNatural.leer("Inglés una hora por la tarde", hoy, "x").habito
        assertEquals(60, x.meta); assertEquals(Habito.Momento.TARDE, x.momento); assertEquals("idiomas", x.icono)
        assertEquals("Inglés", x.nombre)
    }

    // ------------------------------------------------------------ sincronización

    @Test fun fusionarGanaElMasNuevo() {
        val viejo = h("a").copy(nombre = "Leer", actualizado = 10, dispositivo = "movil")
        val nuevo = h("a").copy(nombre = "Leer 20 min", actualizado = 20, dispositivo = "tablet")
        val r1 = Registro("a", hoy, 1, actualizado = 5, dispositivo = "movil")
        val r2 = Registro("a", hoy, 0, actualizado = 6, dispositivo = "tablet")
        val a = Libro(listOf(viejo), listOf(r1))
        val b = Libro(listOf(nuevo), listOf(r2))
        val m1 = Sincro.fusionar(a, b)
        val m2 = Sincro.fusionar(b, a)
        assertEquals("Leer 20 min", m1.habito("a")!!.nombre)
        assertEquals(0, m1.valor("a", hoy))
        assertEquals(m1.habitos, m2.habitos); assertEquals(m1.registros, m2.registros)
    }

    @Test fun borradoNoResucita() {
        val vivo = h("a").copy(actualizado = 10)
        val lapida = vivo.copy(borrado = true, actualizado = 11)
        val m = Sincro.fusionar(Libro(listOf(vivo), hechos("a", hoy)), Libro(listOf(lapida), emptyList()))
        assertNull(m.habito("a")); assertTrue(m.activos.isEmpty()); assertTrue(m.registros.isEmpty())
        assertTrue(m.habitos.single().borrado)
    }

    @Test fun jsonIdaYVuelta() {
        val x = h("a", {
            it.copy(
                tipo = Habito.Tipo.CANTIDAD, meta = 8, unidad = "vasos", frecuencia = Frecuencia.VecesSemana(3),
                momento = Habito.Momento.NOCHE, recordatorios = listOf(LocalTime.of(21, 15)), motivo = "Por la piel",
                fin = hoy.plusDays(10), color = 0xFF88CCAA.toInt(),
            )
        })
        val libro = Libro(listOf(x, h("b", { it.copy(frecuencia = Frecuencia.CadaNDias(3)) })), hechos("a", hoy, valor = 5))
        val vuelta = Sincro.deJson(JSONObject(Sincro.aJson(libro).toString()))
        assertEquals(libro.habitos, vuelta.habitos)
        assertEquals(libro.registros, vuelta.registros)
    }

    @Test fun traerDeGlaux() {
        val j = JSONObject(
            """{"formato":"glaux.habitos","version":1,
            "habitos":[{"id":"g1","nombre":"Beber agua","icono":"agua","dias":[1,2,3,4,5,6,7],"hora":1110,"aviso":true,"orden":0},
                       {"id":"g2","nombre":"Gimnasio","icono":"gimnasio","dias":[1,3,5],"hora":null,"aviso":false,"orden":1}],
            "registros":[{"habito":"g1","fecha":"2026-12-20"},{"habito":"g2","fecha":"2026-12-19"},{"habito":"g1","fecha":"2026-12-20"},{"habito":"zz","fecha":"2026-12-20"}]}"""
        )
        val libro = Sincro.deGlaux(j, hoy, "glaux")
        assertEquals(2, libro.habitos.size)
        val agua = libro.habito("g1")!!
        assertEquals(Frecuencia.Diario, agua.frecuencia)
        assertEquals(listOf(LocalTime.of(18, 30)), agua.recordatorios)
        assertEquals(Frecuencia.Dias(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)), libro.habito("g2")!!.frecuencia)
        assertEquals(2, libro.registros.size) // sin duplicados ni hábitos que no existen
        assertEquals(LocalDate.of(2026, 12, 20), agua.inicio)
        // y vuelta a Glaux
        val g = Sincro.aGlaux(libro)
        assertEquals(1110, g.getJSONArray("habitos").getJSONObject(0).getInt("hora"))
        assertEquals(2, g.getJSONArray("registros").length())
    }

    // la lista «habitos» del resumen que publica Glaux (antes lucero.resumen, ahora glaux.resumen: la clave no entra aquí)
    @Test fun traerDelResumenDeGlaux() {
        val j = JSONObject("""{"habitos":[{"id":"x","nombre":"Leer","icono":"leer","dias":[1,2,3,4,5],"hora":"21:00","hechos":["2026-12-18","2026-12-19"]}]}""")
        val libro = Sincro.deGlaux(j, hoy, "glaux")
        assertEquals(listOf(LocalTime.of(21, 0)), libro.habito("x")!!.recordatorios)
        assertEquals(2, libro.registros.size)
        // «Importar» lo reconoce igual (sin formato y con la lista habitos), y dice que viene de Glaux
        assertTrue(Sincro.vieneDeGlaux(j))
        assertEquals(1, Sincro.deJson(j).habitos.size)
        // una copia de Kosmia no viene de Glaux
        assertFalse(Sincro.vieneDeGlaux(Sincro.aJson(libro)))
    }

    /** Una copia (o un archivo de partes) de Glaux firmada con [app], con las fechas como las guarda su base. */
    private fun copiaGlaux(app: String, zona: java.time.ZoneId): JSONObject {
        fun s(d: LocalDate) = d.atStartOfDay(zona).toEpochSecond()
        return JSONObject(
            """{"app":"$app","formato":1,"esquema":12,"tipo":"partes","partes":["habitos"],"tablas":{
            "habitos":[{"id":"g1","nombre":"Beber agua","icono":"agua","dias":"1,2,3,4,5,6,7","hora":1110,"aviso":1,"orden":0,"borrado":0,"actualizado_en":1766000000},
                       {"id":"g2","nombre":"Gimnasio","icono":"gimnasio","dias":"1,3,5","hora":null,"aviso":0,"orden":1,"borrado":0},
                       {"id":"g3","nombre":"Borrado","icono":"leer","dias":"1","hora":null,"aviso":0,"orden":2,"borrado":1}],
            "registros_habito":[{"id":"r-g1-2026-12-20","habito_id":"g1","fecha":${s(LocalDate.of(2026, 12, 20))},"borrado":0},
                                {"id":"r-g2-2026-12-19","habito_id":"g2","fecha":${s(LocalDate.of(2026, 12, 19))},"borrado":0},
                                {"id":"r-g2-2026-12-18","habito_id":"g2","fecha":${s(LocalDate.of(2026, 12, 18))},"borrado":1},
                                {"id":"r-g3-2026-12-20","habito_id":"g3","fecha":${s(LocalDate.of(2026, 12, 20))},"borrado":0}]}}"""
        )
    }

    @Test fun traerCopiaDeGlauxConElNombreViejoYElNuevo() {
        val madrid = java.time.ZoneId.of("Europe/Madrid")
        val vieja = Sincro.deCopiaGlaux(copiaGlaux("Lucero", madrid), hoy, "glaux", madrid)
        val nueva = Sincro.deCopiaGlaux(copiaGlaux("Glaux", madrid), hoy, "glaux", madrid)
        assertEquals(vieja, nueva)
        assertEquals(listOf("g1", "g2"), nueva.habitos.map { it.id }) // lo borrado no viene
        assertEquals(listOf(LocalTime.of(18, 30)), nueva.habito("g1")!!.recordatorios)
        assertTrue(nueva.habito("g2")!!.recordatorios.isEmpty())
        assertEquals(Frecuencia.Dias(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)), nueva.habito("g2")!!.frecuencia)
        // los días caen en su día (medianoche de allí), sin el desmarcado ni los del hábito borrado
        assertEquals(
            setOf("g1" to LocalDate.of(2026, 12, 20), "g2" to LocalDate.of(2026, 12, 19)),
            nueva.registros.map { it.habito to it.fecha }.toSet(),
        )
        // y deJson (lo que usa «Importar») la reconoce con las dos firmas
        assertTrue(Sincro.esCopiaDeGlaux(copiaGlaux("Lucero", madrid)))
        assertTrue(Sincro.esCopiaDeGlaux(copiaGlaux("Glaux", madrid)))
        assertEquals(2, Sincro.deJson(copiaGlaux("Lucero", madrid)).habitos.size)
        assertEquals(2, Sincro.deJson(copiaGlaux("Glaux", madrid)).habitos.size)
    }

    @Test fun unaCopiaDeOtraAppNoSeTrae() {
        val otra = JSONObject("""{"app":"Otra","formato":1,"tablas":{"habitos":[]}}""")
        assertFalse(Sincro.esCopiaDeGlaux(otra))
        assertThrows(IllegalArgumentException::class.java) { Sincro.deJson(otra) }
    }

    // ------------------------------------------------------------ eventos del ecosistema

    @Test fun eventoHechoPorIconoYNombre() {
        val agua = h("agua", { it.copy(nombre = "Beber agua", icono = "agua", tipo = Habito.Tipo.CANTIDAD, meta = 8) })
        val gym = h("gym", { it.copy(nombre = "Gimnasio", icono = "gimnasio") })
        val libro = Libro(listOf(agua, gym), hechos("agua", hoy, valor = 3))
        val e1 = EventosEco.aplicar(libro, EventoEco(1, "habito.hecho", JSONObject("""{"icono":"gimnasio"}""")), hoy, "k", 100)
        assertTrue(e1 is Efecto.Registrar); assertEquals("Gimnasio", e1.resultado)
        assertEquals(1, (e1 as Efecto.Registrar).registro.valor)
        // sumar 2 vasos, buscando sin tildes ni mayúsculas
        val e2 = EventosEco.aplicar(libro, EventoEco(2, "habito.hecho", JSONObject("""{"buscar":"AGUA","valor":2}""")), hoy, "k", 100)
        assertEquals(5, (e2 as Efecto.Registrar).registro.valor)
        // sin valor: llega a la meta
        val e3 = EventosEco.aplicar(libro, EventoEco(3, "habito.hecho", JSONObject("""{"id":"agua"}""")), hoy, "k", 100)
        assertEquals(8, (e3 as Efecto.Registrar).registro.valor)
        // otro día
        val e4 = EventosEco.aplicar(libro, EventoEco(4, "habito.hecho", JSONObject("""{"icono":"gimnasio","fecha":"2026-12-19"}""")), hoy, "k", 100)
        assertEquals(LocalDate.of(2026, 12, 19), (e4 as Efecto.Registrar).registro.fecha)
        val e5 = EventosEco.aplicar(libro, EventoEco(5, "habito.hecho", JSONObject("""{"buscar":"piano"}""")), hoy, "k", 100)
        assertEquals("error: no hay ningún hábito que se llame así", e5.resultado)
        assertEquals(Efecto.Ajeno, EventosEco.aplicar(libro, EventoEco(6, "tarea.nueva", JSONObject()), hoy, "k"))
    }

    @Test fun eventoDosVecesNoCambiaNada() {
        val gym = h("gym", { it.copy(icono = "gimnasio") })
        val libro = Libro(listOf(gym), hechos("gym", hoy))
        assertTrue(EventosEco.aplicar(libro, EventoEco(1, "habito.hecho", JSONObject("""{"icono":"gimnasio"}""")), hoy, "k") is Efecto.Igual)
    }

    @Test fun eventoNuevoPorTextoEsIdempotente() {
        val libro = Libro(emptyList(), emptyList())
        val e = EventoEco(42, "habito.nuevo", JSONObject("""{"texto":"Leer 20 min L X V"}"""))
        val c = EventosEco.aplicar(libro, e, hoy, "k", 7) as Efecto.Crear
        assertEquals("eco-42", c.habito.id); assertEquals(20, c.habito.meta)
        val otra = EventosEco.aplicar(Libro(listOf(c.habito), emptyList()), e, hoy, "k", 8)
        assertTrue(otra is Efecto.Igual)
    }

    @Test fun estadoPublicado() {
        val agua = h("agua", { it.copy(nombre = "Beber agua", icono = "agua", tipo = Habito.Tipo.CANTIDAD, meta = 8, recordatorios = listOf(LocalTime.of(18, 30))) })
        val leer = h("leer", { it.copy(frecuencia = Frecuencia.Dias(setOf(DayOfWeek.MONDAY))) })
        val libro = Libro(listOf(agua, leer), hechos("agua", hoy, hoy.minusDays(1), valor = 8) + hechos("leer", hoy.minusDays(100)))
        val j = EventosEco.estado(libro, hoy, "Galaxy A57", "2026-12-21T10:00:00Z")
        assertEquals(2, j.getInt("total")); assertEquals(1, j.getInt("hechos"))
        val a = j.getJSONArray("habitos").getJSONObject(0)
        assertEquals("18:30", a.getString("hora"))
        assertEquals(2, a.getJSONArray("hechos").length())
        assertEquals(2, a.getInt("racha"))
        assertEquals(1, j.getJSONArray("habitos").getJSONObject(1).getJSONArray("dias").length())
        // lo de hace 100 días no viaja
        assertEquals(0, j.getJSONArray("habitos").getJSONObject(1).getJSONArray("hechos").length())
        assertTrue(j.toString().length < 128 * 1024)
    }

    // ------------------------------------------------------------ widgets de Elysium Móvil

    @Test fun datosParaLosWidgetsDeElysium() {
        val leer = h("leer", { it.copy(nombre = "Leer", icono = "leer", orden = 0, comodines = 0) })
        val agua = h("agua", { it.copy(nombre = "Beber agua", icono = "agua", tipo = Habito.Tipo.CANTIDAD, meta = 8, unidad = "vasos", orden = 1) })
        val movil = h("movil", { it.copy(nombre = "Sin móvil", icono = "desconectar", tipo = Habito.Tipo.DEJAR, orden = 2) })
        val finde = h("finde", { it.copy(nombre = "Limpiar", icono = "ordenar", frecuencia = Frecuencia.Dias(setOf(DayOfWeek.SATURDAY)), orden = 3) })
        val viejo = h("viejo", { it.copy(archivado = true) })
        val libro = Libro(listOf(leer, agua, movil, finde, viejo), hechos("leer", hoy.minusDays(1), hoy) + hechos("agua", hoy, valor = 3))
        val d = ParaElysium.datos(libro, hoy)
        assertEquals("2026-12-21", d.getString("fecha"))
        val hs = d.getJSONArray("habitos")
        assertEquals(4, hs.length()) // el archivado no va
        fun de(id: String) = (0 until hs.length()).map { hs.getJSONObject(it) }.first { it.getString("id") == id }
        de("leer").let { assertTrue(it.getBoolean("tocaHoy")); assertTrue(it.getBoolean("hecho")); assertEquals(2, it.getInt("racha")); assertEquals(1, it.getInt("progreso")); assertEquals(1, it.getInt("objetivo")); assertEquals("leer", it.getString("icono")) }
        de("agua").let { assertFalse(it.getBoolean("hecho")); assertEquals(3, it.getInt("progreso")); assertEquals(8, it.getInt("objetivo")); assertEquals("cantidad", it.getString("tipo")) }
        de("movil").let { assertTrue(it.getBoolean("hecho")); assertEquals(1, it.getInt("progreso")); assertEquals("dejar", it.getString("tipo")) }
        assertFalse(de("finde").getBoolean("tocaHoy")) // los sábados, y hoy es lunes
        assertTrue(d.toString().length < 100_000)
    }

    @Test fun ordenesDeLosWidgetsDeElysium() {
        val leer = h("leer")
        val agua = h("agua", { it.copy(tipo = Habito.Tipo.CANTIDAD, meta = 8) })
        val estudiar = h("estudiar", { it.copy(tipo = Habito.Tipo.TIEMPO, meta = 60) })
        val movil = h("movil", { it.copy(tipo = Habito.Tipo.DEJAR) })
        val libro = Libro(listOf(leer, agua, estudiar, movil), hechos("agua", hoy, valor = 3) + hechos("estudiar", hoy, valor = 20) + hechos("movil", hoy, valor = 1))
        fun o(orden: String, id: String, l: Libro = libro) = ParaElysium.orden(l, orden, id, hoy, "elysium", 5)
        assertEquals(1, o(ParaElysium.HECHO, "leer")!!.valor)
        assertEquals(4, o(ParaElysium.HECHO, "agua")!!.valor)             // un vaso más
        assertEquals(2, o(ParaElysium.DESHACER, "agua")!!.valor)          // uno menos
        assertEquals(60, o(ParaElysium.HECHO, "estudiar")!!.valor)        // a la meta
        assertNull(o(ParaElysium.DESHACER, "estudiar"))                   // no estaba hecho: nada
        assertEquals(0, o(ParaElysium.HECHO, "movil")!!.valor)            // «hoy sin»: quita la recaída
        assertNull(o(ParaElysium.DESHACER, "movil"))                      // una recaída no se apunta desde un widget
        // ya hecho: hecho otra vez no cambia nada; deshacer lo quita
        val hecho = Libro(libro.habitos, libro.registros + hechos("leer", hoy))
        assertNull(o(ParaElysium.HECHO, "leer", hecho))
        assertEquals(0, o(ParaElysium.DESHACER, "leer", hecho)!!.valor)
        // lo desconocido no hace nada
        assertNull(o("borrar_todo", "leer"))
        assertNull(o(ParaElysium.HECHO, "no-existe"))
        assertNull(ParaElysium.orden(libro, null, null, hoy, "elysium"))
    }
}
