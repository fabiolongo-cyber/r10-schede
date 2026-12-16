package it.r10schede.ui

import android.Manifest
import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.r10schede.AppViewModel
import it.r10schede.Screen
import it.r10schede.settings.ThemeMode
import it.r10schede.ui.theme.R10Theme

/** Chiede il permesso del microfono (se serve) e poi esegue l'azione. */
typealias MicRequest = (onGranted: () -> Unit) -> Unit

@Composable
fun R10App(vm: AppViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val dark = when (settings.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    val context = LocalContext.current
    val pending = remember { mutableStateOf<(() -> Unit)?>(null) }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val action = pending.value
        pending.value = null
        if (granted) action?.invoke()
        else Toast.makeText(context, "Senza microfono puoi scrivere la scena o usare la lista.", Toast.LENGTH_LONG).show()
    }
    val requestMic: MicRequest = { onGranted ->
        if (vm.hasMicPermission()) onGranted()
        else {
            pending.value = onGranted
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    BackHandler(enabled = vm.stack.size > 1) { vm.back() }

    R10Theme(dark = dark) {
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            val data = vm.data
            if (data == null) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
                return@Box
            }
            when (val s = vm.current) {
                Screen.Home -> HomeScreen(vm, data)
                is Screen.Listen -> ListenScreen(vm, data, s, requestMic)
                is Screen.Card -> CardScreen(vm, data, s)
                is Screen.Guide -> GuideScreen(vm, data, s, requestMic)
                is Screen.Calc -> CalcScreen(vm, s)
                is Screen.Light -> LightScreen(vm, s)
                is Screen.Camera -> CameraScreen(vm, data, s)
                is Screen.Sky -> SkyScreen(vm, s)
                is Screen.SkyView -> SkyViewScreen(vm, s)
                Screen.Places -> PlacesScreen(vm, data)
                Screen.Settings -> SettingsScreen(vm)
                Screen.Credits -> CreditsScreen(vm, data)
            }
        }
    }
}
