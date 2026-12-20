package com.agrim.ridetrack

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
    var selected by remember { mutableIntStateOf(0) }
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Background,
            surface = Surface,
            primary = Accent,
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {
        Scaffold(
            containerColor = Background,
            bottomBar = {
                NavigationBar(containerColor = Surface) {
                    NavigationBarItem(
                        selected = selected == 0,
                        onClick = { selected = 0 },
                        icon = { Icon(Icons.Default.DirectionsBike, null) },
                        label = { Text("Ride") }
                    )
                    NavigationBarItem(
                        selected = selected == 1,
                        onClick = { selected = 1 },
                        icon = { Icon(Icons.Default.History, null) },
                        label = { Text("History") }
                    )
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("RIDE TRACK", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                        Text(if (selected == 0) "Ready to ride?" else "Your rides", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    }
                    Icon(Icons.Default.DirectionsBike, null, tint = Accent, modifier = Modifier.size(34.dp))
                }
                if (selected == 0) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth().weight(1f)
                                .background(Surface, RoundedCornerShape(24.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.Map, null, tint = Accent, modifier = Modifier.size(42.dp))
                                Spacer(Modifier.height(10.dp))
                                Text("Your live map will appear here", fontWeight = FontWeight.SemiBold)
                                Text("GPS map integration is coming next", color = Muted, fontSize = 12.sp)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatCard("DISTANCE", "0.00", "km", Modifier.weight(1f))
                            StatCard("AVG SPEED", "0.0", "km/h", Modifier.weight(1f))
                            StatCard("DURATION", "00:00", "", Modifier.weight(1f))
                        }
                        Button(
                            onClick = { },
                            modifier = Modifier.fillMaxWidth().height(58.dp),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Icon(Icons.Default.DirectionsBike, null)
                            Spacer(Modifier.width(10.dp))
                            Text("START RIDE", fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        }
                        Text("Your rides will be saved on this device.", color = Muted, fontSize = 12.sp)
                    }
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.History, null, tint = Accent, modifier = Modifier.size(48.dp))
                            Spacer(Modifier.height(12.dp))
                            Text("No rides yet", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            Text("Your completed rides will show up here.", color = Muted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, unit: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.background(Surface, RoundedCornerShape(16.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(label, color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            if (unit.isNotEmpty()) Text(" $unit", color = Muted, fontSize = 10.sp)
        }
    }
}
