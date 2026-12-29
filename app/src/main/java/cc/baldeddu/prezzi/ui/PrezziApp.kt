package cc.baldeddu.prezzi.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cc.baldeddu.prezzi.TrackerState
import cc.baldeddu.prezzi.R
import cc.baldeddu.prezzi.TrackerViewModel
import cc.baldeddu.prezzi.domain.*
import cc.baldeddu.prezzi.update.UpdateViewModel

private enum class Screen(val label: String) { Overview("Riepilogo"), Basket("Paniere"), Purchase("Acquisto") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrezziApp(model: TrackerViewModel, updates: UpdateViewModel? = null) = PrezziTheme {
    val state by model.state.collectAsStateWithLifecycle()
    var screen by rememberSaveable { mutableStateOf(Screen.Overview) }
    var focusedId by rememberSaveable { mutableStateOf<Int?>(null) }
    var trend by rememberSaveable { mutableStateOf(false) }
    var shortcut by rememberSaveable { mutableStateOf<Int?>(null) }
    var returnTo by rememberSaveable { mutableStateOf(Screen.Overview) }
    val openPurchase: (Product?) -> Unit = { product ->
        returnTo = screen
        shortcut = product?.id
        screen = Screen.Purchase
    }
    val stateHolder = rememberSaveableStateHolder()
    val refresh = { if (!state.loading && !state.busy) model.refresh(force = true) }
    val lifecycle = LocalLifecycleOwner.current
    DisposableEffect(lifecycle, model, updates) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) { model.refresh(); updates?.check() } }
        lifecycle.lifecycle.addObserver(observer)
        onDispose { lifecycle.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(screen) { model.refresh() }
    BackHandler(enabled = screen != Screen.Overview) {
        if (screen == Screen.Purchase) screen = returnTo
        else {
            focusedId = null
            screen = Screen.Overview
        }
    }

    Scaffold(
        topBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Row(Modifier.fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(horizontal = 16.dp, vertical = 8.dp).heightIn(min = 44.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Image(painterResource(R.drawable.dispensa), stringResource(R.string.app_name),
                        modifier = Modifier.width(146.dp).height(32.dp))
                    Spacer(Modifier.weight(1f))
                    if (updates != null) UpdateControls(updates)
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                Screen.entries.forEach { destination ->
                    NavigationBarItem(selected = screen == destination, onClick = {
                        if (destination == Screen.Basket) { focusedId = null; trend = false }
                        if (destination == Screen.Purchase) returnTo = Screen.Overview
                        screen = destination
                    },
                        icon = { Icon(when (destination) {
                            Screen.Overview -> Icons.Default.Home
                            Screen.Basket -> Icons.Default.ShoppingCart
                            Screen.Purchase -> Icons.Default.Add
                        }, null) }, label = { Text(destination.label) })
                }
            }
        },
    ) { padding ->
        PullToRefreshBox(isRefreshing = state.loading, onRefresh = refresh,
            modifier = Modifier.fillMaxSize().padding(padding).imePadding().testTag("pull-refresh").semantics {
                customActions = if (state.loading || state.busy) emptyList()
                else listOf(CustomAccessibilityAction("Aggiorna pagina") { refresh(); true })
            }, contentAlignment = Alignment.TopCenter) {
            val focus = state.data.products.firstOrNull { it.id == focusedId }
            val key = when (screen) {
                Screen.Basket -> "basket-${focus?.id ?: if (trend) "trend" else "products"}"
                else -> screen.name
            }
            stateHolder.SaveableStateProvider(key) {
                when (screen) {
                    Screen.Overview -> Overview(state, { model.refresh(true) }, openPurchase) { product, showTrend ->
                        focusedId = product?.id
                        trend = showTrend
                        screen = Screen.Basket
                    }
                    Screen.Basket -> BasketScreen(state, { model.refresh(true) }, model::delete, openPurchase,
                        focus, trend, onTab = { focusedId = null; trend = it },
                        back = { focusedId = null; screen = Screen.Overview })
                    Screen.Purchase -> PurchaseScreen(state, model::purchase, { model.refresh(true) },
                        shortcut, { shortcut = null })
                }
            }
        }
    }
}

@Composable
internal fun PageHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { heading() })
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun StatusMessages(state: TrackerState, refresh: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.loading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(if (state.hasData) "Aggiorno i prezzi…" else "Carico il tuo paniere…", style = MaterialTheme.typography.bodySmall)
        }
        state.error?.let {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.padding(16.dp)) {
                    Text(it, color = MaterialTheme.colorScheme.onErrorContainer)
                    TextButton(onClick = refresh, enabled = !state.loading && !state.busy) { Text("Riprova ad aggiornare") }
                }
            }
        }
        state.notice?.let {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.small) {
                Text(it, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (state.hasData && state.fetchedAt != null) {
            Text((if (state.offline) "Dati salvati sul dispositivo · " else "Ultimo aggiornamento · ") + updatedAt(state.fetchedAt),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun EmptyBasket(add: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Default.ShoppingCart, null, tint = MaterialTheme.colorScheme.primary)
            Text("Il paniere è ancora vuoto", style = MaterialTheme.typography.titleLarge)
            Text("Registra un prodotto con il prezzo e il giorno del primo acquisto.")
            Button(onClick = add) { Text("Registra un acquisto") }
        }
    }
}

@Composable
internal fun MethodNote() {
    Text("La misura dipende dai prezzi registrati e dalle quantità del tuo paniere. Non è l’indice ufficiale ISTAT.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
