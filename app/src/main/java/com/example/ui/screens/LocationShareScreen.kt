package com.example.ui.screens

import android.annotation.SuppressLint
import android.location.Geocoder
import android.location.Location
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShareLocation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CoralRose
import com.example.ui.theme.HotPinkAccent
import com.example.ui.theme.OledBlack
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale

@SuppressLint("MissingPermission")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationShareScreen(
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onSendLocation: (latitude: Double, longitude: Double, address: String?, isLive: Boolean, durationMinutes: Int) -> Unit,
) {
    val context = LocalContext.current
    var currentLocation by remember { mutableStateOf<Location?>(null) }
    var resolvedAddress by remember { mutableStateOf<String?>(null) }
    var nearbyPlaces by remember { mutableStateOf<List<String>>(emptyList()) }
    var isFetching by remember { mutableStateOf(true) }
    var fetchError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        isFetching = true
        fetchError = null
        try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val cts = CancellationTokenSource()
            val freshLoc = runCatching {
                client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token).await()
            }.getOrNull() ?: client.lastLocation.await()

            if (freshLoc == null) {
                fetchError = "Unable to acquire GPS fix. Make sure device Location is enabled."
            } else {
                currentLocation = freshLoc
                val addresses = withContext(Dispatchers.IO) {
                    runCatching {
                        @Suppress("DEPRECATION")
                        val list = Geocoder(context, Locale.getDefault())
                            .getFromLocation(freshLoc.latitude, freshLoc.longitude, 5)
                        list?.mapNotNull { addr ->
                            listOfNotNull(addr.featureName, addr.subLocality, addr.locality, addr.adminArea)
                                .distinct()
                                .joinToString(", ")
                                .takeIf { it.isNotBlank() }
                        }.orEmpty()
                    }.getOrNull().orEmpty()
                }
                resolvedAddress = addresses.firstOrNull() ?: String.format(Locale.US, "%.5f, %.5f", freshLoc.latitude, freshLoc.longitude)
                nearbyPlaces = addresses.drop(1).ifEmpty {
                    listOf(
                        "Nearby Area / Street",
                        "Local Community Hub",
                        "City Central Point"
                    )
                }
            }
        } catch (e: Exception) {
            fetchError = e.localizedMessage ?: "Location lookup failed."
        } finally {
            isFetching = false
        }
    }

    Scaffold(
        containerColor = OledBlack,
        topBar = {
            TopAppBar(
                title = { Text("Send location", color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(id = R.string.cd_back),
                            tint = Color.White,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { /* Search action */ }) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search",
                            tint = Color.White,
                        )
                    }
                    IconButton(onClick = {
                        isFetching = true
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh location",
                            tint = Color.White,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF111B21)),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(OledBlack),
        ) {
            // Top Map Preview Section matching reference image
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .background(Color(0xFF0B141A)),
                contentAlignment = Alignment.Center,
            ) {
                // Simulated dark map grid lines and roads
                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Box(modifier = Modifier.width(80.dp).height(3.dp).background(Color.White.copy(alpha = 0.12f)))
                        Box(modifier = Modifier.width(120.dp).height(3.dp).background(Color.White.copy(alpha = 0.12f)))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Box(modifier = Modifier.width(100.dp).height(3.dp).background(Color.White.copy(alpha = 0.12f)))
                        Box(modifier = Modifier.width(70.dp).height(3.dp).background(Color.White.copy(alpha = 0.12f)))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Box(modifier = Modifier.width(150.dp).height(3.dp).background(Color.White.copy(alpha = 0.12f)))
                        Box(modifier = Modifier.width(60.dp).height(3.dp).background(Color.White.copy(alpha = 0.12f)))
                    }
                }

                // Google watermark at bottom-left
                Text(
                    text = "Google",
                    color = Color.White.copy(alpha = 0.5f),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp),
                )

                // Top-left expand map icon
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF1F2C34),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(16.dp)
                        .size(42.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }

                // Top-right my location button
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF1F2C34),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .size(42.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = null,
                            tint = HotPinkAccent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                // Center Map Pin Marker
                Surface(
                    shape = CircleShape,
                    color = CoralRose,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }

            // Bottom Scrollable List matching reference image
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color(0xFF111B21)),
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                // Share live location option
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isSubmitting) {
                                val loc = currentLocation
                                if (loc != null) {
                                    onSendLocation(loc.latitude, loc.longitude, resolvedAddress, true, 15)
                                }
                            }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = HotPinkAccent.copy(alpha = 0.18f),
                            modifier = Modifier.size(42.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.ShareLocation,
                                    contentDescription = null,
                                    tint = HotPinkAccent,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Share live location",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = Color.White,
                            )
                            Text(
                                text = "Share real-time location with friends",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.65f),
                            )
                        }
                    }
                }

                // Section header: Nearby places
                item {
                    Text(
                        text = "Nearby places",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = HotPinkAccent,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                    )
                }

                if (isFetching) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(color = HotPinkAccent, modifier = Modifier.size(24.dp))
                                Text(
                                    text = stringResource(id = R.string.location_fetching),
                                    color = Color.White.copy(alpha = 0.8f),
                                )
                            }
                        }
                    }
                } else if (fetchError != null) {
                    item {
                        Text(
                            text = fetchError!!,
                            color = CoralRose,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(20.dp),
                        )
                    }
                } else {
                    // Send your current location item
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isSubmitting) {
                                    val loc = currentLocation
                                    if (loc != null) {
                                        onSendLocation(loc.latitude, loc.longitude, resolvedAddress, false, 0)
                                    }
                                }
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                                .testTag("confirm_send_location"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = HotPinkAccent,
                                modifier = Modifier.size(24.dp),
                            )
                            Spacer(modifier = Modifier.width(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Send your current location",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    color = Color.White,
                                )
                                Text(
                                    text = resolvedAddress ?: "Accurate to ${currentLocation?.accuracy?.toInt() ?: 15} meters",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.65f),
                                )
                            }
                        }
                    }

                    // Nearby places items
                    items(nearbyPlaces) { place ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isSubmitting) {
                                    val loc = currentLocation
                                    if (loc != null) {
                                        onSendLocation(loc.latitude, loc.longitude, place, false, 0)
                                    }
                                }
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(24.dp),
                            )
                            Spacer(modifier = Modifier.width(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = place,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = Color.White,
                                )
                                Text(
                                    text = "Nearby location",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.6f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
