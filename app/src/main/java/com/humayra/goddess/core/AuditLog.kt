package com.humayra.goddess.core

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.security.MessageDigest

class AuditLog(ctx: Context) :
    SQLiteOpenHelper(ctx.applicationContext, "audit.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE log(id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "ts INTEGER,tool TEXT,args TEXT,risk INTEGER,confirmed INTEGER," +
            "result TEXT,undo TEXT,prev TEXT,hash TEXT,reverted INTEGER DEFAULT 0)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, o: Int, n: Int) {}

    private fun lastHash(db: SQLiteDatabase): String =
        db.rawQuery("SELECT hash FROM log ORDER BY id DESC LIMIT 1", null).use {
            if (it.moveToFirst()) it.getString(0) else "GENESIS"
        }

    fun write(tool: String, args: String, risk: Risk,
              confirmed: Boolean, result: String, undo: String? = null): Long {
        val db = writableDatabase
        val prev = lastHash(db)
        val ts = System.currentTimeMillis()
        val h = sha("$prev|$ts|$tool|$args|$risk|$confirmed|$result")
        val cv = ContentValues().apply {
            put("ts", ts); put("tool", tool); put("args", Redactor.clean(args))
            put("risk", risk.level); put("confirmed", if (confirmed) 1 else 0)
            put("result", Redactor.clean(result)); put("undo", undo)
            put("prev", prev); put("hash", h)
        }
        return db.insert("log", null, cv)
    }

    fun verifyChain(): Boolean {
        var prev = "GENESIS"
        readableDatabase.rawQuery("SELECT prev,hash FROM log ORDER BY id", null).use {
            while (it.moveToNext()) {
                if (it.getString(0) != prev) return false
                prev = it.getString(1)
            }
        }
        return true
    }

    private fun sha(s: String) = MessageDigest.getInstance("SHA-256")
        .digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
}
