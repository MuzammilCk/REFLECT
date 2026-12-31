package com.reflect.home

import android.content.Context
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Revision(val number: Long, val book: Book)

// Calls are serialized on the application worker. Split rows below the Android cursor window limit.
class Store(context:Context) : SQLiteOpenHelper(context, "arc.db", null, 1,
    DatabaseErrorHandler { /* Preserve corrupt state for recovery. Never delete and reseed. */ }) {
    override fun onCreate(db:SQLiteDatabase) {
        db.execSQL("CREATE TABLE configuration (part INTEGER PRIMARY KEY, revision INTEGER NOT NULL, bytes BLOB NOT NULL)")
        write(db, Revision(0,Book()))
    }

    override fun onUpgrade(db:SQLiteDatabase,oldVersion:Int,newVersion:Int) = error("Unsupported schema")

    private fun write(db:SQLiteDatabase, state:Revision) {
        val bytes = Codec.encode(state.book)
        db.delete("configuration",null,null)
        val block = 128 * 1024
        for (start in bytes.indices step block) {
            db.execSQL("INSERT INTO configuration VALUES (?,?,?)",arrayOf(
                start/block, state.number, bytes.copyOfRange(start,minOf(bytes.size,start+block))
            ))
        }
    }

    fun load(): Revision {
        val data = java.io.ByteArrayOutputStream()
        var rev = -1L
        readableDatabase.rawQuery("SELECT part,revision,bytes FROM configuration ORDER BY part",null).use {
            while (it.moveToNext()) {
                check(it.getInt(0) == it.position && it.position <= 64)
                if (it.position == 0) rev = it.getLong(1)
                check(rev >= 0 && it.getLong(1) == rev)
                data.write(it.getBlob(2))
            }
        }
        return Revision(rev,Codec.decode(data.toByteArray()))
    }

    fun commit(before:Revision,book:Book):Revision {
        val db = writableDatabase
        val next = Revision(before.number+1,book)
        db.beginTransaction()
        try {
            check(load() == before)
            write(db,next)
            check(load() == next)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return next
    }
}
