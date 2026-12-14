package com.terrapath.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import com.terrapath.app.service.SensorTelemetryManager
import com.terrapath.app.ui.navigation.TerraPathNavHost
import com.terrapath.app.ui.theme.TerraPathTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var sensorTelemetryManager: SensorTelemetryManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            TerraPathTheme {
                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { results ->
                    val locationGranted =
                        results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
                    if (locationGranted) {
                        sensorTelemetryManager.startLiveLocationUpdates()
                    }
                }

                LaunchedEffect(Unit) {
                    val permissions = buildList {
                        add(Manifest.permission.ACCESS_FINE_LOCATION)
                        add(Manifest.permission.ACCESS_COARSE_LOCATION)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }.toTypedArray()
                    permissionLauncher.launch(permissions)
                }

                TerraPathNavHost()
            }
        }
    }
}
