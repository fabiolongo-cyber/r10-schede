package it.r10schede.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.r10schede.AppViewModel
import it.r10schede.Screen
import it.r10schede.data.AppData
import it.r10schede.data.Category
import it.r10schede.data.Scenario
import it.r10schede.ui.theme.categoryColor

@Composable
fun HomeScreen(vm: AppViewModel, data: AppData) {
    var cat by rememberSaveable { mutableStateOf<String?>(null) }
    val list = data.scenarios.filter { cat == null || it.category == cat }

    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("PhotoSupport", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp)
                        Text(
                            "Dove, quando e come scattare · EOS R10 con RF-S 18-150",
                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp,
                        )
                    }
                    FilledTonalIconButton(onClick = { vm.navigate(Screen.Settings) }) {
                        Icon(Icons.Filled.Settings, contentDescription = "Impostazioni")
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("Strumenti")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickAction(Icons.Filled.PhotoCamera, "Misura la luce", Modifier.weight(1f)) { vm.navigate(Screen.Camera()) }
                        QuickAction(Icons.Filled.Calculate, "Calcoli di scatto", Modifier.weight(1f)) { vm.navigate(Screen.Calc()) }
                        QuickAction(Icons.Filled.WbSunny, "Sole e luna", Modifier.weight(1f)) { vm.navigate(Screen.Light()) }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickAction(Icons.Filled.NightsStay, "Cielo notturno", Modifier.weight(1f)) { vm.navigate(Screen.Sky()) }
                        QuickAction(Icons.Filled.Explore, "Trova nel cielo", Modifier.weight(1f)) { vm.navigate(Screen.SkyView()) }
                        QuickAction(Icons.Filled.Place, "Luoghi", Modifier.weight(1f)) { vm.navigate(Screen.Places) }
                    }
                    SectionLabel("Schede per scena: scegli o descrivi a voce", Modifier.padding(top = 8.dp))
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val chips = listOf<Pair<String?, String>>(null to "Tutti") + Category.entries.map { it.key to it.label }
                    for ((key, label) in chips) {
                        FilterChip(
                            selected = cat == key,
                            onClick = { cat = key },
                            label = { Text(label, fontWeight = FontWeight.SemiBold) },
                            shape = RoundedCornerShape(20.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                }
            }
            items(list, key = { it.id }) { sc ->
                ScenarioTile(sc) { vm.openCard(sc.id) }
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(110.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.background))),
        )
        ExtendedFloatingActionButton(
            onClick = { vm.openListen(ask = false) },
            icon = { Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(26.dp)) },
            text = { Text("Descrivi la scena", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(32.dp),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 22.dp).height(64.dp),
        )
    }
}

/** Riquadro della griglia: foto, numero dello scenario, categoria e titolo sopra una sfumatura scura. */
@Composable
private fun ScenarioTile(sc: Scenario, onClick: () -> Unit) {
    val cat = Category.of(sc.category)
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(0.78f)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
    ) {
        AssetImage(sc.photo.file, contentDescription = sc.title, modifier = Modifier.fillMaxSize(), maxWidth = 480)
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.25f),
                    0.35f to Color.Transparent,
                    0.55f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.88f),
                ),
            ),
        )
        NumberBadge(sc, Modifier.align(Alignment.TopStart).padding(10.dp))
        Column(Modifier.align(Alignment.BottomStart).padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // sulla foto scura si usano i colori di categoria della variante scura
                Box(Modifier.size(8.dp).background(categoryColor(cat, true), CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(cat.label.uppercase(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
            }
            Text(
                sc.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 20.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp),
            )
        }
    }
}

/** Accesso rapido agli strumenti: icona su riquadro colorato con etichetta. */
@Composable
private fun QuickAction(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
        Text(
            label, color = MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp),
        )
    }
}

/** Numero dello scenario (01-35) in un badge bianco. */
@Composable
fun NumberBadge(sc: Scenario, modifier: Modifier = Modifier) {
    Text(
        sc.number(),
        modifier = modifier
            .background(Color.White, RoundedCornerShape(10.dp))
            .padding(horizontal = 9.dp, vertical = 3.dp),
        color = Color(0xFF0F1419), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp,
    )
}
