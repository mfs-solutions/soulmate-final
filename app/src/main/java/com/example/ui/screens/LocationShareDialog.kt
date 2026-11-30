package com.example.ui.screens

import android.annotation.SuppressLint
import android.location.Geocoder
import android.location.Location
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.ShareLocation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.R
import com.example.ui.theme.CoralRose
import com.example.ui.theme.HotPinkAccent
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale

@SuppressLint("MissingPermission")
@Composable
fun LocationShareDialog(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSendLocation: (latitude: Double, longitude: Double, address: String?, isLive: Boolean, durationMinutes: Int) -> Unit,
) {
    val context = LocalContext.current
    var currentLocation by remember { mutableStateOf<Location?>(null) }
    var resolvedAddress by remember { mutableStateOf<String?>(null) }
    var isFetching by remember { mutableStateOf(true) }
    var fetchError by remember { mutableStateOf<String?>(null) }
    var shareModeLive by remember { mutableStateOf(false) }
    var durationMinutes by remember { mutableIntStateOf(15) }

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
                resolvedAddress = withContext(Dispatchers.IO) {
                    runCatching {
                        @Suppress("DEPRECATION")
                        val list = Geocoder(context, Locale.getDefault())
                            .getFromLocation(freshLoc.latitude, freshLoc.longitude, 1)
                        val addr = list?.firstOrNull()
                        listOfNotNull(addr?.featureName, addr?.locality, addr?.adminArea)
                            .distinct()
                            .joinToString(", ")
                            .takeIf { it.isNotBlank() }
                    }.getOrNull()
                }
            }
        } catch (e: Exception) {
            fetchError = e.localizedMessage ?: "Location lookup failed."
        } finally {
            isFetching = false
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        icon = {
            Icon(
                imageVector = if (shareModeLive) Icons.Rounded.ShareLocation else Icons.Rounded.MyLocation,
                contentDescription = null,
                tint = HotPinkAccent,
            )
        },
        title = { Text(stringResource(id = R.string.location_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isFetching) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            color = HotPinkAccent,
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                        )
                        Text(stringResource(id = R.string.location_fetching))
                    }
                } else if (fetchError != null) {
                    Text(
                        text = fetchError!!,
                        color = CoralRose,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else if (currentLocation != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF1A1A22),
                        border = BorderStroke(1.dp, Color(0xFF2D2D38)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = HotPinkAccent,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = resolvedAddress ?: String.format(
                                        Locale.US,
                                        "%.5f, %.5f",
                                        currentLocation!!.latitude,
                                        currentLocation!!.longitude,
                                    ),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = Color.White,
                                )
                                Text(
                                    text = "Accuracy ±${currentLocation!!.accuracy.toInt()}m",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF9898A2),
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedButton(
                            onClick = { shareModeLive = false },
                            border = BorderStroke(
                                1.dp,
                                if (!shareModeLive) HotPinkAccent else MaterialTheme.colorScheme.outline,
                            ),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(id = R.string.location_current))
                        }
                        OutlinedButton(
                            onClick = { shareModeLive = true },
                            border = BorderStroke(
                                1.dp,
                                if (shareModeLive) HotPinkAccent else MaterialTheme.colorScheme.outline,
                            ),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(id = R.string.location_live))
                        }
                    }

                    if (shareModeLive) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(id = R.string.location_live_duration),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        listOf(15 to "15 minutes", 60 to "1 hour", 480 to "8 hours").forEach { (mins, label) ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { durationMinutes = mins }
                                    .padding(vertical = 2.dp),
                            ) {
                                RadioButton(
                                    selected = durationMinutes == mins,
                                    onClick = { durationMinutes = mins },
                                    colors = RadioButtonDefaults.colors(selectedColor = HotPinkAccent),
                                )
                                Text(text = label, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val loc = currentLocation ?: return@Button
                    onSendLocation(loc.latitude, loc.longitude, resolvedAddress, shareModeLive, durationMinutes)
                },
                enabled = currentLocation != null && !isFetching && !isSubmitting,
                colors = ButtonDefaults.buttonColors(containerColor = HotPinkAccent),
                modifier = Modifier.testTag("confirm_send_location"),
            ) {
                Text(
                    text = if (shareModeLive) {
                        stringResource(id = R.string.location_action_share_live)
                    } else {
                        stringResource(id = R.string.location_action_send_current)
                    },
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text(stringResource(id = R.string.crop_cancel))
            }
        },
    )
}
