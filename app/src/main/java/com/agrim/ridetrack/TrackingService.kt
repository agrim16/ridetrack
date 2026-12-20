package com.agrim.ridetrack

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.*
import java.util.concurrent.atomic.AtomicBoolean

class TrackingService : Service() {
    private lateinit var fused: FusedLocationProviderClient
    private lateinit var callback: LocationCallback
    private var last: Location? = null
    private var distance = 0.0
    private var startedAt = 0L
    private var rideId = -1L
    private val stopping = AtomicBoolean(false)

    override fun onCreate() {
        super.onCreate()
        fused = LocationServices.getFusedLocationProviderClient(this)
        createChannel()
        callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.locations.forEach { location ->
                    val previous = last
                    if (previous != null) {
                        val segment = previous.distanceTo(location).toDouble()
                        if (segment in 1.0..250.0) distance += segment
                    }
                    last = location
                    RideStore.addPoint(this@TrackingService, rideId, location.latitude, location.longitude, location.time)
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                        .putFloat("distance", distance.toFloat())
                        .putFloat("speed", if (location.hasSpeed()) location.speed * 3.6f else 0f)
                        .putLong("elapsed", (System.currentTimeMillis() - startedAt) / 1000L)
                        .putFloat("lat", location.latitude.toFloat())
                        .putFloat("lon", location.longitude.toFloat())
                        .apply()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopRide()
            ACTION_START -> startRide()
        }
        return START_NOT_STICKY
    }

    private fun startRide() {
        if (rideId != -1L) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            stopSelf()
            return
        }
        startedAt = System.currentTimeMillis()
        distance = 0.0
        last = null
        rideId = RideStore.startRide(this, startedAt)
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean("tracking", true).putLong("activeRideId", rideId).putFloat("distance", 0f).putFloat("speed", 0f).putLong("elapsed", 0L).apply()
        startForeground(NOTIFICATION_ID, notification("Recording your cycling route"))
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
            .setMinUpdateIntervalMillis(750L)
            .setWaitForAccurateLocation(false)
            .build()
        try {
            fused.requestLocationUpdates(request, callback, mainLooper)
        } catch (_: SecurityException) {
            stopRide()
        }
    }

    private fun stopRide() {
        if (!stopping.compareAndSet(false, true)) return
        try { fused.removeLocationUpdates(callback) } catch (_: Exception) {}
        if (rideId != -1L) RideStore.finishRide(this, rideId, System.currentTimeMillis(), distance, (System.currentTimeMillis() - startedAt) / 1000L)
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean("tracking", false).remove("activeRideId").apply()
        rideId = -1L
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "Ride recording", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun notification(message: String): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("RideTrack is recording")
            .setContentText(message)
            .setOngoing(true)
            .build()

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.agrim.ridetrack.START"
        const val ACTION_STOP = "com.agrim.ridetrack.STOP"
        const val CHANNEL_ID = "ridetrack_recording"
        const val NOTIFICATION_ID = 42
        const val PREFS = "ridetrack_live"
    }
}
