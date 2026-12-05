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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.degenview.ui.theme.DegenViewColors

@Composable
fun WatchlistScreen(
    watchlist: List<String>,
    currentSymbol: String,
    onSelectSymbol: (String) -> Unit,
    onAddSymbol: (String) -> Unit,
    onRemoveSymbol: (String) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(watchlist, search) {
        if (search.isBlank()) watchlist
        else watchlist.filter { it.contains(search.trim(), ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DegenViewColors.Background)
            .padding(16.dp)
    ) {
        Text(
            text = "Marchés & Watchlist",
            color = DegenViewColors.TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it.uppercase() },
                placeholder = { Text("Rechercher ou ajouter (ex: PEPEUSDT)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            if (search.isNotBlank() && search.trim() !in watchlist) {
                Text(
                    text = "+ Ajouter",
                    color = DegenViewColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(DegenViewColors.Accent)
                        .clickable {
                            onAddSymbol(search.trim())
                            search = ""
                        }
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filtered, key = { it }) { symbol ->
                val isSelected = symbol == currentSymbol
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) DegenViewColors.SurfaceVariant else DegenViewColors.Surface)
                        .clickable { onSelectSymbol(symbol) }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = symbol,
                            color = DegenViewColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "BINANCE · Spot",
                            color = DegenViewColors.TextSecondary,
                            fontSize = 11.sp,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (isSelected) {
                            Text(
                                text = "Actif",
                                color = DegenViewColors.Bullish,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = "✕",
                            color = DegenViewColors.TextSecondary,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .clickable { onRemoveSymbol(symbol) }
                                .padding(4.dp),
                        )
                    }
                }
            }
        }
    }
}
