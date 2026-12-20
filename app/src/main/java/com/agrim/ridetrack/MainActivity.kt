package com.agrim.ridetrack

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*

private val Bg=Color(0xFF0B1110)
private val Panel=Color(0xFF151F1C)
private val Green=Color(0xFF65E6A5)
private val Grey=Color(0xFF91A39A)
private const val RELEASES="https://github.com/agrim16/ridetrack/releases"

class MainActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent{App()}}
}

@Composable private fun App(){
 val ctx= LocalContext.current
 val scope= rememberCoroutineScope()
 val lifecycleOwner=LocalLifecycleOwner.current
 val mapRef= remember{ mutableStateOf<MapView?>(null) }
 var tab by remember{mutableIntStateOf(0)}
 var tracking by remember{mutableStateOf(false)}
 var metres by remember{mutableFloatStateOf(0f)}
 var speed by remember{mutableFloatStateOf(0f)}
 var seconds by remember{mutableLongStateOf(0)}
 var pos by remember{mutableStateOf<GeoPoint?>(null)}
 var centerRequest by remember{mutableIntStateOf(0)}
 var locationStatus by remember{mutableStateOf("Location not requested")}
 var accuracy by remember{mutableFloatStateOf(0f)}
 val fused=remember{LocationServices.getFusedLocationProviderClient(ctx)}
 var route by remember{mutableStateOf(emptyList<GeoPoint>())}
 var markerRef by remember{mutableStateOf<Marker?>(null)}
 var lineRef by remember{mutableStateOf<Polyline?>(null)}
 var rides by remember{mutableStateOf(emptyList<RideSummary>())}
 var selected by remember{mutableStateOf<RideSummary?>(null)}
 var update by remember{mutableStateOf("Check for the latest RideTrack release.")}
 var releaseUrl by remember{mutableStateOf(RELEASES)}
 var checking by remember{mutableStateOf(false)}
 fun refresh(){
  val p=ctx.getSharedPreferences(TrackingService.PREFS,android.content.Context.MODE_PRIVATE)
  tracking=p.getBoolean("tracking",false); metres=p.getFloat("distance",0f);speed=p.getFloat("speed",0f);seconds=p.getLong("elapsed",0)
  val a=p.getFloat("lat",Float.NaN);val b=p.getFloat("lon",Float.NaN);if(!a.isNaN()&&!b.isNaN())pos=GeoPoint(a.toDouble(),b.toDouble());accuracy=p.getFloat("accuracy",accuracy)
  val activeId=p.getLong("activeRideId",-1L)
  route=if(activeId>=0) RideStore.points(ctx,activeId).map{GeoPoint(it.lat,it.lon)} else emptyList()
  rides=RideStore.rides(ctx)
 }
 LaunchedEffect(Unit){while(true){refresh();delay(1000)}}
 DisposableEffect(lifecycleOwner,mapRef.value){
  val map=mapRef.value
  val observer=LifecycleEventObserver{_,event->
   when(event){Lifecycle.Event.ON_RESUME->map?.onResume();Lifecycle.Event.ON_PAUSE->map?.onPause();else->Unit}
  }
  lifecycleOwner.lifecycle.addObserver(observer)
  onDispose{lifecycleOwner.lifecycle.removeObserver(observer);map?.onPause();map?.onDetach()}
 }
 val perms=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){r->
  if(r[Manifest.permission.ACCESS_FINE_LOCATION]==true)
   ContextCompat.startForegroundService(ctx,Intent(ctx,TrackingService::class.java).setAction(TrackingService.ACTION_START))
  else locationStatus="Precise location is required to record an accurate ride. Enable it in App settings."
 }
 val locatePerms=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){r->
  if(r[Manifest.permission.ACCESS_FINE_LOCATION]==true||r[Manifest.permission.ACCESS_COARSE_LOCATION]==true){
   locationStatus="Getting a fresh GPS fix…"
   fused.getCurrentLocation(CurrentLocationRequest.Builder().setPriority(Priority.PRIORITY_HIGH_ACCURACY).setMaxUpdateAgeMillis(0L).setDurationMillis(15000L).build(),CancellationTokenSource().token)
    .addOnSuccessListener{loc->if(loc!=null&&loc.hasAccuracy()&&loc.accuracy<=50f){pos=GeoPoint(loc.latitude,loc.longitude);accuracy=loc.accuracy;centerRequest++;locationStatus="GPS accuracy ±${loc.accuracy.toInt()} m"}else locationStatus="No reliable GPS fix. Try outdoors with Precise location enabled."}
    .addOnFailureListener{locationStatus="Location unavailable. Check GPS and permissions."}
  } else locationStatus="Location permission denied."
 }
 LaunchedEffect(Unit){
  val fine=ContextCompat.checkSelfPermission(ctx,Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
  val coarse=ContextCompat.checkSelfPermission(ctx,Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED
  if(fine||coarse){
   fused.getCurrentLocation(CurrentLocationRequest.Builder().setPriority(Priority.PRIORITY_HIGH_ACCURACY).setMaxUpdateAgeMillis(0L).setDurationMillis(15000L).build(),CancellationTokenSource().token)
    .addOnSuccessListener{loc->if(loc!=null&&loc.hasAccuracy()&&loc.accuracy<=50f){pos=GeoPoint(loc.latitude,loc.longitude);accuracy=loc.accuracy;centerRequest++;locationStatus="GPS accuracy ±${loc.accuracy.toInt()} m"}else locationStatus="Tap the location button to retry GPS."}
  }
 }
 val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/gpx+xml")){uri->
  val ride=selected
  if(uri!=null&&ride!=null){
   val gpx=buildString{
    append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<gpx version=\"1.1\" creator=\"RideTrack\" xmlns=\"http://www.topografix.com/GPX/1/1\"><trk><name>RideTrack</name><trkseg>")
    RideStore.points(ctx,ride.id).forEach{pt->append("<trkpt lat=\"${pt.lat}\" lon=\"${pt.lon}\"><time>${java.time.Instant.ofEpochMilli(pt.time)}</time></trkpt>")}
    append("</trkseg></trk></gpx>")
   }
   ctx.contentResolver.openOutputStream(uri)?.use{it.write(gpx.toByteArray())}
  }
 }
 MaterialTheme(colorScheme=darkColorScheme(primary=Green,background=Bg,surface=Panel)){
  Scaffold(containerColor=Bg,bottomBar={NavigationBar(containerColor=Panel){
   NavigationBarItem(tab==0,{tab=0},icon={Icon(Icons.Default.DirectionsBike,null)},label={Text("Ride")})
   NavigationBarItem(tab==1,{tab=1;refresh()},icon={Icon(Icons.Default.History,null)},label={Text("History")})
   NavigationBarItem(tab==2,{tab=2},icon={Icon(Icons.Default.Settings,null)},label={Text("Settings")})
  }}){padding->
   Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)){
    Text("R I D E T R A C K",color=Green,fontWeight=FontWeight.Bold,letterSpacing=1.sp,fontSize=12.sp)
    Text(listOf(if(tracking)"Your ride" else "Ready to ride?","Your rides","Settings")[tab],color=Color.White,fontSize=28.sp,fontWeight=FontWeight.Bold)
    Spacer(Modifier.height(12.dp))
    when(tab){
     0->{
      var lastCenteredRequest by remember{mutableIntStateOf(-1)}
      Box(Modifier.fillMaxWidth().weight(1f).background(Panel,RoundedCornerShape(20.dp))) {
       AndroidView(
        modifier=Modifier.fillMaxSize(),
        factory={context->
         val config=Configuration.getInstance()
         val base=File(context.cacheDir,"osmdroid")
         val tiles=File(base,"tiles")
         base.mkdirs()
         tiles.mkdirs()
         config.load(context,context.getSharedPreferences("osmdroid",android.content.Context.MODE_PRIVATE))
         config.osmdroidBasePath=base
         config.osmdroidTileCache=tiles
         config.userAgentValue=context.packageName
         markerRef=null
         lineRef=null
         MapView(context).apply{
          setTileSource(TileSourceFactory.MAPNIK)
          setMultiTouchControls(true)
          controller.setZoom(5.0)
          controller.setCenter(GeoPoint(20.5937,78.9629))
          mapRef.value=this
         }
        },
        update={map->
         if(route.size>1){
          val line=lineRef ?: Polyline(map).also{
           it.outlinePaint.color=android.graphics.Color.rgb(101,230,165)
           it.outlinePaint.strokeWidth=8f
           map.overlays.add(it)
           lineRef=it
          }
          line.setPoints(route)
         } else {
          lineRef?.let{map.overlays.remove(it)}
          lineRef=null
         }
         pos?.let{point->
          val marker=markerRef ?: Marker(map).also{
           it.title="Current GPS position"
           it.setAnchor(Marker.ANCHOR_CENTER,Marker.ANCHOR_BOTTOM)
           map.overlays.add(it)
           markerRef=it
          }
          marker.position=point
          if(lastCenteredRequest!=centerRequest){
           map.controller.setZoom(17.0)
           map.controller.animateTo(point)
           lastCenteredRequest=centerRequest
          }
         } ?: run {
          markerRef?.let{map.overlays.remove(it)}
          markerRef=null
         }
         map.invalidate()
        }
       )
       FilledTonalIconButton(
        onClick={
         val fine=ContextCompat.checkSelfPermission(ctx,Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
         val coarse=ContextCompat.checkSelfPermission(ctx,Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED
         if(!fine&&!coarse) locatePerms.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION))
         else {
          locationStatus="Getting a fresh GPS fix…"
          fused.getCurrentLocation(CurrentLocationRequest.Builder().setPriority(Priority.PRIORITY_HIGH_ACCURACY).setMaxUpdateAgeMillis(0L).setDurationMillis(15000L).build(),CancellationTokenSource().token)
           .addOnSuccessListener { loc->
            if(loc!=null && loc.hasAccuracy() && loc.accuracy<=50f){
             pos=GeoPoint(loc.latitude,loc.longitude);accuracy=loc.accuracy;centerRequest++;locationStatus="GPS accuracy ±${loc.accuracy.toInt()} m"
            } else locationStatus="GPS fix unavailable. Turn on precise location and try outdoors."
           }.addOnFailureListener{locationStatus="Could not get location. Check GPS permission and try again."}
         }
        },
        modifier=Modifier.align(Alignment.TopEnd).padding(12.dp)
       ){Icon(Icons.Default.MyLocation,contentDescription="Find my current location")}
      }
      Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text(locationStatus,color=Grey,fontSize=11.sp);Text("© OpenStreetMap",color=Grey,fontSize=10.sp)}
      Spacer(Modifier.height(10.dp))
      Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
       Stat("DISTANCE",String.format(Locale.getDefault(),"%.2f km",metres/1000),Modifier.weight(1f))
       Stat("SPEED",String.format(Locale.getDefault(),"%.1f km/h",speed),Modifier.weight(1f))
       Stat("TIME",String.format(Locale.getDefault(),"%02d:%02d",seconds/60,seconds%60),Modifier.weight(1f))
      }
      Spacer(Modifier.height(10.dp))
      Button(onClick={
       if(tracking)ctx.startService(Intent(ctx,TrackingService::class.java).setAction(TrackingService.ACTION_STOP))
       else{
        val fine=ContextCompat.checkSelfPermission(ctx,Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
        if(fine)ContextCompat.startForegroundService(ctx,Intent(ctx,TrackingService::class.java).setAction(TrackingService.ACTION_START))
        else perms.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.POST_NOTIFICATIONS))
       }
      },Modifier.fillMaxWidth().height(56.dp),shape=RoundedCornerShape(16.dp)){Text(if(tracking)"STOP & SAVE RIDE" else "START RIDE",fontWeight=FontWeight.Bold)}
      Text("Keep the ongoing notification active while recording.",color=Grey,fontSize=11.sp)
     }
     1->{
      if(rides.isEmpty())Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){Text("No completed rides yet",color=Grey)}
      else LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp)){
       items(rides){ride->Column(Modifier.fillMaxWidth().background(Panel,RoundedCornerShape(14.dp)).clickable{selected=ride}.padding(15.dp)){
        Text(SimpleDateFormat("EEE, dd MMM yyyy • HH:mm",Locale.getDefault()).format(Date(ride.started)),color=Green,fontWeight=FontWeight.SemiBold)
        Text(String.format(Locale.getDefault(),"%.2f km • %d min",ride.distance/1000,ride.duration/60),color=Color.White)
        Text("Tap then export GPX",color=Grey,fontSize=12.sp)
       }}
      }
      selected?.let{ride->Button(onClick={export.launch("RideTrack-${ride.id}.gpx")},Modifier.fillMaxWidth()){Text("EXPORT SELECTED RIDE AS GPX")}}
     }
     else->LazyColumn(verticalArrangement=Arrangement.spacedBy(12.dp)){
      item{
       Heading("PERMISSIONS GUIDE")
       Guide("Location — required","Allow precise location while using RideTrack. Approximate location is not accurate enough for reliable cycling routes, distance or speed.")
       Guide("Notifications — recommended","Allow notifications so Android can show the ongoing recording service.")
       Guide("Background recording","Start the ride while the app is open. The foreground service keeps recording when you switch to music or another app. You do not need to grant Always allow location for this flow.")
       Guide("Battery","If your phone stops recording, open Android App info → Battery and choose Unrestricted. Do not force-stop RideTrack.")
       OutlinedButton(onClick={ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:${ctx.packageName}")))},Modifier.fillMaxWidth()){Text("OPEN ANDROID APP SETTINGS")}
      }
      item{
       Divider(color=Grey.copy(alpha=.3f));Heading("APP UPDATES");Text(update,color=Grey)
       Button(enabled=!checking,modifier=Modifier.fillMaxWidth(),onClick={
        checking=true;scope.launch{
         val found=withContext(Dispatchers.IO){try{
          val c=URL("https://api.github.com/repos/agrim16/ridetrack/releases/latest").openConnection() as HttpURLConnection
          c.connectTimeout=8000;c.readTimeout=8000
          val j=JSONObject(c.inputStream.bufferedReader().use{it.readText()});c.disconnect()
          j.optString("tag_name","Latest release") to j.optString("html_url",RELEASES)
         }catch(_:Exception){null}}
         checking=false
         if(found==null)update="No published release found yet, or network unavailable."
         else{update="Latest release: ${found.first}. Open Releases to download the APK.";releaseUrl=found.second}
        }
       }){Text(if(checking)"CHECKING…" else "CHECK FOR UPDATES")}
       OutlinedButton(onClick={ctx.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(releaseUrl)))},Modifier.fillMaxWidth()){Text("OPEN RELEASES")}
       Text("Download the APK from the release page and install it to update.",color=Grey,fontSize=11.sp)
      }
      item{Divider(color=Grey.copy(alpha=.3f));Heading("ABOUT");Text("RideTrack 0.5.0 • OpenStreetMap, GPS, ride history and GPX export",color=Grey)}
     }
    }
   }
  }
 }
}

@Composable private fun Stat(label:String,value:String,modifier:Modifier){Column(modifier.background(Panel,RoundedCornerShape(13.dp)).padding(10.dp)){Text(label,color=Grey,fontSize=9.sp);Text(value,color=Color.White,fontWeight=FontWeight.Bold,fontSize=14.sp)}}
@Composable private fun Heading(s:String){Text(s,color=Green,fontWeight=FontWeight.Bold,fontSize=15.sp)}
@Composable private fun Guide(t:String,b:String){Column(Modifier.fillMaxWidth().background(Panel,RoundedCornerShape(14.dp)).padding(14.dp)){Text(t,color=Color.White,fontWeight=FontWeight.SemiBold);Spacer(Modifier.height(4.dp));Text(b,color=Grey,fontSize=12.sp)}}
