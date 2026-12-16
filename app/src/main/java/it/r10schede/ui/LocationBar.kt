package it.r10schede.ui

import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.r10schede.AppViewModel
import it.r10schede.calc.PhotoCalc
import it.r10schede.calc.SunCalc
import kotlin.math.roundToInt

/**
 * Luogo usato da tutti i calcoli (sole, luna, cielo, luoghi): GPS, una città dell'elenco o le coordinate.
 * È lo stesso in tutta l'app: cambiandolo qui cambia ovunque.
 */
@Composable
fun LocationBar(vm: AppViewModel, modifier: Modifier = Modifier) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var msg by remember { mutableStateOf("") }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var latText by remember(settings.lat) { mutableStateOf(settings.lat.toString()) }
    var lonText by remember(settings.lon) { mutableStateOf(settings.lon.toString()) }

    fun save(loc: Location?) {
        if (loc == null) { msg = "Posizione non disponibile: esci all'aperto e riprova, oppure scegli una città."; return }
        val lat = (loc.latitude * 100).roundToInt() / 100.0
        val lon = (loc.longitude * 100).roundToInt() / 100.0
        vm.updateSettings { it.copy(lat = lat, lon = lon, placeName = "Posizione GPS") }
        msg = "Posizione aggiornata."
        expanded = false
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) { msg = "Cerco la posizione…"; findLocation(context) { save(it) } }
        else msg = "Senza permesso di posizione puoi scegliere una città o scrivere le coordinate."
    }

    Column(
        modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.large).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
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
                Text("GPS")
            }
            TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Chiudi" else "Cambia") }
        }
        if (msg.isNotBlank()) Text(msg, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        if (expanded) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (c in SunCalc.CITIES) PillChip(c.name, settings.placeName == c.name) {
                    vm.updateSettings { it.copy(lat = c.lat, lon = c.lon, placeName = c.name) }
                    msg = ""
                    expanded = false
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    latText, { latText = it }, label = { Text("Latitudine") }, singleLine = true, modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                OutlinedTextField(
                    lonText, { lonText = it }, label = { Text("Longitudine") }, singleLine = true, modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
            val la = latText.replace(',', '.').toDoubleOrNull()
            val lo = lonText.replace(',', '.').toDoubleOrNull()
            val ok = la != null && lo != null && la in -90.0..90.0 && lo in -180.0..180.0 && (la != settings.lat || lo != settings.lon)
            if (ok) {
                TextButton(onClick = {
                    vm.updateSettings { it.copy(lat = la!!, lon = lo!!, placeName = "Coordinate") }
                    expanded = false
                }) { Text("Usa queste coordinate") }
            }
        }
    }
}
