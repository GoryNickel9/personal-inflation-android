package cc.baldeddu.prezzi.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.baldeddu.prezzi.R
import cc.baldeddu.prezzi.TrackerState
import cc.baldeddu.prezzi.domain.*
import kotlin.math.abs

private val coverageAmber = Color(0xFFFFD18B)
private val foodIcons = listOf(
    "olio" to R.drawable.food_olio, "spaghetti|pasta|penne|fusilli" to R.drawable.food_pasta,
    "caff[èe]" to R.drawable.food_caffe, "mel[ae]" to R.drawable.food_mele,
    "latte" to R.drawable.food_latte, "pane" to R.drawable.food_pane, "uova|uovo" to R.drawable.food_uova,
    "melatonina|compresse|integratore" to R.drawable.food_compresse,
).map { (pattern, icon) -> Regex("""\b($pattern)\b""", RegexOption.IGNORE_CASE) to icon }

@Composable
internal fun Ingredient(product: Product) {
    val icon = remember(product.name) {
        foodIcons.firstOrNull { it.first.containsMatchIn(product.name) }?.second ?: R.drawable.food_altro
    }
    Image(painterResource(icon), null, Modifier.size(38.dp)
        .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small).padding(3.dp))
}

internal fun productCount(count: Int) = if (count == 1) "1 prodotto" else "$count prodotti"

@Composable
private fun changeColor(amount: Double?) = when {
    amount == null || amount == 0.0 -> MaterialTheme.colorScheme.onSurface
    amount > 0.0 -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.secondary
}

@Composable
internal fun Overview(
    state: TrackerState, refresh: () -> Unit, add: (Product?) -> Unit,
    openBasket: (Product?, Boolean) -> Unit,
) {
    val data = state.data
    val latest = remember(data) { data.latestByProduct() }
    val metrics = remember(data) { comparisonWindows.map { inflationFor(data, it) } }
    var selected by rememberSaveable { mutableStateOf<Int?>(null) }
    val metric = metrics.firstOrNull { it.window.days == selected }
        ?: metrics.firstOrNull { it.window.days == 90 && it.matched > 0 }
        ?: metrics.firstOrNull { it.matched > 0 } ?: metrics.first { it.window.days == 90 }
    val rows = remember(metric) {
        metric.contributions.sortedWith(compareByDescending<Contribution> { abs(it.changeCents) }.thenBy { it.product.id })
    }
    val omitted = remember(data, metric) {
        val included = rows.mapTo(mutableSetOf()) { it.product.id }
        data.products.filterNot { it.id in included }
    }
    var percentage by rememberSaveable { mutableStateOf(false) }
    var info by rememberSaveable { mutableStateOf(false) }
    var all by rememberSaveable { mutableStateOf(false) }
    LazyColumn(Modifier.widthIn(max = 760.dp).fillMaxSize(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.hasData && latest.isNotEmpty()) item {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.medium) {
                Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1.25f)) {
                            Text("Costo del paniere", style = MaterialTheme.typography.titleSmall)
                            Text(euro(latest.sumOf { (p, o) -> p.basketQuantity * o.unitPriceCents }),
                                fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold)
                            Text("Ultimi prezzi noti al\n${day(metric.anchor!!)}", style = MaterialTheme.typography.bodySmall)
                        }
                        Image(painterResource(R.drawable.grocery), null, Modifier.weight(1f).heightIn(max = 118.dp))
                    }
                    Row {
                        TextButton(onClick = { openBasket(null, false) }) { Text(productCount(latest.size) + "  ›") }
                        TextButton(onClick = { openBasket(null, true) }) { Text("Andamento  ›") }
                    }
                }
            }
        }
        if (state.loading || state.error != null || state.offline || state.notice != null)
            item { StatusMessages(state, refresh) }
        if (state.hasData) {
            if (data.products.isEmpty()) item { EmptyBasket { add(null) } }
            else if (latest.isEmpty()) item {
                Text("Nessun prezzo registrato")
                Button(onClick = { add(null) }) { Text("Registra il primo acquisto") }
            } else {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Variazione del costo medio", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold)
                        IconButton(onClick = { info = !info }) {
                            Icon(Icons.Default.Info, "Come si calcola la variazione", Modifier.size(19.dp))
                        }
                        Tabs(listOf("€", "%"), if (percentage) 1 else 0) { percentage = it == 1 }
                    }
                    if (info) Text("Il totale usa gli ultimi prezzi noti. Qui confrontiamo due periodi consecutivi di ${metric.window.days} giorni, moltiplicando il prezzo medio di ciascun prodotto per la sua quantità. Servono prezzi in entrambi i periodi.",
                        Modifier.padding(vertical = 10.dp), style = MaterialTheme.typography.bodySmall)
                    Surface(shape = MaterialTheme.shapes.medium) {
                        Column(Modifier.padding(4.dp).selectableGroup()) {
                            metrics.chunked(4).forEach { group ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    group.forEach { option ->
                                        val active = option.window == metric.window
                                        Surface(Modifier.weight(1f), shape = MaterialTheme.shapes.small,
                                            color = if (active) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                                            border = if (active) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null) {
                                            Column(Modifier.selectable(active, role = Role.RadioButton, onClick = {
                                                selected = option.window.days
                                                all = false
                                            }).padding(vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(option.window.label, style = MaterialTheme.typography.labelMedium)
                                                val value = if (percentage) option.rate?.let { percent(it * 100) }
                                                    else option.differenceCents?.let(::signedEuro)
                                                Text(value ?: "Nessun dato", color = changeColor(option.differenceCents),
                                                    style = if (value == null) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge)
                                                Text("${option.matched} su ${data.products.size}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (option.lowCoverage(data.products.size)) coverageAmber
                                                        else MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item { Comparison(metric, data.products.size) }
                item {
                    HorizontalDivider()
                    Text("Quanto incide ogni prodotto", Modifier.padding(top = 14.dp), style = MaterialTheme.typography.titleMedium)
                    if (rows.isEmpty()) Text("Scegli un altro periodo o aggiungi un acquisto.", style = MaterialTheme.typography.bodySmall)
                }
                items(if (all) rows else rows.take(3), key = { it.product.id }) { (product, amount) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f).clickable(onClickLabel = "Apri lo storico") { openBasket(product, false) }
                            .heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Ingredient(product)
                            Column(Modifier.weight(1f)) {
                                Text(product.name, style = MaterialTheme.typography.titleSmall)
                                Text(listOf(product.brand, "${quantity(product.basketQuantity)} ${product.unit}").filter(String::isNotBlank).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(signedEuro(amount), color = changeColor(amount), style = MaterialTheme.typography.labelLarge)
                        }
                        AddPrice(product) { add(product) }
                    }
                }
                if (rows.size > 3) item {
                    TextButton(onClick = { all = !all }) { Text(if (all) "Mostra meno" else "Mostra tutti i prodotti (${rows.size})") }
                }
                if ((all || rows.size <= 3 || info) && omitted.isNotEmpty()) {
                    item { Text("Prezzi insufficienti", style = MaterialTheme.typography.titleSmall) }
                    items(omitted, key = { it.id }) { product ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(product.label, Modifier.weight(1f))
                            AddPrice(product) { add(product) }
                        }
                    }
                }
            }
        }
        item { MethodNote() }
        if (!state.loading && state.error == null && !state.offline && state.notice == null)
            item { StatusMessages(state, refresh) }
    }
}

@Composable
internal fun AddPrice(product: Product, enabled: Boolean = true, onClick: () -> Unit) {
    FilledTonalIconButton(onClick = onClick, enabled = enabled) {
        Icon(Icons.Default.Add, "Registra acquisto di ${product.label}")
    }
}

@Composable
internal fun Tabs(labels: List<String>, index: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        labels.forEachIndexed { i, label ->
            val selected = index == i
            Surface(shape = MaterialTheme.shapes.small,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface) {
                Box(Modifier.selectable(selected, role = Role.Tab, onClick = { onSelect(i) })
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                    Text(label, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun Comparison(metric: WindowMetric, total: Int) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Confronto su ${metric.window.label}", style = MaterialTheme.typography.titleMedium)
        val low = metric.lowCoverage(total)
        Text("${metric.matched} su $total prodotti confrontabili",
            style = MaterialTheme.typography.labelLarge,
            color = if (low) coverageAmber else MaterialTheme.colorScheme.onSurfaceVariant)
        val change = metric.differenceCents
        if (change != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(signedEuro(change), style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold, color = changeColor(change))
                Text(percent(metric.rate!! * 100), color = changeColor(change), style = MaterialTheme.typography.titleMedium)
            }
            if (low) Text("Copertura bassa · La variazione riguarda meno della metà dei prodotti del paniere.",
                style = MaterialTheme.typography.bodySmall, color = coverageAmber)
        } else {
            Text(when {
                metric.priorProducts == 0 -> "Nel periodo precedente non ci sono prezzi registrati."
                metric.currentProducts == 0 -> "Nel periodo recente non ci sono prezzi registrati."
                else -> "I due periodi non hanno prodotti in comune. Per il confronto serve un prezzo dello stesso prodotto in entrambi."
            }, style = MaterialTheme.typography.bodyMedium)
        }
        val maxCost = maxOf(metric.currentCost, metric.priorCost)
        val windows = listOf(
            Triple("Periodo precedente", metric.priorCost, day(metric.priorStart!!) + " – " + day(metric.priorEnd!!)),
            Triple("Periodo recente", metric.currentCost, day(metric.currentStart!!) + " – " + day(metric.anchor!!)),
        )
        windows.forEachIndexed { i, (title, cost, dates) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                Text(if (change != null) euro(cost) else productCount(if (i == 0) metric.priorProducts else metric.currentProducts), style = MaterialTheme.typography.titleSmall)
            }
            if (maxCost > 0) {
                Box(Modifier.fillMaxWidth().height(6.dp).background(MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth((cost / maxCost).toFloat()).background(
                        if (i == 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small))
                }
            }
            Text(dates, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("${metric.window.days} giorni per periodo",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
