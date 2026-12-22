package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.JarvisPreferences
import com.example.data.model.SystemTelemetry
import com.example.ui.components.HolographicGlobe
import com.example.ui.components.LiveClockCard
import com.example.ui.components.LocationCard
import com.example.ui.components.NetworkSpeedCard
import com.example.ui.components.PerformanceChartCard
import com.example.ui.components.QuickAccessCard
import com.example.ui.components.SystemStatusCard
import com.example.ui.components.TemperatureFanCard

@Composable
fun SystemTelemetryScreen(
    telemetry: SystemTelemetry,
    preferences: JarvisPreferences,
    onOpenMemory: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenMedia: () -> Unit,
    onOpenMail: () -> Unit,
    onRequestShutdown: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SystemStatusCard(telemetry = telemetry)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HolographicGlobe(
                modifier = Modifier
                    .weight(0.45f)
                    .padding(vertical = 4.dp)
            )
            Column(
                modifier = Modifier.weight(0.55f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LocationCard(locationLabel = preferences.locationLabel)
                LiveClockCard()
            }
        }

        QuickAccessCard(
            onFilesClick = onOpenMemory,
            onSettingsClick = onOpenSettings,
            onBrowserClick = onOpenBrowser,
            onMediaClick = onOpenMedia,
            onMailClick = onOpenMail,
            onShutdownClick = onRequestShutdown
        )

        PerformanceChartCard(history = telemetry.cpuHistory)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TemperatureFanCard(
                temperatureCelsius = telemetry.temperatureCelsius,
                fanPercent = telemetry.fanLoadPercent,
                modifier = Modifier.weight(1f)
            )
            NetworkSpeedCard(
                downloadMbps = telemetry.downloadMbps,
                uploadMbps = telemetry.uploadMbps,
                connected = telemetry.networkConnected,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}
