package com.projectarise.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt

private val Bg = Color(0xFF070B12)
private val Panel = Color(0xFF17140D)
private val Panel2 = Color(0xFF100E09)
private val Blue = Color(0xFFD6AA3B)
private val Muted = Color(0xFFB8AA87)
private val White = Color(0xFFFFF8E8)

private data class TrackPoint(val lat: Double, val lon: Double)
private data class RunRecord(val km: Double, val seconds: Long, val date: String)
private data class GymRecord(val exercise: String, val sets: Int, val reps: Int, val load: String, val date: String)

class MainActivity : ComponentActivity(), LocationListener {
    private lateinit var locationManager: LocationManager
    private val track = mutableStateListOf<TrackPoint>()
    var isTracking by mutableStateOf(false)
    private var startElapsed by mutableLongStateOf(0L)
    private var finishedElapsed by mutableLongStateOf(0L)
    private var totalMeters by mutableDoubleStateOf(0.0)
    private val runs = mutableStateListOf<RunRecord>()
    private val gymLogs = mutableStateListOf<GymRecord>()
    private var xp by mutableIntStateOf(0)
    var currentProfile by mutableStateOf("Hunter")
        private set
    var profileNames by mutableStateOf(listOf("Hunter"))
        private set
    var heightCm by mutableStateOf("")
    var weightKg by mutableStateOf("")
    private val metricHistory = mutableStateListOf<String>()
    private val completedQuests = mutableStateListOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        loadData()
        setContent { AriseApp(this) }
    }

    fun startTracking() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
        track.clear(); totalMeters = 0.0; startElapsed = SystemClock.elapsedRealtime(); isTracking = true
        try { locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 1f, this) }
        catch (_: Exception) { isTracking = false }
    }

    fun stopTracking() {
        if (!isTracking) return
        isTracking = false
        try { locationManager.removeUpdates(this) } catch (_: Exception) {}
        val seconds = ((SystemClock.elapsedRealtime() - startElapsed) / 1000L).coerceAtLeast(0L)
        finishedElapsed = seconds
        if (totalMeters >= 30.0) {
            val r = RunRecord(totalMeters / 1000.0, seconds, java.text.SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(java.util.Date()))
            runs.add(0, r); xp += 100; saveData()
        }
    }

    override fun onLocationChanged(location: Location) {
        if (!isTracking || !location.hasAccuracy() || location.accuracy > 40f) return
        val p = TrackPoint(location.latitude, location.longitude)
        val last = track.lastOrNull()
        if (last != null) {
            val a = Location("a").apply { latitude = last.lat; longitude = last.lon }
            val b = Location("b").apply { latitude = p.lat; longitude = p.lon }
            val d = a.distanceTo(b)
            if (d in 1f..100f) totalMeters += d.toDouble() else if (d > 100f) return
        }
        track.add(p)
    }
    @Deprecated("Deprecated by Android") override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {}

    fun addGym(exercise: String, sets: Int, reps: Int, load: String) {
        gymLogs.add(0, GymRecord(exercise, sets, reps, load, java.text.SimpleDateFormat("dd MMM", Locale.getDefault()).format(java.util.Date())))
        xp += 50; saveData()
    }
    fun toggleQuest(id: String) {
        if (completedQuests.contains(id)) { completedQuests.remove(id); xp = (xp - 25).coerceAtLeast(0) }
        else { completedQuests.add(id); xp += 25 }
        saveData()
    }
    fun saveData() {
        val p = profilePrefs()
        getSharedPreferences("arise", MODE_PRIVATE).edit().putString("active_profile", currentProfile).apply()
        val ja = JSONArray(); runs.forEach { ja.put(JSONObject().put("km",it.km).put("seconds",it.seconds).put("date",it.date)) }
        val jg = JSONArray(); gymLogs.forEach { jg.put(JSONObject().put("exercise",it.exercise).put("sets",it.sets).put("reps",it.reps).put("load",it.load).put("date",it.date)) }
        p.edit().putString("runs",ja.toString()).putString("gym",jg.toString()).putInt("xp",xp).putString("quests",JSONArray(completedQuests).toString()).putString("height",heightCm).putString("weight",weightKg).putString("metrics",JSONArray(metricHistory).toString()).apply()
    }
    fun createProfile(name: String) {
        val clean = name.trim().take(24)
        if (clean.isBlank() || profileNames.any { it.equals(clean, true) }) return
        profileNames = profileNames + clean
        getSharedPreferences("arise", MODE_PRIVATE).edit().putString("profiles", JSONArray(profileNames).toString()).apply()
        switchProfile(clean)
    }
    fun switchProfile(name: String) {
        if (isTracking || name !in profileNames || name == currentProfile) return
        saveData()
        currentProfile = name
        runs.clear(); gymLogs.clear(); completedQuests.clear(); track.clear()
        xp = 0; heightCm = ""; weightKg = ""; metricHistory.clear(); finishedElapsed = 0L; totalMeters = 0.0
        loadProfileData()
    }
    fun saveBodyMetrics(height: String, weight: String) {
        heightCm = height; weightKg = weight
        if (height.isNotBlank() || weight.isNotBlank()) metricHistory.add(0, "${java.text.SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(java.util.Date())}  •  ${height.ifBlank { "—" }} cm  •  ${weight.ifBlank { "—" }} kg")
        saveData()
    }
    private fun profilePrefs() = getSharedPreferences("arise_profile_" + currentProfile.lowercase().replace(Regex("[^a-z0-9]"), "_"), MODE_PRIVATE)
    private fun loadData() {
        val root = getSharedPreferences("arise", MODE_PRIVATE)
        try { val a = JSONArray(root.getString("profiles", "[\"Hunter\"]")); profileNames = (0 until a.length()).map { a.getString(it) }.ifEmpty { listOf("Hunter") } } catch (_: Exception) { profileNames = listOf("Hunter") }
        currentProfile = root.getString("active_profile", profileNames.first()) ?: profileNames.first()
        if (currentProfile !in profileNames) currentProfile = profileNames.first()
        loadProfileData()
    }
    private fun loadProfileData() {
        val p = profilePrefs()
        heightCm = p.getString("height", "") ?: ""
        weightKg = p.getString("weight", "") ?: ""
        metricHistory.clear()
        try { val mh=JSONArray(p.getString("metrics","[]")); for(i in 0 until mh.length()) metricHistory.add(mh.getString(i)) } catch (_:Exception) {}
        xp = p.getInt("xp",0)
        try { val a=JSONArray(p.getString("runs","[]")); for(i in 0 until a.length()){val o=a.getJSONObject(i);runs.add(RunRecord(o.getDouble("km"),o.getLong("seconds"),o.getString("date")))}} catch (_:Exception){}
        try { val a=JSONArray(p.getString("gym","[]")); for(i in 0 until a.length()){val o=a.getJSONObject(i);gymLogs.add(GymRecord(o.getString("exercise"),o.getInt("sets"),o.getInt("reps"),o.getString("load"),o.getString("date")))}} catch (_:Exception){}
        try { val a=JSONArray(p.getString("quests","[]")); for(i in 0 until a.length()) completedQuests.add(a.getString(i)) } catch (_:Exception){}
    }
    fun elapsedSeconds() = if(isTracking) ((SystemClock.elapsedRealtime()-startElapsed)/1000L) else finishedElapsed
    fun distanceKm() = totalMeters/1000.0
    fun points() = track.toList()
    fun runHistory() = runs.toList()
    fun gymHistory() = gymLogs.toList()
    fun metricHistory() = metricHistory.toList()
    fun xpValue() = xp
    fun questsDone() = completedQuests.toSet()
    override fun onDestroy() { if(isTracking) { try { locationManager.removeUpdates(this) } catch (_:Exception){} }; super.onDestroy() }
}

private enum class Tab(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Home("Home", Icons.Default.Home), Run("Run", Icons.Default.Place), Gym("Gym", Icons.Default.FitnessCenter),
    Quests("Quests", Icons.Default.EmojiEvents), Profile("Profile", Icons.Default.Person)
}

@Composable private fun AriseApp(activity: MainActivity) {
    var selected by remember { mutableStateOf(Tab.Home) }
    MaterialTheme(colorScheme = darkColorScheme(primary=Blue, secondary=Blue, background=Bg, surface=Panel, onSurface=White)) {
        Scaffold(containerColor=Bg, bottomBar={
            NavigationBar(containerColor=Color(0xFF100D06)) {
                Tab.values().forEach { t -> NavigationBarItem(selected==t,onClick={selected=t},icon={Icon(t.icon,null)},label={Text(t.label,fontSize=10.sp)},colors=NavigationBarItemDefaults.colors(selectedIconColor=Blue,selectedTextColor=Blue,indicatorColor=Color(0xFF4A3710),unselectedIconColor=Muted,unselectedTextColor=Muted)) }
            }
        }) { pad ->
            when(selected) {
                Tab.Home -> HomeScreen(activity,Modifier.padding(pad))
                Tab.Run -> RunScreen(activity,Modifier.padding(pad))
                Tab.Gym -> GymScreen(activity,Modifier.padding(pad))
                Tab.Quests -> QuestsScreen(activity,Modifier.padding(pad))
                Tab.Profile -> ProfileScreen(activity,Modifier.padding(pad))
            }
        }
    }
}

@Composable private fun Page(title:String, subtitle:String, modifier:Modifier=Modifier, content:@Composable ColumnScope.()->Unit) {
    LazyColumn(modifier.fillMaxSize().background(Bg),contentPadding=PaddingValues(18.dp),verticalArrangement=Arrangement.spacedBy(13.dp)) {
        item { Column { Text("PROJECT ARISE  •  HUNTER SYSTEM",color=Muted,fontSize=11.sp,fontWeight=FontWeight.Bold,letterSpacing=2.sp); Text(title,color=White,fontSize=25.sp,fontWeight=FontWeight.Black); Text(subtitle,color=Muted,fontSize=12.sp) } }
        item { Column(verticalArrangement=Arrangement.spacedBy(12.dp),content=content) }
    }
}
@Composable private fun Card(content:@Composable ColumnScope.()->Unit) { Column(Modifier.fillMaxWidth().background(Panel,RoundedCornerShape(18.dp)).padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=content) }
@Composable private fun SmallLabel(s:String) { Text(s,color=Muted,fontSize=10.sp,fontWeight=FontWeight.Bold,letterSpacing=1.sp) }
@Composable private fun Stat(label:String,value:String,modifier:Modifier=Modifier) { Column(modifier.background(Panel,RoundedCornerShape(15.dp)).padding(13.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){SmallLabel(label);Text(value,color=White,fontSize=22.sp,fontWeight=FontWeight.Bold)} }

@Composable private fun HomeScreen(a:MainActivity,m:Modifier) = Page("HUNTER DASHBOARD","Your training system at a glance",m) {
    val xp=a.xpValue(); val level=xp/500+1; val progress=(xp%500)/500f
    Card { Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){SmallLabel("YOUR HUNTER");Text("E-RANK",color=Blue,fontWeight=FontWeight.Bold)};Text("LEVEL ${level.toString().padStart(2,'0')}",color=White,fontSize=32.sp,fontWeight=FontWeight.Black);Text("$xp XP TOTAL",color=Muted,fontSize=12.sp);LinearProgressIndicator(progress={progress},modifier=Modifier.fillMaxWidth(),color=Blue,trackColor=Color(0xFF59451B)) }
    Row(horizontalArrangement=Arrangement.spacedBy(9.dp)){Stat("RUNS SAVED",a.runHistory().size.toString(),Modifier.weight(1f));Stat("GYM LOGS",a.gymHistory().size.toString(),Modifier.weight(1f))}
    Row(horizontalArrangement=Arrangement.spacedBy(9.dp)){Stat("QUESTS DONE",a.questsDone().size.toString(),Modifier.weight(1f));Stat("RUN DISTANCE",String.format(Locale.US,"%.2f km",a.runHistory().sumOf{it.km}),Modifier.weight(1f))}
    Card { Text("TODAY'S SYSTEM",color=White,fontWeight=FontWeight.Bold);Text("Train consistently, leave room for recovery, and build fitness over time.",color=Muted,fontSize=13.sp);Text("Your run and gym logs are stored on this phone.",color=Blue,fontSize=12.sp) }
    Card { Text("DEVICE SYNC",color=White,fontWeight=FontWeight.Bold);Text("Galaxy Watch8 → Samsung Health → Health Connect → ARISE",color=White,fontSize=13.sp);Text("Health Connect import is not enabled in this build. Use Samsung Health as your source of truth until permissions and data reading are added.",color=Muted,fontSize=12.sp) }
}

@Composable private fun RunScreen(a:MainActivity,m:Modifier) {
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){ result -> if(result[Manifest.permission.ACCESS_FINE_LOCATION]==true || result[Manifest.permission.ACCESS_COARSE_LOCATION]==true) a.startTracking() }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(a.isTracking) { while(a.isTracking){ kotlinx.coroutines.delay(1000);tick++ } }
    val seconds=a.elapsedSeconds() + (tick - tick).toLong(); val km=a.distanceKm(); val pace=if(km>0.01) (seconds/60.0/km) else 0.0
    val paceText=if(pace>0) String.format(Locale.US,"%02d:%02d",pace.toInt(),((pace%1)*60).roundToInt()) else "--:--"
    return Page("RUN TRACKER","GPS tracking while the app is open",m) {
        Card { SmallLabel(if(a.isTracking) "RECORDING GPS" else "CURRENT SESSION");Text(String.format(Locale.US,"%.2f km",km),color=White,fontSize=40.sp,fontWeight=FontWeight.Black)
            RoutePreview(a.points(),Modifier.fillMaxWidth().height(190.dp))
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Metric("TIME",formatTime(seconds));Metric("PACE","$paceText /km");Metric("POINTS",a.points().size.toString())}
            Button(onClick={if(a.isTracking)a.stopTracking() else permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION))},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=if(a.isTracking)Color(0xFFB93C55) else Blue)){Text(if(a.isTracking)"STOP & SAVE RUN" else "START GPS RUN",color=White)}
            Text("Keep this screen open during a run. Location permission is required. GPS accuracy varies by device and surroundings.",color=Muted,fontSize=11.sp)
        }
        Card { Text("RUN HISTORY",color=White,fontWeight=FontWeight.Bold); if(a.runHistory().isEmpty()) Text("Your completed runs (at least 30 m) will appear here.",color=Muted,fontSize=12.sp) else a.runHistory().take(12).forEach{Text("${String.format(Locale.US,"%.2f",it.km)} km  •  ${formatTime(it.seconds)}",color=White,fontWeight=FontWeight.SemiBold);Text(it.date,color=Muted,fontSize=11.sp)} }
    }
}
@Composable private fun RoutePreview(points:List<TrackPoint>,modifier:Modifier=Modifier) {
    Canvas(modifier.background(Panel2,RoundedCornerShape(14.dp))) {
        // Stylized grid with the actual GPS trace scaled to the preview bounds.
        val step=34.dp.toPx(); var x=0f; while(x<size.width){drawLine(Color(0xFF172B40),Offset(x,0f),Offset(x,size.height),1f);x+=step};var y=0f;while(y<size.height){drawLine(Color(0xFF172B40),Offset(0f,y),Offset(size.width,y),1f);y+=step}
        if(points.size>=2){val minLat=points.minOf{it.lat};val maxLat=points.maxOf{it.lat};val minLon=points.minOf{it.lon};val maxLon=points.maxOf{it.lon};val dLat=(maxLat-minLat).coerceAtLeast(0.00001);val dLon=(maxLon-minLon).coerceAtLeast(0.00001);val path=Path();points.forEachIndexed{i,p->val px=24f+((p.lon-minLon)/dLon).toFloat()*(size.width-48f);val py=size.height-24f-((p.lat-minLat)/dLat).toFloat()*(size.height-48f);if(i==0)path.moveTo(px,py)else path.lineTo(px,py)};drawPath(path,Blue,style=androidx.compose.ui.graphics.drawscope.Stroke(width=4.dp.toPx()))}
    }
}
@Composable private fun Metric(label:String,value:String){Column{SmallLabel(label);Text(value,color=White,fontWeight=FontWeight.Bold,fontSize=14.sp)}}
private fun formatTime(s:Long)="%02d:%02d:%02d".format(s/3600,(s%3600)/60,s%60)

@Composable private fun GymScreen(a:MainActivity,m:Modifier) {
    val exercises=listOf("Leg Press","Chest Press","Lat Pulldown","Seated Cable Row","Goblet Squat","Dumbbell Shoulder Press","Plank","Dead Bug")
    var exercise by remember{mutableStateOf(exercises[0])};var sets by remember{mutableStateOf("3")};var reps by remember{mutableStateOf("10")};var load by remember{mutableStateOf("")}
    return Page("TRAINING GROUND","Log exercises and keep your history",m) {
        Card { Text("WORKOUT LOGGER",color=White,fontWeight=FontWeight.Bold);Text("Choose an exercise, enter the work completed, and save it.",color=Muted,fontSize=12.sp)
            var expanded by remember{mutableStateOf(false)}
            Box { OutlinedButton(onClick={expanded=true},modifier=Modifier.fillMaxWidth()){Text(exercise,color=White)};DropdownMenu(expanded,{expanded=false}){exercises.forEach{DropdownMenuItem(text={Text(it)},onClick={exercise=it;expanded=false})}} }
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedTextField(sets,{sets=it},label={Text("Sets")},modifier=Modifier.weight(1f),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),singleLine=true);OutlinedTextField(reps,{reps=it},label={Text("Reps")},modifier=Modifier.weight(1f),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),singleLine=true)}
            OutlinedTextField(load,{load=it},label={Text("Weight / note (optional)")},modifier=Modifier.fillMaxWidth(),singleLine=true)
            Button(onClick={a.addGym(exercise,sets.toIntOrNull()?.coerceIn(1,20)?:3,reps.toIntOrNull()?.coerceIn(1,100)?:10,load.ifBlank{"Bodyweight / not recorded"});load=""},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Blue)){Text("SAVE WORKOUT LOG")}
        }
        Card { Text("EXERCISE LIBRARY",color=White,fontWeight=FontWeight.Bold);exercises.forEach{Text("•  $it",color=White,fontSize=13.sp)} }
        Card { Text("RECENT LOGS",color=White,fontWeight=FontWeight.Bold);if(a.gymHistory().isEmpty())Text("No workouts logged yet.",color=Muted,fontSize=12.sp) else a.gymHistory().take(15).forEach{Text("${it.exercise} — ${it.sets} × ${it.reps}",color=White,fontWeight=FontWeight.SemiBold);Text("${it.load}  •  ${it.date}",color=Muted,fontSize=11.sp)} }
    }
}

@Composable private fun QuestsScreen(a:MainActivity,m:Modifier) {
    val quests=listOf("movement" to ("Movement quest" to "Log a walk, run or sport session"),"strength" to ("Strength quest" to "Record a gym or bodyweight session"),"recovery" to ("Recovery protocol" to "Make time for rest and mobility"),"checkin" to ("Hunter check-in" to "Review how you feel today"))
    return Page("DAILY QUESTS","Complete quests to earn XP",m) {
        quests.forEach{(id,q)->val done=a.questsDone().contains(id);Card { Row(verticalAlignment=Alignment.CenterVertically){Icon(if(done)Icons.Default.CheckCircle else Icons.Default.EmojiEvents,null,tint=Blue);Column(Modifier.weight(1f)){Text(q.first,color=White,fontWeight=FontWeight.Bold);Text(q.second,color=Muted,fontSize=12.sp)};Text("+25 XP",color=Blue,fontWeight=FontWeight.Bold)};Button(onClick={a.toggleQuest(id)},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=if(done)Color(0xFF493817)else Blue)){Text(if(done)"COMPLETED — UNDO" else "COMPLETE QUEST")}}}
    }
}
@Composable private fun ProfileScreen(a:MainActivity,m:Modifier) = Page("HUNTER PROFILE","Your goals and device setup",m) {
    Card { Box(Modifier.size(76.dp).background(Color(0xFF4A3710),CircleShape).align(Alignment.CenterHorizontally),contentAlignment=Alignment.Center){Text("⚔", color=Blue, fontSize=34.sp, fontWeight=FontWeight.Black)};Text(a.currentProfile.uppercase(),color=White,fontSize=22.sp,fontWeight=FontWeight.Bold,modifier=Modifier.align(Alignment.CenterHorizontally));Text("${a.xpValue()} XP  •  LEVEL ${a.xpValue()/500+1}",color=Blue,fontWeight=FontWeight.Bold,modifier=Modifier.align(Alignment.CenterHorizontally)) }
    var newName by remember { mutableStateOf("") }
    var h by remember { mutableStateOf(a.heightCm) }
    var w by remember { mutableStateOf(a.weightKg) }
    var profileExpanded by remember { mutableStateOf(false) }
    Card {
        Text("PLAYER ACCOUNT", color=White, fontWeight=FontWeight.Bold)
        Text("Separate profiles on this device. Each profile keeps its own runs, gym logs, quests and XP.", color=Muted, fontSize=12.sp)
        Box {
            OutlinedButton(onClick={profileExpanded=true}, modifier=Modifier.fillMaxWidth()) { Text("ACTIVE: ${a.currentProfile}", color=White) }
            DropdownMenu(expanded=profileExpanded, onDismissRequest={profileExpanded=false}) { a.profileNames.forEach { n -> DropdownMenuItem(text={Text(n)}, onClick={a.switchProfile(n);profileExpanded=false;h=a.heightCm;w=a.weightKg}) } }
        }
        OutlinedTextField(newName,{newName=it},label={Text("Create another profile")},modifier=Modifier.fillMaxWidth(),singleLine=true)
        Button(onClick={a.createProfile(newName);newName="";h=a.heightCm;w=a.weightKg},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Blue)) { Text("CREATE PROFILE", color=Color.Black) }
    }
    Card {
        Text("BODY METRICS", color=White, fontWeight=FontWeight.Bold)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(h,{h=it},label={Text("Height (cm)")},modifier=Modifier.weight(1f),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true)
            OutlinedTextField(w,{w=it},label={Text("Weight (kg)")},modifier=Modifier.weight(1f),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true)
        }
        Button(onClick={a.saveBodyMetrics(h,w)},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Blue)) { Text("SAVE METRICS", color=Color.Black) }
        Text("Use these to track changes over time; height and weight are not used to set restrictive food targets.",color=Muted,fontSize=11.sp)
        if (a.metricHistory().isNotEmpty()) { Text("MEASUREMENT HISTORY",color=White,fontWeight=FontWeight.Bold,fontSize=12.sp); a.metricHistory().take(8).forEach { Text(it,color=Muted,fontSize=11.sp) } }
    }
    Card {
        Text("NUTRITION ASSIST", color=White, fontWeight=FontWeight.Bold)
        Text("Fuel your training with regular meals: include a carbohydrate source, protein, fruit or vegetables, and water. After training, have a normal meal or snack with carbs and protein.",color=Muted,fontSize=12.sp)
        Text("For growing athletes, ARISE gives balanced meal ideas rather than calorie limits or weight-loss targets.",color=Blue,fontSize=12.sp)
    }
    Card { Text("TRAINING PROFILE",color=White,fontWeight=FontWeight.Bold);ProfileRow("Focus","Strength + endurance");ProfileRow("Experience","Beginner");ProfileRow("Sports","Running + basketball");ProfileRow("Equipment","Full gym") }
    Card { Text("DEVICES",color=White,fontWeight=FontWeight.Bold);ProfileRow("Phone","Pixel 8");ProfileRow("Watch","Galaxy Watch8");ProfileRow("Data bridge","Samsung Health → Health Connect");Text("Automatic watch data import is not active in this version. This requires Health Connect integration and permission approval.",color=Muted,fontSize=12.sp) }
    Card { Text("DATA",color=White,fontWeight=FontWeight.Bold);Text("Profiles and workout data are stored locally on this phone. This is not cloud login or cross-device syncing yet; clearing app data erases local history.",color=Muted,fontSize=12.sp) }
}
@Composable private fun ProfileRow(label:String,value:String){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(label,color=Muted,fontSize=12.sp);Text(value,color=White,fontSize=12.sp,fontWeight=FontWeight.Medium)}}
