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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.degenview.data.PriceAlert
import app.degenview.ui.theme.DegenViewColors
import java.util.UUID

@Composable
fun AlertsScreen(
    currentSymbol: String,
    currentPrice: Double?,
    alerts: List<PriceAlert>,
    onAddAlert: (PriceAlert) -> Unit,
    onToggleAlert: (String) -> Unit,
    onDeleteAlert: (String) -> Unit,
) {
    var priceInput by remember(currentSymbol, currentPrice) {
        mutableStateOf(currentPrice?.let { String.format("%.2f", it) } ?: "")
    }
    var above by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DegenViewColors.Background)
            .padding(16.dp)
    ) {
        Text(
            text = "Alertes de prix",
            color = DegenViewColors.TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Les alertes actives s'affichent directement sur le graphique de $currentSymbol.",
            color = DegenViewColors.TextSecondary,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = priceInput,
                onValueChange = { priceInput = it },
                label = { Text("Prix cible ($currentSymbol)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (above) "≥" else "≤",
                color = DegenViewColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(DegenViewColors.SurfaceVariant)
                    .clickable { above = !above }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
            )
            Text(
                text = "+ Créer",
                color = DegenViewColors.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(DegenViewColors.Accent)
                    .clickable {
                        val target = priceInput.replace(',', '.').toDoubleOrNull()
                        if (target != null && target > 0.0) {
                            onAddAlert(
                                PriceAlert(
                                    id = UUID.randomUUID().toString(),
                                    symbol = currentSymbol,
                                    targetPrice = target,
                                    above = above,
                                )
                            )
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 14.dp),
            )
        }

        Spacer(Modifier.height(16.dp))

        if (alerts.isEmpty()) {
            Text(
                text = "Aucune alerte configurée.",
                color = DegenViewColors.TextSecondary,
                fontSize = 13.sp,
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(alerts, key = { it.id }) { alert ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(DegenViewColors.Surface)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "${alert.symbol} ${if (alert.above) "≥" else "≤"} ${String.format("%.2f", alert.targetPrice)}",
                                color = DegenViewColors.TextPrimary,
                                fontSize = 14.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (alert.enabled) "Active sur le graphique" else "En pause",
                                color = if (alert.enabled) DegenViewColors.Warning else DegenViewColors.TextSecondary,
                                fontSize = 11.sp,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Switch(
                                checked = alert.enabled,
                                onCheckedChange = { onToggleAlert(alert.id) },
                            )
                            Text(
                                text = "Suppr.",
                                color = DegenViewColors.Bearish,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clickable { onDeleteAlert(alert.id) }
                                    .padding(4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
