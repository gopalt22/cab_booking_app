package com.example.dummyapple

import android.content.Context
import android.media.MediaPlayer
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.DecimalFormat
import java.util.*

val Context.dataStore by preferencesDataStore(name = "ride_history_prefs")
val HISTORY_KEY = stringPreferencesKey("ride_history_json")

suspend fun saveRideHistory(context: Context, history: List<RideRequest>) {
    val gson = Gson()
    val json = gson.toJson(history)
    context.dataStore.edit { prefs ->
        prefs[HISTORY_KEY] = json
    }
}

suspend fun loadRideHistory(context: Context): List<RideRequest> {
    val gson = Gson()
    return try {
        val prefs = context.dataStore.data.first()
        val json = prefs[HISTORY_KEY]
        if (json.isNullOrEmpty()) emptyList()
        else {
            val type = object : TypeToken<List<RideRequest>>() {}.type
            gson.fromJson(json, type) ?: emptyList()
        }
    } catch (e: Exception) {
        Log.e("DataStore", "Error loading ride history", e)
        emptyList()
    }
}

suspend fun clearRideHistory(context: Context) {
    try {
        context.dataStore.edit { prefs ->
            prefs.remove(HISTORY_KEY)
        }
    } catch (e: Exception) {
        Log.e("DataStore", "Error clearing ride history", e)
    }
}

data class RideRequest(
    val id: UUID = UUID.randomUUID(),
    val price: Int,
    val pickupLocation: String,
    val destination: String,
    val distance: Double,
    val pickupDistance: Double,
    val tripLength: Double,
    val initialTime: Int = 59
)

class MainActivity : ComponentActivity() {
    private var mediaPlayer: MediaPlayer? = null
    private val distanceFormatter = DecimalFormat("#.# km")

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DummyappleTheme {
                val context = LocalContext.current
                val coroutineScope = rememberCoroutineScope()
                var rideRequests by remember {
                    mutableStateOf(
                        listOf(
                            RideRequest(price = 120, pickupLocation = "Swaroop Nagar", destination = "Bara Bazar", distance = 5.2, pickupDistance = 2.1, tripLength = 5.2, initialTime = 40),
                            RideRequest(price = 150, pickupLocation = "Civil Lines", destination = "Z Square Mall", distance = 3.8, pickupDistance = 1.0, tripLength = 3.8),
                            RideRequest(price = 100, pickupLocation = "IIT Kanpur Gate", destination = "Kanpur Central", distance = 12.5, pickupDistance = 2.7, tripLength = 12.5, initialTime = 50),
                            RideRequest(price = 180, pickupLocation = "Kakadeo", destination = "Allen Zoo", distance = 7.0, pickupDistance = 3.2, tripLength = 7.0),
                            RideRequest(price = 90, pickupLocation = "Gumti No. 5", destination = "Naveen Market", distance = 2.1, pickupDistance = 0.9, tripLength = 2.1)
                        )
                    )
                }
                var rideHistory by remember { mutableStateOf(listOf<RideRequest>()) }
                var showHistory by remember { mutableStateOf(false) }

                LaunchedEffect(Unit) {
                    rideHistory = loadRideHistory(context)
                }

                fun playSound(resId: Int) {
                    try {
                        mediaPlayer?.release()
                        mediaPlayer = MediaPlayer.create(context, resId)
                        mediaPlayer?.setOnCompletionListener {
                            it.release()
                            mediaPlayer = null
                        }
                        mediaPlayer?.start()
                    } catch (e: Exception) {
                        Log.e("MediaPlayer", "Sound play error for resource ID: $resId", e)
                    }
                }

                fun addToHistory(ride: RideRequest) {
                    val updatedHistory = listOf(ride) + rideHistory
                    rideHistory = updatedHistory
                    coroutineScope.launch {
                        saveRideHistory(context, updatedHistory)
                    }
                }

                fun clearHistoryAndState() {
                    coroutineScope.launch {
                        clearRideHistory(context)
                        rideHistory = emptyList()
                    }
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    topBar = {
                        CenterAlignedTopAppBar(
                            title = { Text(if (showHistory) "Accepted Rides History" else "Incoming Ride Requests") },
                            actions = {
                                if (!showHistory) {
                                    IconButton(onClick = { showHistory = true }) {
                                        Icon(Icons.Filled.History, contentDescription = "History")
                                    }
                                }
                            },
                            navigationIcon = {
                                if (showHistory) {
                                    IconButton(onClick = { showHistory = false }) {
                                        Icon(
                                            painter = painterResource(id = android.R.drawable.ic_menu_revert),
                                            contentDescription = "Back"
                                        )
                                    }
                                }
                            }
                        )
                    }
                ) { innerPadding ->
                    if (showHistory) {
                        Column(
                            modifier = Modifier
                                .padding(innerPadding)
                                .padding(8.dp)
                                .fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { clearHistoryAndState() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFF44336),
                                    contentColor = Color.White
                                )
                            ) {
                                Text("Clear History", fontSize = 18.sp)
                            }
                            if (rideHistory.isEmpty()) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("No accepted rides yet.", fontSize = 18.sp)
                                }
                            } else {
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(rideHistory, key = { it.id }) { acceptedRide ->
                                        Card(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .animateContentSize(),
                                            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                                        ) {
                                            Column(
                                                Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    "${acceptedRide.pickupLocation} → ${acceptedRide.destination}",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 18.sp
                                                )
                                                Row(
                                                    Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        "Pickup: ${distanceFormatter.format(acceptedRide.pickupDistance)}",
                                                        fontSize = 15.sp
                                                    )
                                                    Text(
                                                        "Trip: ${distanceFormatter.format(acceptedRide.tripLength)}",
                                                        fontSize = 15.sp
                                                    )
                                                }
                                                Text(
                                                    "Fare: ₹${acceptedRide.price}",
                                                    fontSize = 16.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .padding(innerPadding)
                                .padding(8.dp)
                                .fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (rideRequests.isEmpty() && rideHistory.isEmpty()) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("No new ride requests at the moment.", fontSize = 18.sp)
                                }
                            } else if (rideRequests.isEmpty()) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("All current ride requests handled. Check history.", fontSize = 18.sp)
                                }
                            } else {
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(rideRequests.take(3), key = { it.id }) { request ->
                                        RideRequestCard(
                                            request = request,
                                            distanceFormatter = distanceFormatter,
                                            onAccept = {
                                                playSound(context.resources.getIdentifier("ride_accepted", "raw", context.packageName))
                                                addToHistory(request)
                                                rideRequests = rideRequests.filterNot { it.id == request.id }
                                            },
                                            onReject = {
                                                playSound(context.resources.getIdentifier("ride_rejected", "raw", context.packageName))
                                                rideRequests = rideRequests.filterNot { it.id == request.id }
                                            },
                                            onTimeout = {
                                                playSound(context.resources.getIdentifier("beep", "raw", context.packageName))
                                                rideRequests = rideRequests.filterNot { it.id == request.id }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        mediaPlayer?.release()
        mediaPlayer = null
    }
}

@Composable
fun RideRequestCard(
    request: RideRequest,
    distanceFormatter: DecimalFormat,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onTimeout: () -> Unit
) {
    var remainingTime by remember(request.id) { mutableStateOf(request.initialTime) }
    var isTimedOut by remember(request.id) { mutableStateOf(false) }

    LaunchedEffect(key1 = request.id, key2 = isTimedOut) {
        if (!isTimedOut && remainingTime > 0) {
            while (remainingTime > 0) {
                delay(1000L)
                remainingTime--
            }
            if (remainingTime == 0 && !isTimedOut) {
                isTimedOut = true
                onTimeout()
            }
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .animateContentSize(),
        shape = MaterialTheme.shapes.medium,
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(0.6f)) {
                    Text(
                        "From: ${request.pickupLocation}",
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 17.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "To: ${request.destination}",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(0.4f)) {
                    Text(
                        "Pickup: ${distanceFormatter.format(request.pickupDistance)}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp)
                    )
                    Text(
                        "Trip: ${distanceFormatter.format(request.tripLength)}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp)
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "₹${request.price}",
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp)
                )
                CircularTimer(
                    totalTime = request.initialTime,
                    currentTime = remainingTime,
                    modifier = Modifier.size(40.dp)
                )
            }

            if (!isTimedOut && remainingTime > 0) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { if (!isTimedOut) onAccept() },
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        contentPadding = PaddingValues(vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF4CAF50),
                            contentColor = Color.White
                        )
                    ) { Text("Accept", fontSize = 16.sp) }
                    Button(
                        onClick = { if (!isTimedOut) onReject() },
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        contentPadding = PaddingValues(vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFF44336),
                            contentColor = Color.White
                        )
                    ) { Text("Reject", fontSize = 16.sp) }
                }
            } else if (isTimedOut) {
                Text(
                    "Request Timed Out",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp),
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }
    }
}

@Composable
fun CircularTimer(
    totalTime: Int,
    currentTime: Int,
    modifier: Modifier = Modifier
) {
    val progress = if (totalTime > 0) currentTime.toFloat() / totalTime.toFloat() else 0f
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(
            progress = { 1f },
            color = Color(0xFFE0E0E0),
            strokeWidth = 4.dp,
            modifier = Modifier.fillMaxSize()
        )
        CircularProgressIndicator(
            progress = { progress },
            color = if (currentTime < totalTime * 0.25 && currentTime > 0) Color.Red else Color(0xFF22B573),
            strokeWidth = 4.dp,
            modifier = Modifier.fillMaxSize()
        )
        Text(
            text = "$currentTime",
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun DummyappleTheme(
    useDarkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (useDarkTheme) {
        androidx.compose.material3.darkColorScheme()
    } else {
        androidx.compose.material3.lightColorScheme()
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography(
            headlineSmall = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.SemiBold),
            titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
            titleMedium = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
            titleSmall = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Normal),
            bodyLarge = TextStyle(fontSize = 17.sp),
            bodyMedium = TextStyle(fontSize = 16.sp),
            labelLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium)
        ),
        shapes = Shapes(
            small = RoundedCornerShape(4.dp),
            medium = RoundedCornerShape(8.dp),
            large = RoundedCornerShape(12.dp)
        ),
        content = content
    )
}