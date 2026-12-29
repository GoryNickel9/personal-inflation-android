package cc.baldeddu.prezzi.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cc.baldeddu.prezzi.TrackerState
import cc.baldeddu.prezzi.domain.*

@Composable
internal fun BasketScreen(
    state: TrackerState, refresh: () -> Unit, delete: (Product) -> Unit, add: (Product?) -> Unit,
    focus: Product?, trend: Boolean, onTab: (Boolean) -> Unit, back: () -> Unit,
) {
    var deleteId by rememberSaveable { mutableStateOf<Int?>(null) }
    val toDelete = state.data.products.firstOrNull { it.id == deleteId }
    if (toDelete != null) AlertDialog(onDismissRequest = { deleteId = null },
        title = { Text("Rimuovere il prodotto?") },
        text = { Text("${toDelete.label} e tutti i suoi prezzi saranno rimossi anche dal sito. L’operazione non si può annullare.") },
        confirmButton = { TextButton(onClick = { delete(toDelete); deleteId = null }, enabled = !state.busy) { Text("Rimuovi") } },
        dismissButton = { TextButton(onClick = { deleteId = null }) { Text("Annulla") } })
    val data = state.data
    LazyColumn(Modifier.widthIn(max = 760.dp).fillMaxSize(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (focus != null) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = back) { Text("‹ Torna al confronto") }
                    TextButton(onClick = { onTab(false) }) { Text("Tutto il paniere") }
                }
            }
        } else {
            item {
                PageHeading("Il tuo paniere", productCount(data.products.size) + " · " +
                    if (data.observations.size == 1) "1 prezzo registrato" else "${data.observations.size} prezzi registrati")
            }
            if (data.products.isNotEmpty()) item {
                Tabs(listOf("Prodotti", "Andamento"), if (trend) 1 else 0) { onTab(it == 1) }
            }
        }
        item { StatusMessages(state, refresh) }
        if (state.hasData) {
            if (data.products.isEmpty()) item { EmptyBasket { add(null) } }
            else if (trend) item { BasketChart(data) }
            else {
                items(if (focus == null) data.products else listOf(focus), key = { it.id }) { product ->
                    ProductCard(product, data, !state.busy, focus != null, { add(product) }) { deleteId = product.id }
                }
                item { Text("La percentuale confronta gli ultimi due acquisti per data e ordine di registrazione.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        item { MethodNote() }
    }
}

@Composable
private fun BasketChart(data: TrackerData) {
    var chained by rememberSaveable { mutableStateOf(false) }
    val trends = remember(data) { basketTrends(data) }
    val points = if (chained) trends.chained else trends.matched
    val annual = if (chained) yearOverYear(points, basket = true) else trends.annual
    val excluded = remember(data) {
        val known = data.observations.mapTo(mutableSetOf()) { it.productId }
        data.products.filterNot { it.id in known }
    }
    Surface(shape = MaterialTheme.shapes.medium) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Andamento del paniere", style = MaterialTheme.typography.titleLarge)
            points.lastOrNull()?.let { last ->
                Text("${euro(last.priceCents)} al ${day(last.date)} · ${productCount(last.productCount)}",
                    style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                Text("Dall’inizio · ${percent(last.changePercent)} · ${signedEuro(last.priceChangeCents)}")
                if (!chained) Text("Dal ${day(points.first().date)} su ${productCount(points.first().productCount)}",
                    style = MaterialTheme.typography.bodySmall)
                if (annual != null) {
                    Text("Su base annua · ${percent(annual.percent)} · ${signedEuro(annual.differenceCents)}")
                    Text("Dal ${day(annual.target)}" + (annual.matchedCount?.let { " su ${productCount(it)}" } ?: "") +
                        if (annual.priorDate < annual.target) " con dati al ${day(annual.priorDate)}" else "",
                        style = MaterialTheme.typography.bodySmall)
                } else Text("Per il confronto annuo serve almeno un anno di storico.", style = MaterialTheme.typography.bodySmall)
            }
            PriceChart(points, basket = true)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Indice concatenato", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Switch(checked = chained, onCheckedChange = { chained = it },
                    modifier = Modifier.semantics { contentDescription = "Usa indice concatenato" })
            }
            Text(if (chained) "L’indice combina le variazioni fra date consecutive. Ogni prodotto entra nel confronto dalla data successiva al primo prezzo."
                else "Il totale usa l’ultimo prezzo noto. Le variazioni considerano solo i prodotti con un prezzo a entrambe le date.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (excluded.isNotEmpty()) Text("Senza prezzi " + excluded.joinToString { it.label }, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ProductCard(product: Product, data: TrackerData, enabled: Boolean, focused: Boolean,
    add: () -> Unit, delete: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(focused) }
    var historyExpanded by rememberSaveable { mutableStateOf(false) }
    var unitBasis by rememberSaveable { mutableStateOf(false) }
    val entries = remember(data, product.id) { data.entries(product.id) }
    val points = remember(product, entries, unitBasis) { productHistory(product, entries, unitBasis) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Ingredient(product)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(product.name, style = MaterialTheme.typography.titleMedium)
                    if (product.brand.isNotBlank()) Text(product.brand, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${quantity(product.basketQuantity)} ${product.unit} nel paniere", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        "${if (expanded) "Nascondi" else "Mostra"} grafico di ${product.label}")
                }
                AddPrice(product, enabled, add)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val latest = entries.firstOrNull()
                    if (latest == null) {
                        Text("Nessun prezzo registrato")
                    } else {
                        Text("${euro(latest.unitPriceCents.toDouble())}/${product.unit}", style = MaterialTheme.typography.titleLarge)
                        Text(day(latest.observedOn) + (latest.location?.let { " · $it" } ?: ""), style = MaterialTheme.typography.bodySmall)
                        entries.getOrNull(1)?.let { previous ->
                            val change = (latest.unitPriceCents.toDouble() / previous.unitPriceCents - 1) * 100
                            Text("${percent(change)} rispetto all’acquisto precedente", style = MaterialTheme.typography.bodySmall,
                                color = if (change > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
                IconButton(onClick = delete, enabled = enabled) {
                    Icon(Icons.Default.Delete, "Rimuovi ${product.label}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (expanded) {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Row {
                    Text("Prezzo per ${product.unit}", Modifier.weight(1f).padding(top = 12.dp))
                    Switch(checked = unitBasis, onCheckedChange = { unitBasis = it },
                        modifier = Modifier.semantics { contentDescription = "Usa il prezzo unitario di ${product.label}" })
                }
                Text(if (unitBasis) "Prezzo unitario" else "Costo di ${quantity(product.basketQuantity)} ${product.unit}",
                    style = MaterialTheme.typography.bodySmall)
                PriceChart(points)
            }
            TextButton(onClick = { historyExpanded = !historyExpanded }, enabled = entries.isNotEmpty()) {
                Text("${if (historyExpanded) "Nascondi storico" else "Storico prezzi"} (${entries.size})")
            }
            if (historyExpanded) entries.forEach { entry ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("${day(entry.observedOn)} · ${euro(entry.unitPriceCents.toDouble())}/${product.unit}", style = MaterialTheme.typography.bodyMedium)
                entry.location?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                entry.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}
