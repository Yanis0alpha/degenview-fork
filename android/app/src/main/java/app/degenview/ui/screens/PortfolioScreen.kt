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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.degenview.data.ClosedTrade
import app.degenview.data.PaperPosition
import app.degenview.ui.theme.DegenViewColors

@Composable
fun PortfolioScreen(
    balanceUsd: Double,
    currentSymbol: String,
    currentPrice: Double?,
    openPositions: List<PaperPosition>,
    closedTrades: List<ClosedTrade>,
    onOpenOrder: (isLong: Boolean, sizeUsd: Double) -> Unit,
    onClosePosition: (String) -> Unit,
) {
    val totalUnrealized = openPositions.sumOf { pos ->
        val mark = if (pos.symbol == currentSymbol && currentPrice != null) currentPrice else pos.entryPrice
        pos.unrealizedPnl(mark)
    }
    val equity = balanceUsd + totalUnrealized

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DegenViewColors.Background)
            .padding(16.dp)
    ) {
        Text(
            text = "Portfolio & Paper Trading",
            color = DegenViewColors.TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(10.dp))

        // Equity Summary Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(DegenViewColors.Surface)
                .padding(16.dp)
        ) {
            Text("Équité totale (Virtuel)", color = DegenViewColors.TextSecondary, fontSize = 12.sp)
            Text(
                text = String.format("$%,.2f", equity),
                color = DegenViewColors.TextPrimary,
                fontSize = 24.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            val pnlColor = if (totalUnrealized >= 0) DegenViewColors.Bullish else DegenViewColors.Bearish
            Text(
                text = String.format("P&L latent : %+,.2f $  ·  Solde : $%,.2f", totalUnrealized, balanceUsd),
                color = pnlColor,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
            )
        }

        Spacer(Modifier.height(12.dp))

        // Quick Market Order for current symbol
        if (currentPrice != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "▲ Acheter $currentSymbol ($1000)",
                    color = DegenViewColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(DegenViewColors.Bullish)
                        .clickable { onOpenOrder(true, 1000.0) }
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                )
                Text(
                    text = "▼ Vendre $currentSymbol ($1000)",
                    color = DegenViewColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(DegenViewColors.Bearish)
                        .clickable { onOpenOrder(false, 1000.0) }
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
        }

        Text(
            text = "Positions ouvertes (${openPositions.size})",
            color = DegenViewColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(6.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(openPositions, key = { it.id }) { pos ->
                val mark = if (pos.symbol == currentSymbol && currentPrice != null) currentPrice else pos.entryPrice
                val pnl = pos.unrealizedPnl(mark)
                val pnlColor = if (pnl >= 0) DegenViewColors.Bullish else DegenViewColors.Bearish

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(DegenViewColors.Surface)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "${if (pos.isLong) "LONG" else "SHORT"} ${pos.symbol} · $${pos.sizeUsd.toInt()}",
                            color = if (pos.isLong) DegenViewColors.Bullish else DegenViewColors.Bearish,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = String.format("Entrée: %.2f · Actuel: %.2f", pos.entryPrice, mark),
                            color = DegenViewColors.TextSecondary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = String.format("%+.2f $", pnl),
                            color = pnlColor,
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Fermer",
                            color = DegenViewColors.TextPrimary,
                            fontSize = 11.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(DegenViewColors.SurfaceVariant)
                                .clickable { onClosePosition(pos.id) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            if (closedTrades.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Historique (${closedTrades.size})",
                        color = DegenViewColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                items(closedTrades, key = { it.id }) { trade ->
                    val c = if (trade.pnlUsd >= 0) DegenViewColors.Bullish else DegenViewColors.Bearish
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(DegenViewColors.Surface)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${if (trade.isLong) "LONG" else "SHORT"} ${trade.symbol}",
                            color = DegenViewColors.TextPrimary,
                            fontSize = 12.sp,
                        )
                        Text(
                            text = String.format("%+.2f $", trade.pnlUsd),
                            color = c,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
