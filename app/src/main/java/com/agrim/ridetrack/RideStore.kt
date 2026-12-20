package com.agrim.ridetrack

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class RideSummary(val id: Long, val started: Long, val ended: Long, val distance: Double, val duration: Long)
data class RidePoint(val lat: Double, val lon: Double, val time: Long)

object RideStore {
    private class Db(context: Context) : SQLiteOpenHelper(context, "ridetrack.db", null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("CREATE TABLE rides(id INTEGER PRIMARY KEY AUTOINCREMENT, started INTEGER NOT NULL, ended INTEGER NOT NULL DEFAULT 0, distance REAL NOT NULL DEFAULT 0, duration INTEGER NOT NULL DEFAULT 0)")
            db.execSQL("CREATE TABLE points(id INTEGER PRIMARY KEY AUTOINCREMENT, ride_id INTEGER NOT NULL, lat REAL NOT NULL, lon REAL NOT NULL, time INTEGER NOT NULL)")
        }
        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
    }
    private fun db(context: Context) = Db(context).writableDatabase

    fun startRide(context: Context, started: Long): Long {
        val values = ContentValues().apply { put("started", started) }
        return db(context).insert("rides", null, values)
    }

    fun addPoint(context: Context, rideId: Long, lat: Double, lon: Double, time: Long) {
        if (rideId < 0) return
        val values = ContentValues().apply {
            put("ride_id", rideId); put("lat", lat); put("lon", lon); put("time", time)
        }
        db(context).insert("points", null, values)
    }

    fun finishRide(context: Context, rideId: Long, ended: Long, distance: Double, duration: Long) {
        if (rideId < 0) return
        val values = ContentValues().apply {
            put("ended", ended); put("distance", distance); put("duration", duration)
        }
        db(context).update("rides", values, "id=?", arrayOf(rideId.toString()))
    }

    fun rides(context: Context): List<RideSummary> {
        val result = mutableListOf<RideSummary>()
        db(context).rawQuery("SELECT id,started,ended,distance,duration FROM rides WHERE ended > 0 ORDER BY started DESC", null).use { c ->
            while (c.moveToNext()) result += RideSummary(c.getLong(0), c.getLong(1), c.getLong(2), c.getDouble(3), c.getLong(4))
        }
        return result
    }

    fun points(context: Context, rideId: Long): List<RidePoint> {
        val result = mutableListOf<RidePoint>()
        db(context).rawQuery("SELECT lat,lon,time FROM points WHERE ride_id=? ORDER BY time ASC", arrayOf(rideId.toString())).use { c ->
            while (c.moveToNext()) result += RidePoint(c.getDouble(0), c.getDouble(1), c.getLong(2))
        }
        return result
    }
}
