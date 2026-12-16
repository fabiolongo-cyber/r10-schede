package it.r10schede.ui

import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.r10schede.AppViewModel
import it.r10schede.calc.PhotoCalc
import kotlin.math.roundToInt

/** Luogo usato per i calcoli, con il pulsante per aggiornarlo dal GPS. */
@Composable
fun LocationBar(vm: AppViewModel, modifier: Modifier = Modifier) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var msg by remember { mutableStateOf("") }

    fun save(loc: Location?) {
        if (loc == null) { msg = "Posizione non disponibile: esci all'aperto e riprova, oppure scegli una città in Calcolatori → Ora d'oro."; return }
        val lat = (loc.latitude * 100).roundToInt() / 100.0
        val lon = (loc.longitude * 100).roundToInt() / 100.0
        vm.updateSettings { it.copy(lat = lat, lon = lon, placeName = "Posizione GPS") }
        msg = "Posizione aggiornata."
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) { msg = "Cerco la posizione…"; findLocation(context) { save(it) } }
        else msg = "Senza permesso di posizione si usa il luogo salvato."
    }

    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(settings.placeName, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    "${PhotoCalc.formatDecimal(settings.lat, 2)}, ${PhotoCalc.formatDecimal(settings.lon, 2)}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp,
                )
            }
            OutlinedButton(onClick = {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                    msg = "Cerco la posizione…"; findLocation(context) { save(it) }
                } else launcher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            }) {
                Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Usa GPS")
            }
        }
        if (msg.isNotBlank()) Text(msg, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
    }
}
