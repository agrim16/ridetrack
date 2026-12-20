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
import kotlin.math.max

class TrackingService : Service() {
    private lateinit var fused: FusedLocationProviderClient
    private lateinit var callback: LocationCallback
    private var lastAccepted: Location? = null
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
                result.locations.forEach(::acceptLocation)
            }
        }
    }

    private fun acceptLocation(location: Location) {
        if (!location.hasAccuracy() || location.accuracy > MAX_ACCURACY_METRES) return
        if (location.latitude !in -90.0..90.0 || location.longitude !in -180.0..180.0) return
        val previous = lastAccepted
        if (previous != null) {
            val elapsedMs = location.time - previous.time
            if (elapsedMs <= 0L) return
            val segment = previous.distanceTo(location).toDouble()
            val noiseFloor = max(MIN_MOVEMENT_METRES, ((previous.accuracy + location.accuracy) * 0.65f).toDouble())
            if (segment < noiseFloor) return
            if (segment > MAX_SEGMENT_METRES || segment / (elapsedMs / 1000.0) > MAX_PLAUSIBLE_SPEED_MPS) return
            distance += segment
        }
        lastAccepted = Location(location)
        RideStore.addPoint(this, rideId, location.latitude, location.longitude, location.time)
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putFloat("distance", distance.toFloat())
            .putFloat("speed", if (location.hasSpeed() && location.speed <= MAX_PLAUSIBLE_SPEED_MPS) location.speed * 3.6f else 0f)
            .putLong("elapsed", (System.currentTimeMillis() - startedAt) / 1000L)
            .putFloat("lat", location.latitude.toFloat())
            .putFloat("lon", location.longitude.toFloat())
            .putFloat("accuracy", location.accuracy)
            .putLong("locationTime", location.time)
            .apply()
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
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            stopSelf()
            return
        }
        startedAt = System.currentTimeMillis()
        distance = 0.0
        lastAccepted = null
        stopping.set(false)
        rideId = RideStore.startRide(this, startedAt)
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putBoolean("tracking", true).putLong("activeRideId", rideId)
            .putFloat("distance", 0f).putFloat("speed", 0f).putLong("elapsed", 0L)
            .remove("lat").remove("lon").remove("accuracy").apply()
        startForeground(NOTIFICATION_ID, notification("Waiting for an accurate GPS fix…"))
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000L)
            .setMinUpdateIntervalMillis(1000L)
            .setMinUpdateDistanceMeters(2f)
            .setMaxUpdateDelayMillis(3000L)
            .setWaitForAccurateLocation(true)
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
        private const val MAX_ACCURACY_METRES = 20f
        private const val MIN_MOVEMENT_METRES = 4.0
        private const val MAX_SEGMENT_METRES = 100.0
        private const val MAX_PLAUSIBLE_SPEED_MPS = 15.0
    }
}
