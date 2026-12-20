package com.agrim.ridetrack

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.core.content.ContextCompat
import com.google.android.gms.location.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

private val Background = Color(0xFF0B1110)
private val Surface = Color(0xFF151F1C)
private val Accent = Color(0xFF65E6A5)
private val Muted = Color(0xFF91A39A)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { RideTrackApp() }
    }
}

@Composable
private fun RideTrackApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val fused = remember { LocationServices.getFusedLocationProviderClient(context) }
    var selected by remember { mutableIntStateOf(0) }
    var tracking by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Ready. Tap Start Ride to begin GPS tracking.") }
    var distance by remember { mutableFloatStateOf(0f) }
    var speed by remember { mutableFloatStateOf(0f) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var startedAt by remember { mutableLongStateOf(0L) }
    var lastLocation by remember { mutableStateOf<Location?>(null) }
    var currentLocation by remember { mutableStateOf<Location?>(null) }

    fun startTracking() {
        distance = 0f
        speed = 0f
        elapsed = 0L
        lastLocation = null
        currentLocation = null
        startedAt = SystemClock.elapsedRealtime()
        tracking = true
        status = "Waiting for GPS signal…"
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) startTracking()
        else status = "Location permission denied. Allow location to use GPS tracking."
    }

    val locationCallback = remember {
        object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val location = result.lastLocation ?: return
                currentLocation = location
                val previous = lastLocation
                if (previous != null) {
                    val segment = previous.distanceTo(location)
                    if (segment in 1f..250f) distance += segment
                }
                lastLocation = location
                speed = if (location.hasSpeed()) location.speed * 3.6f else 0f
                status = "GPS active • Accuracy ±${location.accuracy.toInt()} m"
            }
        }
    }

    DisposableEffect(tracking) {
        if (tracking) {
            val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (fine || coarse) {
                try {
                    val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
                        .setMinUpdateIntervalMillis(750L)
                        .build()
                    fused.requestLocationUpdates(request, locationCallback, context.mainLooper)
                } catch (_: SecurityException) {
                    status = "Location permission is required."
                    tracking = false
                }
            }
        }
        onDispose { fused.removeLocationUpdates(locationCallback) }
    }

    LaunchedEffect(tracking) {
        while (tracking) {
            elapsed = (SystemClock.elapsedRealtime() - startedAt) / 1000L
            kotlinx.coroutines.delay(1000L)
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Background, surface = Surface, primary = Accent,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(
            containerColor = Background,
            bottomBar = {
                NavigationBar(containerColor = Surface) {
                    NavigationBarItem(selected == 0, { selected = 0 }, icon = { Icon(Icons.Default.DirectionsBike, null) }, label = { Text("Ride") })
                    NavigationBarItem(selected == 1, { selected = 1 }, icon = { Icon(Icons.Default.History, null) }, label = { Text("History") })
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("RIDE TRACK", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                        Text(if (selected == 0) if (tracking) "Ride in progress" else "Ready to ride?" else "Your rides", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    }
                    Icon(Icons.Default.DirectionsBike, null, tint = Accent, modifier = Modifier.size(34.dp))
                }
                if (selected == 0) {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(
                            Modifier.fillMaxWidth().weight(1f).background(Surface, RoundedCornerShape(24.dp)).padding(18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.Map, null, tint = Accent, modifier = Modifier.size(42.dp))
                                Spacer(Modifier.height(10.dp))
                                Text(if (currentLocation == null) "Waiting for GPS location" else "GPS location received", fontWeight = FontWeight.SemiBold)
                                Text(
                                    currentLocation?.let { String.format(Locale.getDefault(), "%.5f, %.5f", it.latitude, it.longitude) } ?: status,
                                    color = Muted, fontSize = 12.sp
                                )
                                if (currentLocation != null) Text(status, color = Muted, fontSize = 11.sp)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatCard("DISTANCE", String.format(Locale.getDefault(), "%.2f", distance / 1000f), "km", Modifier.weight(1f))
                            StatCard("SPEED", String.format(Locale.getDefault(), "%.1f", speed), "km/h", Modifier.weight(1f))
                            StatCard("DURATION", String.format(Locale.getDefault(), "%02d:%02d", elapsed / 60, elapsed % 60), "", Modifier.weight(1f))
                        }
                        Button(
                            onClick = {
                                if (tracking) {
                                    tracking = false
                                    status = "Ride stopped. This test build does not save rides yet."
                                } else {
                                    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                    if (fine || coarse) startTracking()
                                    else permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(58.dp),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Icon(Icons.Default.DirectionsBike, null)
                            Spacer(Modifier.width(10.dp))
                            Text(if (tracking) "STOP RIDE" else "START RIDE", fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        }
                        Text(status, color = Muted, fontSize = 12.sp)
                    }
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.History, null, tint = Accent, modifier = Modifier.size(48.dp))
                            Spacer(Modifier.height(12.dp))
                            Text("No saved rides yet", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            Text("Ride saving is coming in the next update.", color = Muted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, unit: String, modifier: Modifier = Modifier) {
    Column(modifier.background(Surface, RoundedCornerShape(16.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            if (unit.isNotEmpty()) Text(" $unit", color = Muted, fontSize = 10.sp)
        }
    }
}
