package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CashbookMath
import com.example.model.KhataMath
import com.example.model.MoneyFormat
import com.example.model.NavDestination
import com.example.ui.components.KpiTile
import com.example.ui.components.LiveClockCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.ShopColors
import com.example.viewmodel.ShopUiState

@Composable
fun HomeScreen(
    state: ShopUiState,
    onNavigate: (NavDestination) -> Unit,
    onOpenCalculator: () -> Unit,
    onOpenUpiQr: () -> Unit,
    onOpenAiCopilot: () -> Unit,
    onOpenTools: () -> Unit
) {
    val cashTotals = remember(state.cashEntries) { CashbookMath.computeTotals(state.cashEntries) }
    val khataSummary = remember(state.parties) { KhataMath.summarize(state.parties) }
    val activeServiceCount = remember(state.jobs) {
        state.jobs.count { it.status == "PROCESSING" || it.status == "TC_SERVICE" }
    }
    val dueJobsAmount = remember(state.jobs) { state.jobs.sumOf { it.dueAmount } }
    val lowStockCount = remember(state.stock) { state.stock.count { it.qty <= it.minAlert } }

    val quickModules = remember(state.role, state.meta.settings.visibleTabs) {
        listOf(
            NavDestination.JOBS to Icons.Default.Build,
            NavDestination.TC to Icons.AutoMirrored.Filled.ReceiptLong,
            NavDestination.KHATA to Icons.Default.Book,
            NavDestination.STOCK to Icons.Default.Inventory2,
            NavDestination.CASH to Icons.Default.AccountBalanceWallet,
            NavDestination.PHONES to Icons.Default.PhoneAndroid,
            NavDestination.ORDERS to Icons.Default.ShoppingBag,
            NavDestination.NOTE to Icons.Default.NoteAlt,
            NavDestination.STAFF to Icons.Default.Groups,
            NavDestination.FINANCE to Icons.Default.AccountBalance,
            NavDestination.ACTIVITY to Icons.Default.History,
            NavDestination.SETTINGS to Icons.Default.Settings
        ).filter { (dest, _) ->
            state.role.hasPerm(dest.permKey) &&
                (dest.id in state.meta.settings.visibleTabs || dest == NavDestination.SETTINGS)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Exact web st-home-overview-card: Avatar + Tagline + Clock + Calculator & UPI QR buttons
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_shop_avatar),
                            contentDescription = "Sumaiya Telecom Avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = state.meta.settings.shopName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                StatusPill(
                                    text = if (state.role.isOwner) "OWNER" else "STAFF",
                                    color = if (state.role.isOwner) MaterialTheme.colorScheme.primary else ShopColors.CyanInfo
                                )
                            }
                            Text(
                                text = "🧑‍🔧 ${state.meta.settings.shopTagline}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "☁️ ${state.role.actorName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ShopColors.EmeraldIn
                            )
                        }
                    }

                    LiveClockCard(
                        clockPrefs = state.meta.settings.clockPrefs,
                        shopFooterLabel = state.meta.settings.shopName
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onOpenCalculator,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = Color.Black
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("home_calc_btn")
                        ) {
                            Icon(Icons.Default.Calculate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Calculator", fontWeight = FontWeight.ExtraBold)
                        }

                        Button(
                            onClick = onOpenUpiQr,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ShopColors.CyanInfo,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("home_qr_btn")
                        ) {
                            Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("UPI QR", fontWeight = FontWeight.ExtraBold)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenAiCopilot,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("home_ai_btn")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(6.dp))
                            Text("AI Copilot")
                        }

                        OutlinedButton(
                            onClick = onOpenTools,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("home_tools_btn")
                        ) {
                            Icon(Icons.Default.Construction, contentDescription = null, modifier = Modifier.size(18.dp), tint = ShopColors.EmeraldIn)
                            Spacer(Modifier.width(6.dp))
                            Text("Shop Tools")
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.role.hasPerm("cash")) {
                        KpiTile(
                            title = "Cashbook Balance",
                            value = MoneyFormat.inr(cashTotals.totalBalance),
                            subtitle = "Today IN ${MoneyFormat.inr(cashTotals.todayIn)}",
                            accentColor = ShopColors.EmeraldIn,
                            icon = Icons.Default.AccountBalanceWallet,
                            modifier = Modifier.weight(1f),
                            onClick = { onNavigate(NavDestination.CASH) }
                        )
                    }
                    if (state.role.hasPerm("jobs")) {
                        KpiTile(
                            title = "Active Repairs",
                            value = "$activeServiceCount Open",
                            subtitle = "Due ${MoneyFormat.inr(dueJobsAmount)}",
                            accentColor = MaterialTheme.colorScheme.primary,
                            icon = Icons.Default.Build,
                            modifier = Modifier.weight(1f),
                            onClick = { onNavigate(NavDestination.JOBS) }
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.role.hasPerm("khata")) {
                        KpiTile(
                            title = "Khata Receivable",
                            value = MoneyFormat.inr(khataSummary.youWillGet),
                            subtitle = "Give ${MoneyFormat.inr(khataSummary.youWillGive)}",
                            accentColor = MaterialTheme.colorScheme.secondary,
                            icon = Icons.Default.Book,
                            modifier = Modifier.weight(1f),
                            onClick = { onNavigate(NavDestination.KHATA) }
                        )
                    }
                    if (state.role.hasPerm("stock")) {
                        KpiTile(
                            title = "Stock Alerts",
                            value = "$lowStockCount Low",
                            subtitle = "${state.stock.size} Total SKUs",
                            accentColor = if (lowStockCount > 0) ShopColors.CrimsonOut else ShopColors.EmeraldIn,
                            icon = Icons.Default.Inventory2,
                            modifier = Modifier.weight(1f),
                            onClick = { onNavigate(NavDestination.STOCK) }
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                quickModules.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { (dest, icon) ->
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(78.dp)
                                    .testTag("home_module_${dest.id}")
                                    .clickable { onNavigate(dest) }
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                                        RoundedCornerShape(14.dp)
                                    ),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        icon,
                                        contentDescription = dest.label,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.height(5.dp))
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        repeat(3 - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
