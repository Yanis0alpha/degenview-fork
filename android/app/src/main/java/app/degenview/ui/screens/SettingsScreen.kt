package app.degenview.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.degenview.data.AppSettings
import app.degenview.data.ChartType
import app.degenview.ui.components.ButtonGroupItem
import app.degenview.ui.components.M3ConnectedButtonGroupRow
import app.degenview.ui.theme.DegenViewColors

@Composable
fun SettingsScreen(
    settings: AppSettings,
    usingRustNativeLib: Boolean,
    onUpdateSettings: (AppSettings) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DegenViewColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = "Paramètres",
            color = DegenViewColors.TextPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(14.dp))

        // Group 1: Connected M3 Expressive Segmented List for Toggles
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            SettingsToggleRow(
                title = "Thème sombre",
                subtitle = "Interface TradingView Dark / Light",
                checked = settings.darkTheme,
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
                onCheckedChange = { onUpdateSettings(settings.copy(darkTheme = it)) },
            )
            SettingsToggleRow(
                title = "Actualisation Live (1s)",
                subtitle = "Met à jour les bougies et le prix chaque seconde",
                checked = settings.autoRefresh1s,
                shape = RoundedCornerShape(6.dp),
                onCheckedChange = { onUpdateSettings(settings.copy(autoRefresh1s = it)) },
            )
            SettingsToggleRow(
                title = "Afficher la grille",
                subtitle = "Lignes horizontales et verticales sur le graphique",
                checked = settings.showGrid,
                shape = RoundedCornerShape(6.dp),
                onCheckedChange = { onUpdateSettings(settings.copy(showGrid = it)) },
            )
            SettingsToggleRow(
                title = "Afficher le volume",
                subtitle = "Histogramme de volume en bas du graphique",
                checked = settings.showVolume,
                shape = RoundedCornerShape(6.dp),
                onCheckedChange = { onUpdateSettings(settings.copy(showVolume = it)) },
            )
            SettingsToggleRow(
                title = "Ligne du dernier prix",
                subtitle = "Prix en direct et compte à rebours sur l'axe",
                checked = settings.showLastPriceLine,
                shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 22.dp, bottomEnd = 22.dp),
                onCheckedChange = { onUpdateSettings(settings.copy(showLastPriceLine = it)) },
            )
        }

        Spacer(Modifier.height(14.dp))

        // Group 2: Chart Type + Engine Info (Connected 2-item group)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 6.dp, bottomEnd = 6.dp))
                    .background(DegenViewColors.Surface)
                    .padding(16.dp)
            ) {
                Text(
                    text = "Type de graphique",
                    color = DegenViewColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(10.dp))
                M3ConnectedButtonGroupRow(
                    items = ChartType.entries.map { type ->
                        ButtonGroupItem(
                            label = type.label,
                            selected = settings.chartType == type,
                            onClick = { onUpdateSettings(settings.copy(chartType = type)) },
                        )
                    }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 22.dp, bottomEnd = 22.dp))
                    .background(DegenViewColors.Surface)
                    .padding(16.dp)
            ) {
                Text(
                    text = "Moteur DegenView",
                    color = DegenViewColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (usingRustNativeLib) "Cœur Rust natif (UniFFI) actif" else "Mode Binance Live HTTPS (Compose)",
                    color = DegenViewColors.Bullish,
                    fontSize = 12.sp,
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    shape: RoundedCornerShape,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(DegenViewColors.Surface)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = DegenViewColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                color = DegenViewColors.TextSecondary,
                fontSize = 11.sp,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
