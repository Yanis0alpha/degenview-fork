package app.degenview.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.degenview.data.WatchlistGroup
import app.degenview.ui.components.ButtonGroupItem
import app.degenview.ui.components.M3ConnectedButtonGroupRow
import app.degenview.ui.components.M3ExpressiveBackdrop
import app.degenview.ui.theme.DegenViewColors
import app.degenview.ui.theme.LocalUiOpacity

@Composable
fun WatchlistScreen(
    watchlists: List<WatchlistGroup>,
    selectedListId: String,
    currentSymbol: String,
    onSelectList: (String) -> Unit,
    onCreateList: (String) -> Unit,
    onSelectSymbol: (String) -> Unit,
    onAddSymbol: (String) -> Unit,
    onRemoveSymbol: (String) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var showCreateListDialog by remember { mutableStateOf(false) }
    var newListName by remember { mutableStateOf("") }

    val activeList = watchlists.firstOrNull { it.id == selectedListId } ?: watchlists.first()
    val filtered = remember(activeList.symbols, search) {
        if (search.isBlank()) activeList.symbols
        else activeList.symbols.filter { it.contains(search.trim(), ignoreCase = true) }
    }

    if (showCreateListDialog) {
        AlertDialog(
            onDismissRequest = { showCreateListDialog = false },
            title = { Text("Nouvelle liste") },
            text = {
                OutlinedTextField(
                    value = newListName,
                    onValueChange = { newListName = it },
                    singleLine = true,
                    placeholder = { Text("ex: Altcoins, Memecoins, Majors") },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cleaned = newListName.trim()
                        if (cleaned.isNotEmpty()) {
                            onCreateList(cleaned)
                            newListName = ""
                        }
                        showCreateListDialog = false
                    }
                ) { Text("Créer") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateListDialog = false }) { Text("Annuler") }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DegenViewColors.Background)
    ) {
        M3ExpressiveBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text = "Marchés",
                color = DegenViewColors.TextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(12.dp))

            // 1. Modern Material 3 Pill Search Bar
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = DegenViewColors.Surface,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Rechercher",
                        tint = DegenViewColors.TextSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (search.isEmpty()) {
                            Text(
                                text = "Rechercher ou ajouter (ex: PEPEUSDT)",
                                color = DegenViewColors.TextSecondary,
                                fontSize = 14.sp,
                            )
                        }
                        BasicTextField(
                            value = search,
                            onValueChange = { search = it.uppercase() },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = DegenViewColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            cursorBrush = SolidColor(DegenViewColors.Accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (search.isNotBlank()) {
                        if (search.trim() !in activeList.symbols) {
                            Text(
                                text = "+ Ajouter",
                                color = DegenViewColors.OnAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(DegenViewColors.Accent)
                                    .clickable {
                                        onAddSymbol(search.trim())
                                        search = ""
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Effacer",
                            tint = DegenViewColors.TextSecondary,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { search = "" },
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // 2. Separate Watchlists Switcher (M3 Connected Button Group)
            LazyRow(modifier = Modifier.fillMaxWidth()) {
                item {
                    M3ConnectedButtonGroupRow(
                        items = watchlists.map { list ->
                            ButtonGroupItem(
                                label = "${list.name} (${list.symbols.size})",
                                selected = list.id == activeList.id,
                                onClick = { onSelectList(list.id) },
                            )
                        }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // 3. Connected Button-Group Asset List (first rounded top, middle 6.dp, last rounded bottom)
            if (filtered.isEmpty()) {
                Text(
                    text = "Aucun actif dans « ${activeList.name} ». Recherche une paire ci-dessus pour l'ajouter.",
                    color = DegenViewColors.TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 12.dp),
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    itemsIndexed(filtered, key = { _, sym -> "${activeList.id}_$sym" }) { idx, symbol ->
                        val isFirst = idx == 0
                        val isLast = idx == filtered.lastIndex
                        val topR = if (isFirst) 22.dp else 6.dp
                        val botR = if (isLast) 22.dp else 6.dp
                        val itemShape = RoundedCornerShape(
                            topStart = topR,
                            topEnd = topR,
                            bottomStart = botR,
                            bottomEnd = botR,
                        )
                        val isSelected = symbol == currentSymbol

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(itemShape)
                                .background(
                                    if (isSelected) DegenViewColors.AccentContainer.copy(alpha = LocalUiOpacity.current)
                                    else DegenViewColors.Surface.copy(alpha = LocalUiOpacity.current)
                                )
                                .clickable { onSelectSymbol(symbol) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = symbol,
                                    color = if (isSelected) DegenViewColors.OnAccentContainer else DegenViewColors.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "BINANCE · Spot",
                                    color = if (isSelected) DegenViewColors.OnAccentContainer.copy(alpha = 0.75f) else DegenViewColors.TextSecondary,
                                    fontSize = 11.sp,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (isSelected) {
                                    Text(
                                        text = "Actif",
                                        color = DegenViewColors.Bullish,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Retirer",
                                    tint = DegenViewColors.TextSecondary,
                                    modifier = Modifier
                                        .size(19.dp)
                                        .clickable { onRemoveSymbol(symbol) },
                                )
                            }
                        }
                    }
                    item { Spacer(Modifier.height(76.dp)) }
                }
            }
        }

        // 4. Material 3 Expressive FAB to add a new separate Watchlist
        ExtendedFloatingActionButton(
            onClick = { showCreateListDialog = true },
            containerColor = DegenViewColors.Accent,
            contentColor = DegenViewColors.OnAccent,
            shape = RoundedCornerShape(18.dp),
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("Nouvelle liste", fontWeight = FontWeight.Bold) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
        )
    }
}
