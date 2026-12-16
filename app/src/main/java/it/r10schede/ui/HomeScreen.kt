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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.r10schede.AppViewModel
import it.r10schede.Screen
import it.r10schede.data.AppData
import it.r10schede.data.Category
import it.r10schede.ui.theme.LocalIsDark
import it.r10schede.ui.theme.categoryColor

@Composable
fun HomeScreen(vm: AppViewModel, data: AppData) {
    var cat by rememberSaveable { mutableStateOf<String?>(null) }
    val dark = LocalIsDark.current
    val list = data.scenarios.filter { cat == null || it.category == cat }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("R10 Schede", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text("EOS R10 · RF-S 18-150 · ${data.scenarios.size} scene", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
                IconButton(onClick = { vm.navigate(Screen.Calc()) }) { Icon(Icons.Filled.Calculate, contentDescription = "Calcolatori") }
                IconButton(onClick = { vm.navigate(Screen.Settings) }) { Icon(Icons.Filled.Settings, contentDescription = "Impostazioni") }
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val chips = listOf<Pair<String?, String>>(null to "Tutte") + Category.entries.map { it.key to it.label }
                for ((key, label) in chips) {
                    FilterChip(
                        selected = cat == key,
                        onClick = { cat = key },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                }
            }
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 120.dp)) {
                items(list, key = { it.id }) { sc ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { vm.openCard(sc.id) }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.width(6.dp).height(38.dp).background(categoryColor(Category.of(sc.category), dark), RoundedCornerShape(3.dp)))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(sc.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                sc.settings.take(3).joinToString(" · ") { plain(it.value).split(',', '·', '(', ';').first().trim() },
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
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
