package app.degenview.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Paramètres",
            color = DegenViewColors.TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )

        SettingsToggleRow(
            title = "Thème sombre",
            subtitle = "Interface TradingView Dark / Light",
            checked = settings.darkTheme,
            onCheckedChange = { onUpdateSettings(settings.copy(darkTheme = it)) },
        )

        SettingsToggleRow(
            title = "Actualisation Live (1s)",
            subtitle = "Met à jour les bougies et le prix chaque seconde",
            checked = settings.autoRefresh1s,
            onCheckedChange = { onUpdateSettings(settings.copy(autoRefresh1s = it)) },
        )

        SettingsToggleRow(
            title = "Afficher la grille",
            subtitle = "Lignes horizontales et verticales sur le graphique",
            checked = settings.showGrid,
            onCheckedChange = { onUpdateSettings(settings.copy(showGrid = it)) },
        )

        SettingsToggleRow(
            title = "Afficher le volume",
            subtitle = "Histogramme de volume en bas du graphique",
            checked = settings.showVolume,
            onCheckedChange = { onUpdateSettings(settings.copy(showVolume = it)) },
        )

        SettingsToggleRow(
            title = "Ligne du dernier prix",
            subtitle = "Ligne pointillée au niveau du prix actuel",
            checked = settings.showLastPriceLine,
            onCheckedChange = { onUpdateSettings(settings.copy(showLastPriceLine = it)) },
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(DegenViewColors.Surface)
                .padding(14.dp)
        ) {
            Text(
                text = "Type de graphique",
                color = DegenViewColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChartType.entries.forEach { type ->
                    val selected = settings.chartType == type
                    Text(
                        text = type.label,
                        color = if (selected) DegenViewColors.TextPrimary else DegenViewColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) DegenViewColors.Accent else DegenViewColors.SurfaceVariant)
                            .clickable { onUpdateSettings(settings.copy(chartType = type)) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(DegenViewColors.Surface)
                .padding(14.dp)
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
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(DegenViewColors.Surface)
            .padding(horizontal = 14.dp, vertical = 10.dp),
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
