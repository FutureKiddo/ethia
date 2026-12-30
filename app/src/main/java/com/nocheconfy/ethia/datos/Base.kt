package com.nocheconfy.ethia.datos

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.nocheconfy.ethia.logica.Habito
import com.nocheconfy.ethia.logica.Libro
import com.nocheconfy.ethia.logica.Registro
import com.nocheconfy.ethia.logica.Sincro
import org.json.JSONObject
import java.time.LocalDate

/**
 * La base (ethia.db; en el puente, la kosmia.db de siempre): los hábitos (cada uno en JSON, así añadir
 * campos no pide migraciones) y los registros de cada día en columnas (son muchos y se consultan por fecha).
 */
class Base private constructor(ctx: Context, nombre: String) : SQLiteOpenHelper(ctx, nombre, null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE habitos (id TEXT PRIMARY KEY, json TEXT NOT NULL, actualizado INTEGER NOT NULL)")
        db.execSQL(
            "CREATE TABLE registros (habito TEXT NOT NULL, fecha TEXT NOT NULL, valor INTEGER NOT NULL, nota TEXT NOT NULL DEFAULT '', " +
                "actualizado INTEGER NOT NULL, dispositivo TEXT NOT NULL DEFAULT '', PRIMARY KEY (habito, fecha))"
        )
        db.execSQL("CREATE INDEX registros_fecha ON registros (fecha)")
    }

    override fun onUpgrade(db: SQLiteDatabase, antes: Int, ahora: Int) {}

    fun libro(): Libro {
        val db = readableDatabase
        val habitos = ArrayList<Habito>()
        db.rawQuery("SELECT json FROM habitos", null).use { c ->
            while (c.moveToNext()) runCatching { habitos += Sincro.habito(JSONObject(c.getString(0))) }
        }
        val registros = ArrayList<Registro>()
        db.rawQuery("SELECT habito, fecha, valor, nota, actualizado, dispositivo FROM registros", null).use { c ->
            while (c.moveToNext()) runCatching {
                registros += Registro(c.getString(0), LocalDate.parse(c.getString(1)), c.getInt(2), c.getString(3), c.getLong(4), c.getString(5))
            }
        }
        return Libro(habitos, registros)
    }

    fun guardar(h: Habito) {
        writableDatabase.insertWithOnConflict("habitos", null, ContentValues().apply {
            put("id", h.id); put("json", Sincro.habito(h).toString()); put("actualizado", h.actualizado)
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun guardar(r: Registro) {
        writableDatabase.insertWithOnConflict("registros", null, valores(r), SQLiteDatabase.CONFLICT_REPLACE)
    }

    /** Deja la base igual que [libro] (tras juntar con otro aparato o importar). */
    fun reemplazar(libro: Libro) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("habitos", null, null)
            db.delete("registros", null, null)
            for (h in libro.habitos) db.insert("habitos", null, ContentValues().apply {
                put("id", h.id); put("json", Sincro.habito(h).toString()); put("actualizado", h.actualizado)
            })
            for (r in libro.registros) db.insertWithOnConflict("registros", null, valores(r), SQLiteDatabase.CONFLICT_REPLACE)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun valores(r: Registro) = ContentValues().apply {
        put("habito", r.habito); put("fecha", r.fecha.toString()); put("valor", r.valor)
        put("nota", r.nota); put("actualizado", r.actualizado); put("dispositivo", r.dispositivo)
    }

    companion object {
        @Volatile private var unica: Base? = null
        fun de(ctx: Context): Base = unica ?: synchronized(this) { unica ?: Base(ctx.applicationContext, Almacenes.BASE).also { unica = it } }

        /** Cierra la de siempre: la próxima vez se abre de nuevo (las pruebas, que cambian de app entre una y otra). */
        fun olvidar() = synchronized(this) { unica?.close(); unica = null }

        /** Otra base con su nombre, fuera de la de siempre (las pruebas de la mudanza). Ciérrala al acabar. */
        fun aparte(ctx: Context, nombre: String): Base = Base(ctx.applicationContext, nombre)
    }
}
