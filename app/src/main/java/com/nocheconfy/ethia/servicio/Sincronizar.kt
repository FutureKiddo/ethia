package com.nocheconfy.ethia.servicio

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
import com.nocheconfy.ethia.datos.Ethia
import com.nocheconfy.ethia.eco.Eco
import com.nocheconfy.ethia.eco.ErrorEco
import com.nocheconfy.ethia.eco.de
import com.nocheconfy.ethia.logica.EventoEco
import com.nocheconfy.ethia.logica.EventosEco
import com.nocheconfy.ethia.logica.Sincro
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * Una vuelta con la casa:
 * 1. «aquí sigo» y lo que esperaba en la cola;
 * 2. los eventos para Ethia (hábito hecho desde Nemeus, Elysium…) → se aplican y se cierran;
 * 3. junta lo de tus otras Ethia (kosmia.libro.<aparato>);
 * 4. publica kosmia.habitos y su propio kosmia.libro.<aparato>.
 */
class Sincronizar(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val eco = Eco.de(applicationContext)
        if (!eco.conectado) return Result.success()
        val k = Ethia.de(applicationContext)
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

            // las otras Ethia
            val mia = Sincro.claveLibro(k.dispositivo)
            for ((clave, datos) in eco.estados(Sincro.CLAVE_LIBRO)) {
                if (clave == mia) continue
                runCatching { k.juntar(Sincro.deJson(datos), empujar = false) }
            }

            // publicar
            val libro = k.libro.value
            val hoy = LocalDate.now()
            eco.publicar("kosmia.habitos", EventosEco.estado(libro, hoy, Build.MODEL, Instant.now().toString()))
            eco.publicar(mia, Sincro.recortado(libro, hoy))
            Result.success()
        } catch (_: ErrorEco) {
            Result.retry()
        }
    }

    companion object {
        private val red = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        /** Tras un cambio: en unos segundos (si llegan varios cambios seguidos, solo una vuelta). */
        fun pronto(ctx: Context) {
            WorkManager.getInstance(ctx).enqueueUniqueWork(
                "ethia-pronto", ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<Sincronizar>().setConstraints(red).setInitialDelay(8, TimeUnit.SECONDS).build(),
            )
        }

        /** Cada hora, aunque no abras la app (para recoger lo que marques desde Nemeus o Elysium). */
        fun cadaRato(ctx: Context) {
            olvidarLasDeKosmia(ctx)
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
                "ethia-rato", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<Sincronizar>(1, TimeUnit.HOURS).setConstraints(red).build(),
            )
        }

        /**
         * Las de la Kosmia 0.3.1 y antes («kosmia-…») apuntan a com.nocheconfy.kosmia.servicio.Sincronizar, que ya
         * no existe (el código es com.nocheconfy.ethia): en el puente se quitan para que no fallen cada hora. En
         * Ethia no hay ninguna y no hace nada.
         */
        private fun olvidarLasDeKosmia(ctx: Context) {
            val wm = WorkManager.getInstance(ctx)
            for (n in listOf("kosmia-pronto", "kosmia-rato", "kosmia-ahora")) wm.cancelUniqueWork(n)
        }

        fun ahora(ctx: Context) {
            WorkManager.getInstance(ctx).enqueueUniqueWork(
                "ethia-ahora", ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<Sincronizar>().setConstraints(red).build(),
            )
        }
    }
}
