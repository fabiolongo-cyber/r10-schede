package it.r10schede.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.r10schede.AppViewModel
import it.r10schede.Screen

private val LIGHT_TABS = listOf("Ora d'oro e ora blu", "Dove sorgono sole e luna")

/** Sole e luna: orari della luce migliore e direzione di alba, tramonto e luna, per il luogo scelto in alto. */
@Composable
fun LightScreen(vm: AppViewModel, screen: Screen.Light) {
    var tab by rememberSaveable { mutableIntStateOf(screen.tab.coerceIn(0, LIGHT_TABS.lastIndex)) }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Sole e luna", onBack = { vm.back() })
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LIGHT_TABS.forEachIndexed { i, t -> PillChip(t, tab == i) { tab = i } }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            LocationBar(vm)
            // guide nell'elenco CALC_GUIDES: 1 = ora d'oro, 2 = sole e luna
            ToolGuide(CALC_GUIDES[if (tab == 0) 1 else 2])
            if (tab == 0) GoldenTab(vm) else SunMoonTab(vm)
        }
    }
}
