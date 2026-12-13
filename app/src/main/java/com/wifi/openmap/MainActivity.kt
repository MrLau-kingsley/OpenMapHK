package com.wifi.openmap

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.wifi.openmap.core.GeoPoint
import com.wifi.openmap.feature.map.MapScreen
import com.wifi.openmap.feature.settings.SettingsScreen
import com.wifi.openmap.feature.three.ThreeDScreen
import com.wifi.openmap.ui.theme.OpenMapTheme
import org.maplibre.android.MapLibre

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapLibre.getInstance(this)
        enableEdgeToEdge()
        setContent {
            OpenMapTheme {
                AppRoot()
            }
        }
    }
}

private sealed interface Screen {
    data object Map : Screen
    data object Settings : Screen
    data class Three(val center: GeoPoint, val title: String) : Screen
}

@Composable
private fun AppRoot() {
    var screen by remember { mutableStateOf<Screen>(Screen.Map) }
    var pendingPoint by remember { mutableStateOf<GeoPoint?>(null) }

    when (val current = screen) {
        Screen.Map -> MapScreen(
            pendingPoint = pendingPoint,
            onPendingPointHandled = { pendingPoint = null },
            onOpen3D = { center, title -> screen = Screen.Three(center, title) },
            onOpenSettings = { screen = Screen.Settings },
        )

        Screen.Settings -> SettingsScreen(onBack = { screen = Screen.Map })

        is Screen.Three -> ThreeDScreen(
            center = current.center,
            title = current.title,
            onBack = { screen = Screen.Map },
            onPick = { picked ->
                pendingPoint = picked
                screen = Screen.Map
            },
        )
    }
}