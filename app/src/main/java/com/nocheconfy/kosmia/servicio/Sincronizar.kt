package com.nocheconfy.kosmia.servicio

import android.content.Context
import android.os.Build
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.nocheconfy.kosmia.datos.Kosmia
import com.nocheconfy.kosmia.eco.Eco
import com.nocheconfy.kosmia.eco.ErrorEco
import com.nocheconfy.kosmia.logica.EventoEco
import com.nocheconfy.kosmia.logica.EventosEco
import com.nocheconfy.kosmia.logica.Sincro
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * Una vuelta con la casa:
 * 1. «aquí sigo» y lo que esperaba en la cola;
 * 2. los eventos para Kosmia (hábito hecho desde Nemeus, Elysium…) → se aplican y se cierran;
 * 3. junta lo de tus otras Kosmia (kosmia.libro.<aparato>);
 * 4. publica kosmia.habitos y su propio kosmia.libro.<aparato>.
 */
class Sincronizar(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val eco = Eco.de(applicationContext)
        if (!eco.conectado) return Result.success()
        val k = Kosmia.de(applicationContext)
        return try {
            if (!eco.hola()) return Result.success()
            eco.vaciarCola()

            // eventos
            var ultimo = k.ultimoEvento
            for (e in eco.eventos(ultimo)) {
                val resultado = k.aplicar(EventoEco(e.id, e.tipo, e.datos, e.para))
                if (resultado != null && e.para == Eco.TIPO) runCatching { eco.hecho(e.id, resultado) }
                ultimo = maxOf(ultimo, e.id)
                k.ultimoEvento = ultimo
            }

            // las otras Kosmia
            val mia = CLAVE_LIBRO + limpio(k.dispositivo)
            for ((clave, datos) in eco.estados(CLAVE_LIBRO)) {
                if (clave == mia) continue
                runCatching { k.juntar(Sincro.deJson(datos), empujar = false) }
            }

            // publicar
            val libro = k.libro.value
            val hoy = LocalDate.now()
            eco.publicar("kosmia.habitos", EventosEco.estado(libro, hoy, Build.MODEL, Instant.now().toString()))
            eco.publicar(mia, recortado(libro, hoy))
            Result.success()
        } catch (_: ErrorEco) {
            Result.retry()
        }
    }

    /** Lo que se comparte con tus otras Kosmia: todos los hábitos y los registros de los últimos 120 días (cabe en 128 KB). */
    private fun recortado(libro: com.nocheconfy.kosmia.logica.Libro, hoy: LocalDate): JSONObject {
        val desde = hoy.minusDays(120)
        var j = Sincro.aJson(libro.copy(registros = libro.registros.filter { !it.fecha.isBefore(desde) }))
        // por si acaso: si se pasa de tamaño, menos días
        var dias = 120L
        while (j.toString().length > 120_000 && dias > 14) {
            dias /= 2
            val d = hoy.minusDays(dias)
            j = Sincro.aJson(libro.copy(registros = libro.registros.filter { !it.fecha.isBefore(d) }))
        }
        return j
    }

    companion object {
        const val CLAVE_LIBRO = "kosmia.libro."
        private val red = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        private fun limpio(s: String) = s.lowercase().replace(Regex("[^a-z0-9]"), "").take(40).ifEmpty { "kosmia" }

        /** Tras un cambio: en unos segundos (si llegan varios cambios seguidos, solo una vuelta). */
        fun pronto(ctx: Context) {
            WorkManager.getInstance(ctx).enqueueUniqueWork(
                "kosmia-pronto", ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<Sincronizar>().setConstraints(red).setInitialDelay(8, TimeUnit.SECONDS).build(),
            )
        }

        /** Cada hora, aunque no abras la app (para recoger lo que marques desde Nemeus o Elysium). */
        fun cadaRato(ctx: Context) {
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
                "kosmia-rato", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<Sincronizar>(1, TimeUnit.HOURS).setConstraints(red).build(),
            )
        }

        fun ahora(ctx: Context) {
            WorkManager.getInstance(ctx).enqueueUniqueWork(
                "kosmia-ahora", ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<Sincronizar>().setConstraints(red).build(),
            )
        }
    }
}
