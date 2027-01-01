package com.reflect.home

import android.content.Context
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Revision(val number: Long, val book: Book) {
    // Keep the exact disk image for compare-and-set. Only expose STROKE to the UI,
    // including when the v1 payload has no room for another layout.
    val home = if (book.active == Space.CURRENT) book.startStroke() else book
    val pendingRetirement get() = home !== book
}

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

    // No grant cleanup, shortcut reconciliation or widget work while transitioning.
    // On failure, re-read rather than guessing which side of COMMIT survived.
    fun openHome(onStable:(Book)->Unit):Revision {
        val before = load()
        if (!before.pendingRetirement) {
            onStable(before.book)
            return before
        }
        return try {
            commit(before,before.home)
        } catch (_:Exception) {
            load()
        }
    }

    fun commit(before:Revision,book:Book):Revision {
        check(book.active != Space.CURRENT)
        // Only explicit global object deletion may vacate an archived seat.
        val archive = before.book.layouts[Space.CURRENT]
        check(book.layouts[Space.CURRENT] == archive?.copy(
            seats = archive.seats.map { id -> id?.takeIf { it in book.items } }
        ))
        check(before.number < Long.MAX_VALUE)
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
