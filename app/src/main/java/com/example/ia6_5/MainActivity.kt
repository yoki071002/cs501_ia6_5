package com.example.ia6_5

import android.Manifest
import android.annotation.SuppressLint
import android.location.Address
import android.location.Geocoder
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.android.gms.location.LocationServices
import com.google.maps.android.compose.*
import com.google.android.gms.maps.model.*
import kotlinx.coroutines.launch
import java.util.*
import com.example.ia6_5.ui.theme.Ia6_5Theme
import com.google.android.gms.maps.CameraUpdateFactory

data class MapPoint(val latLng: LatLng, val address: String)

class MainActivity : ComponentActivity() {
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent{
            Ia6_5Theme { LocationMapUI() }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@SuppressLint("MissingPermission")
@Composable
fun LocationMapUI() {
    val context = LocalContext.current
    var hasPermission by remember { mutableStateOf(false) }
    var userLocation by remember { mutableStateOf<LatLng?>(null) }
    var addressText by remember { mutableStateOf("Tap map to get address") }
    var customMarkers by remember { mutableStateOf(listOf<MapPoint>()) }
    val cam = rememberCameraPositionState()
    val scope = rememberCoroutineScope()

    val permissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            hasPermission = granted
            if (granted) {
                val fused = LocationServices.getFusedLocationProviderClient(context)
                fused.lastLocation.addOnSuccessListener { loc ->
                    loc?.let {
                        val latlng = LatLng(it.latitude, it.longitude)
                        userLocation = latlng

                        scope.launch {
                            cam.position = CameraPosition.fromLatLngZoom(latlng, 16f)
                        }

                        fetchAddress(context, it.latitude, it.longitude) { result ->
                            addressText = result
                        }
                    }
                }
            }
        }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    LaunchedEffect(userLocation) {
        userLocation?.let { loc ->
            cam.animate(CameraUpdateFactory.newLatLngZoom(loc, 16f))
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (hasPermission) {
            GoogleMap(
                modifier = Modifier.fillMaxSize(),
                cameraPositionState = cam,
                properties = MapProperties(
                    isMyLocationEnabled = true
                ),
                onMapClick = { latlng ->
                    fetchAddress(context, latlng.latitude, latlng.longitude) { addr ->
                        addressText = addr
                        customMarkers = customMarkers + MapPoint(latlng, addr)
                    }
                }
            ) {
                userLocation?.let { loc ->
                    Marker(
                        state = MarkerState(loc),
                        title = "Current Location"
                    )
                }
                customMarkers.forEach {
                    Marker(
                        state = MarkerState(it.latLng),
                        title = it.address
                    )
                }
            }
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
            ) {
                Text(addressText, style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            Text(
                text = "Awaiting location permission...",
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
fun fetchAddress(
    context: android.content.Context,
    lat: Double,
    lng: Double,
    onResult: (String) -> Unit
) {
    val geocoder = Geocoder(context, Locale.getDefault())
    geocoder.getFromLocation(
        lat,
        lng,
        1,
        object : Geocoder.GeocodeListener {
            override fun onGeocode(addresses: MutableList<Address?>) {
                if (addresses.isNotEmpty()) {
                    val addr = addresses[0]
                    val line = addr?.getAddressLine(0) ?: "Unknown"
                    onResult(line)
                } else {
                    onResult("No address found")
                }
            }
        }
    )
}