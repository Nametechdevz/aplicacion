package com.nametech.inventario.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nametech.inventario.data.Item
import com.nametech.inventario.data.ItemStatus
import com.nametech.inventario.data.isProfile
import com.nametech.inventario.domain.Category
import com.nametech.inventario.domain.Stock
import com.nametech.inventario.domain.daysText
import com.nametech.inventario.domain.timeState
import com.nametech.inventario.ui.AppViewModel
import com.nametech.inventario.ui.Nav
import com.nametech.inventario.ui.components.CategoryAvatar
import com.nametech.inventario.ui.components.EmptyState
import com.nametech.inventario.ui.components.ScreenScaffold
import com.nametech.inventario.ui.components.SpacerH
import com.nametech.inventario.ui.components.SpacerW
import com.nametech.inventario.ui.components.timeColor
import com.nametech.inventario.ui.theme.Purple
import com.nametech.inventario.ui.theme.Teal
import com.nametech.inventario.util.Fmt
import com.nametech.inventario.util.openUrl

/** Productos publicados en la tienda web, agrupados por producto (una cuenta junta sus perfiles). */
@Composable
fun StoreScreen(vm: AppViewModel, nav: Nav) {
    val items by vm.items.collectAsState()
    val s by vm.settings.collectAsState()
    val today by vm.today.collectAsState()
    val context = LocalContext.current

    ScreenScaffold(title = "En tienda", onBack = { nav.back() }) { padding ->
        val loaded = items
        if (loaded == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@ScreenScaffold
        }
        val stock = Stock(loaded)
        val units = stock.storeUnits
        // Un grupo por producto: la cuenta (para perfiles) o el producto individual.
        val groups = units
            .groupBy { it.parentId ?: it.id }
            .map { (key, list) -> (loaded.firstOrNull { it.id == key } ?: list.first()) to list.sortedBy { it.createdAt } }
            .sortedBy { it.first.name.lowercase() }
        val totalValue = units.sumOf { it.suggestedPrice }

        if (units.isEmpty()) {
            Box(Modifier.padding(padding)) {
                EmptyState(
                    Icons.Filled.Storefront,
                    "No hay productos en la tienda",
                    "Marque un producto o un perfil como «En tienda» desde su detalle",
                )
            }
            return@ScreenScaffold
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(Purple, Teal)), RoundedCornerShape(20.dp))
                        .padding(20.dp),
                ) {
                    Text("🛒 Publicados en la tienda", color = Color.White.copy(alpha = 0.9f))
                    Text("${units.size}", color = Color.White, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                    Text(
                        "${groups.size} producto(s)" + if (totalValue > 0) " · valor ${Fmt.money(totalValue, s)}" else "",
                        color = Color.White.copy(alpha = 0.9f),
                    )
                }
            }
            items(groups, key = { it.first.id }) { (head, list) ->
                StoreGroupCard(
                    head = head,
                    units = list,
                    stock = stock,
                    today = today,
                    dueSoonDays = s.dueSoonDays,
                    money = { Fmt.money(it, s) },
                    onOpen = { nav.item(it) },
                    onSell = { nav.sell(it) },
                    onRemove = { unit -> vm.launch { vm.repo.setInStore(unit, false) } },
                    onLink = { context.openUrl(it) },
                )
            }
        }
    }
}

@Composable
private fun StoreGroupCard(
    head: Item,
    units: List<Item>,
    stock: Stock,
    today: Long,
    dueSoonDays: Int,
    money: (Double) -> String,
    onOpen: (Long) -> Unit,
    onSell: (Long) -> Unit,
    onRemove: (Item) -> Unit,
    onLink: (String) -> Unit,
) {
    val category = Category.of(head.category)
    val isAccount = units.any { it.isProfile }
    val link = units.firstOrNull { it.storeUrl.isNotBlank() }?.storeUrl ?: head.storeUrl
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        onClick = { onOpen(head.id) },
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryAvatar(category, 48)
                SpacerW(12)
                Column(Modifier.weight(1f)) {
                    Text(
                        head.name + if (head.plan.isNotBlank()) " · ${head.plan}" else "",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(category.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(
                        if (isAccount) "${units.size} perfil(es) en tienda" else "En tienda",
                        style = MaterialTheme.typography.bodySmall,
                        color = Purple,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                val total = units.sumOf { it.suggestedPrice }
                if (total > 0) Text(money(total), fontWeight = FontWeight.Bold)
            }
            if (isAccount) {
                SpacerH(6)
                Text(
                    "En inventario: ${stock.inventoryProfiles(head).size} disponibles · ${stock.soldProfiles(head).size} vendidos",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SpacerH(8)
            units.forEachIndexed { i, unit ->
                if (i > 0 || isAccount) HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (unit.isProfile) unit.profilePin.ifBlank { "Perfil" } else unit.accessUser.ifBlank { "Unidad" },
                            fontWeight = FontWeight.SemiBold,
                        )
                        val days = unit.expirationDate?.minus(today)
                        Text(
                            buildString {
                                if (unit.suggestedPrice > 0) append(money(unit.suggestedPrice)).append(" · ")
                                append(if (days == null) "Sin vencimiento" else "Cuenta: " + daysText(days).lowercase())
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (days == null) MaterialTheme.colorScheme.onSurfaceVariant else timeColor(unit.timeState(today, dueSoonDays)),
                        )
                    }
                    TextButton(onClick = { onRemove(unit) }) { Text("Quitar") }
                    FilledTonalButton(onClick = { onSell(unit.id) }) { Text("Vender") }
                }
            }
            if (link.isNotBlank()) {
                SpacerH(8)
                OutlinedButton(onClick = { onLink(link) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(18.dp)); SpacerW(6); Text("Ver en la tienda")
                }
            }
        }
    }
}
