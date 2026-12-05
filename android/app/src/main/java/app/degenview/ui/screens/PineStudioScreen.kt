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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.degenview.data.PineScriptItem
import app.degenview.ui.theme.DegenViewColors

private val BUNDLED_SCRIPTS = listOf(
    PineScriptItem(
        name = "EMA Cross 20/50",
        code = """//@version=6
indicator("EMA Cross 20/50", overlay=true)
fast = ta.ema(close, 20)
slow = ta.ema(close, 50)
plot(fast, "EMA 20", color=color.orange)
plot(slow, "EMA 50", color=color.aqua)
plotshape(ta.crossover(fast, slow), style=shape.triangleup, color=color.green)""",
    ),
    PineScriptItem(
        name = "RSI 14",
        code = """//@version=6
indicator("RSI 14", overlay=false)
r = ta.rsi(close, 14)
plot(r, "RSI", color=color.purple)
hline(70, "Overbought", color=color.red)
hline(30, "Oversold", color=color.green)""",
    ),
    PineScriptItem(
        name = "Bollinger 20",
        code = """//@version=6
indicator("Bollinger Bands", overlay=true)
[mid, upper, lower] = ta.bb(close, 20, 2.0)
plot(upper, color=color.blue)
plot(mid, color=color.orange)
plot(lower, color=color.blue)""",
    ),
)

@Composable
fun PineStudioScreen(
    onApplyPreset: (String) -> Unit,
) {
    var selectedName by remember { mutableStateOf(BUNDLED_SCRIPTS.first().name) }
    var codeText by remember { mutableStateOf(BUNDLED_SCRIPTS.first().code) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DegenViewColors.Background)
            .padding(16.dp)
    ) {
        Text(
            text = "Pine Studio v6",
            color = DegenViewColors.TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Éditeur Pine Script local · Modèles intégrés",
            color = DegenViewColors.TextSecondary,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(10.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(BUNDLED_SCRIPTS) { script ->
                val active = script.name == selectedName
                Text(
                    text = script.name,
                    color = if (active) DegenViewColors.TextPrimary else DegenViewColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (active) DegenViewColors.Accent else DegenViewColors.SurfaceVariant)
                        .clickable {
                            selectedName = script.name
                            codeText = script.code
                            statusMessage = null
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = codeText,
            onValueChange = { codeText = it },
            textStyle = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                color = DegenViewColors.TextPrimary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "▶ Appliquer au graphique",
                color = DegenViewColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(DegenViewColors.Accent)
                    .clickable {
                        onApplyPreset(selectedName)
                        statusMessage = "Indicateur « $selectedName » activé sur le graphique."
                    }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }

        statusMessage?.let { msg ->
            Spacer(Modifier.height(8.dp))
            Text(text = msg, color = DegenViewColors.Bullish, fontSize = 12.sp)
        }
    }
}
