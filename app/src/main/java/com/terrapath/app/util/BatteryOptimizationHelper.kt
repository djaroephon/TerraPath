package com.terrapath.app.util

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

data class BackgroundProtectionStatus(
    val hasFineLocation: Boolean,
    val hasBackgroundLocation: Boolean,
    val isBatteryUnrestricted: Boolean
) {
    val isFullyProtected: Boolean
        get() = hasFineLocation && hasBackgroundLocation && isBatteryUnrestricted
}

object BatteryOptimizationHelper {

    fun inspectStatus(context: Context): BackgroundProtectionStatus {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val hasBackground = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            hasFine
        }

        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isUnrestricted = pm?.isIgnoringBatteryOptimizations(context.packageName) ?: true

        return BackgroundProtectionStatus(
            hasFineLocation = hasFine,
            hasBackgroundLocation = hasBackground,
            isBatteryUnrestricted = isUnrestricted
        )
    }

    fun buildBatteryOptimizationIntent(context: Context): Intent {
        val directIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        return if (directIntent.resolveActivity(context.packageManager) != null) {
            directIntent
        } else {
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        }
    }

    fun buildAppPermissionsSettingsIntent(context: Context): Intent {
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    }
}
