package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.NavDestination
import com.example.ui.components.QuickCalculatorDialog
import com.example.ui.components.SearchFieldRow
import com.example.ui.components.UpiQrDialog
import com.example.ui.screens.ActivityLogScreen
import com.example.ui.screens.AiCopilotSheet
import com.example.ui.screens.CashbookScreen
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.JobsAndTcScreen
import com.example.ui.screens.KhataScreen
import com.example.ui.screens.NotesScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.PhoneDealsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StaffScreen
import com.example.ui.screens.StockScreen
import com.example.ui.screens.ToolsBottomSheet
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.ShopColors
import com.example.viewmodel.AiViewModel
import com.example.viewmodel.ShopUiState
import com.example.viewmodel.ShopViewModel

private fun iconForDest(d: NavDestination): ImageVector = when (d) {
    NavDestination.HOME -> Icons.Default.Home
    NavDestination.JOBS -> Icons.Default.Build
    NavDestination.TC -> Icons.AutoMirrored.Filled.ReceiptLong
    NavDestination.KHATA -> Icons.Default.Book
    NavDestination.STOCK -> Icons.Default.Inventory2
    NavDestination.CASH -> Icons.Default.AccountBalanceWallet
    NavDestination.PHONES -> Icons.Default.PhoneAndroid
    NavDestination.ORDERS -> Icons.Default.ShoppingBag
    NavDestination.NOTE -> Icons.Default.NoteAlt
    NavDestination.STAFF -> Icons.Default.Groups
    NavDestination.FINANCE -> Icons.Default.AccountBalance
    NavDestination.ACTIVITY -> Icons.Default.History
    NavDestination.SETTINGS -> Icons.Default.Settings
}

@Composable
fun MainAppShell(
    shopViewModel: ShopViewModel,
    aiViewModel: AiViewModel,
    onSignOut: () -> Unit
) {
    val state by shopViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var currentDest by rememberSaveable { mutableStateOf(NavDestination.HOME) }
    var showSearchDialog by remember { mutableStateOf(false) }
    var showCalcDialog by remember { mutableStateOf(false) }
    var showUpiQrDialog by remember { mutableStateOf(false) }
    var showAiSheet by remember { mutableStateOf(false) }
    var showToolsSheet by remember { mutableStateOf(false) }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            shopViewModel.clearToast()
        }
    }

    if (currentDest != NavDestination.HOME) {
        BackHandler { currentDest = NavDestination.HOME }
    }

    val allPermittedTabs = remember(state.role, state.meta.settings.visibleTabs) {
        NavDestination.entries.filter { dest ->
            state.role.hasPerm(dest.permKey) &&
                (dest == NavDestination.HOME || dest == NavDestination.SETTINGS || dest.id in state.meta.settings.visibleTabs)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .statusBarsPadding()
                ) {
                    // Exact st-top-header layout: Brand Wordmark (SUMAIYA / TELECOM) + Cloud Sync & Settings Gear
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .clickable { currentDest = NavDestination.HOME }
                                .testTag("brand_home_title")
                        ) {
                            Text(
                                text = "SUMAIYA",
                                style = TextStyle(
                                    fontFamily = OrbitronFamily,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 20.sp,
                                    letterSpacing = 2.6.sp,
                                    brush = Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            Color(0xFFFFF6D6),
                                            MaterialTheme.colorScheme.primary
                                        )
                                    )
                                )
                            )
                            Text(
                                text = "TELECOM",
                                fontFamily = OrbitronFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp,
                                letterSpacing = 7.sp,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.92f)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(end = 2.dp)
                            ) {
                                Icon(Icons.Default.CloudDone, contentDescription = null, tint = ShopColors.EmeraldIn, modifier = Modifier.size(14.dp))
                                Text(
                                    text = state.syncBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ShopColors.EmeraldIn,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            IconButton(
                                onClick = { showAiSheet = true },
                                modifier = Modifier.testTag("top_ai_btn")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = "Open Shop Copilot", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(
                                onClick = { currentDest = NavDestination.SETTINGS },
                                modifier = Modifier.testTag("top_settings_btn")
                            ) {
                                Icon(Icons.Default.Settings, contentDescription = "Open Settings")
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                }
            },
            bottomBar = {
                if (!useRail) {
                    // Exact st-wave-dock + st-sliding-sections-bar floating dock with Quick Search crest
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                            tonalElevation = 6.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    allPermittedTabs.forEach { dest ->
                                        val selected = currentDest == dest
                                        Surface(
                                            modifier = Modifier
                                                .height(48.dp)
                                                .clickable { currentDest = dest }
                                                .testTag("dock_tab_${dest.id}"),
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                            else Color.Transparent
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .padding(horizontal = 11.dp)
                                                    .then(
                                                        if (selected) Modifier.border(
                                                            1.dp,
                                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                                            RoundedCornerShape(12.dp)
                                                        ) else Modifier
                                                    ),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Icon(
                                                    iconForDest(dest),
                                                    contentDescription = dest.label,
                                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = dest.label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.width(6.dp))
                                Surface(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable { showSearchDialog = true }
                                        .testTag("top_search_btn"),
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.Search,
                                            contentDescription = "Quick Search",
                                            tint = Color.Black,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        allPermittedTabs.take(7).forEach { dest ->
                            NavigationRailItem(
                                selected = currentDest == dest,
                                onClick = { currentDest = dest },
                                icon = { Icon(iconForDest(dest), contentDescription = dest.label) },
                                label = { Text(dest.label, maxLines = 1) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (currentDest) {
                        NavDestination.HOME -> HomeScreen(
                            state = state,
                            onNavigate = { currentDest = it },
                            onOpenCalculator = { showCalcDialog = true },
                            onOpenUpiQr = { showUpiQrDialog = true },
                            onOpenAiCopilot = { showAiSheet = true },
                            onOpenTools = { showToolsSheet = true }
                        )
                        NavDestination.JOBS -> JobsAndTcScreen("SERVICE", state, shopViewModel)
                        NavDestination.TC -> JobsAndTcScreen("TC_SERVICE", state, shopViewModel)
                        NavDestination.KHATA -> KhataScreen(state, shopViewModel)
                        NavDestination.STOCK -> StockScreen(state, shopViewModel)
                        NavDestination.CASH -> CashbookScreen(state, shopViewModel)
                        NavDestination.PHONES -> PhoneDealsScreen(state, shopViewModel)
                        NavDestination.ORDERS -> OrdersScreen(state, shopViewModel)
                        NavDestination.NOTE -> NotesScreen(state, shopViewModel)
                        NavDestination.STAFF -> StaffScreen(state, shopViewModel)
                        NavDestination.FINANCE -> FinanceScreen(state, shopViewModel)
                        NavDestination.ACTIVITY -> ActivityLogScreen(state)
                        NavDestination.SETTINGS -> SettingsScreen(state, shopViewModel, onSignOut)
                    }
                }
            }
        }
    }

    if (showSearchDialog) {
        GlobalQuickSearchDialog(
            state = state,
            onDismiss = { showSearchDialog = false },
            onNavigate = {
                currentDest = it
                showSearchDialog = false
            }
        )
    }

    if (showCalcDialog) {
        QuickCalculatorDialog(onDismiss = { showCalcDialog = false })
    }
    if (showUpiQrDialog) {
        UpiQrDialog(upiPrefs = state.meta.settings.upiPrefs, onDismiss = { showUpiQrDialog = false })
    }
    if (showToolsSheet) {
        ToolsBottomSheet(state = state, onDismiss = { showToolsSheet = false })
    }
    if (showAiSheet) {
        AiCopilotSheet(shopState = state, aiViewModel = aiViewModel, onDismiss = { showAiSheet = false })
    }
}

@Composable
private fun GlobalQuickSearchDialog(
    state: ShopUiState,
    onDismiss: () -> Unit,
    onNavigate: (NavDestination) -> Unit
) {
    var query by remember { mutableStateOf("") }
    data class SearchHit(val module: NavDestination, val title: String, val subtitle: String)

    val hits = remember(query, state) {
        val q = query.trim().lowercase()
        if (q.length < 2) emptyList()
        else buildList {
            state.jobs.filter {
                it.customer.lowercase().contains(q) || it.model.lowercase().contains(q) || it.phone.contains(q)
            }.take(8).forEach {
                val dest = if (it.ticketType == "TC_SERVICE") NavDestination.TC else NavDestination.JOBS
                add(SearchHit(dest, "${it.customer} • ${it.model}", "${dest.label} • ${it.status}"))
            }
            state.parties.filter {
                it.name.lowercase().contains(q) || it.phone.contains(q)
            }.take(8).forEach {
                add(SearchHit(NavDestination.KHATA, it.name, "Khata • ${it.partyType}"))
            }
            state.stock.filter {
                it.name.lowercase().contains(q) || it.category.lowercase().contains(q)
            }.take(8).forEach {
                add(SearchHit(NavDestination.STOCK, it.name, "Stock • Qty ${it.qty}"))
            }
            state.cashEntries.filter {
                it.desc.lowercase().contains(q)
            }.take(6).forEach {
                add(SearchHit(NavDestination.CASH, it.desc.ifBlank { it.type }, "Cashbook • ${it.date} ₹${it.amt.toInt()}"))
            }
            state.phoneDeals.filter {
                it.brandModel.lowercase().contains(q) || it.imei1.contains(q) || it.partyName.lowercase().contains(q)
            }.take(6).forEach {
                add(SearchHit(NavDestination.PHONES, it.brandModel, "Phone ${it.dealType} • ${it.partyName}"))
            }
            state.orders.filter {
                it.custName.lowercase().contains(q) || it.items.lowercase().contains(q)
            }.take(6).forEach {
                add(SearchHit(NavDestination.ORDERS, "${it.custName} • ${it.items}", "Order • ${it.status}"))
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Quick Search All Modules") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SearchFieldRow(query = query, onQueryChange = { query = it }, placeholder = "Type name, model, IMEI, phone…")
                LazyColumn(modifier = Modifier.size(width = 340.dp, height = 280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(hits) { h ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable { onNavigate(h.module) },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Column(Modifier.padding(10.dp)) {
                                Text(h.title, style = MaterialTheme.typography.titleSmall)
                                Text(h.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
