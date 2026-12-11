package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.InvoiceWithItems
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.InvoiceRowCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.SearchResultsAnalyticsBlock
import com.example.ui.components.UniversalSearchBar
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldAccent
import com.example.util.MoneyMath
import com.example.viewmodel.AppSection
import com.example.viewmodel.DashboardKpis
import com.example.viewmodel.SearchAnalytics

@Composable
fun DashboardScreen(
    kpis: DashboardKpis,
    searchQuery: String,
    searchAnalytics: SearchAnalytics,
    recentInvoices: List<InvoiceWithItems>,
    isWideScreen: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onNavigate: (AppSection) -> Unit,
    onPreviewInvoice: (InvoiceWithItems) -> Unit,
    onRecordPayment: (InvoiceWithItems) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Distribution & Accounting Overview",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "PKR integer-paisa ledger • Real-time Booker & Shop tracking",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isWideScreen) {
                    Button(
                        onClick = { onNavigate(AppSection.CREATE_INVOICE) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        androidx.compose.material3.Icon(Icons.Default.AddCircle, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("New Invoice")
                    }
                }
            }
        }

        item {
            UniversalSearchBar(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                resultCount = searchAnalytics.matchingInvoices.size
            )
        }

        if (searchQuery.isNotBlank()) {
            item {
                SearchResultsAnalyticsBlock(
                    analytics = searchAnalytics,
                    onPreviewInvoice = onPreviewInvoice,
                    onRecordPayment = onRecordPayment
                )
            }
        } else {
            item {
                if (isWideScreen) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        KpiMetricCard(
                            title = "Net Sales",
                            value = MoneyMath.formatPkr(kpis.totalSalesPaisa),
                            subtitle = "${kpis.invoiceCount} total bills",
                            icon = Icons.Default.TrendingUp,
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Collected (Paid)",
                            value = MoneyMath.formatPkr(kpis.totalCollectedPaisa),
                            subtitle = "Cash & Bank received",
                            icon = Icons.Default.Payments,
                            accentColor = EmeraldAccent,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Receivable Due",
                            value = MoneyMath.formatPkr(kpis.totalReceivablePaisa),
                            subtitle = "Pending recovery",
                            icon = Icons.Default.AccountBalanceWallet,
                            accentColor = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Expenses",
                            value = MoneyMath.formatPkr(kpis.totalExpensesPaisa),
                            subtitle = "Operating costs",
                            icon = Icons.Default.ReceiptLong,
                            accentColor = AmberWarning,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiMetricCard(
                                title = "Net Sales",
                                value = MoneyMath.formatPkr(kpis.totalSalesPaisa),
                                subtitle = "${kpis.invoiceCount} bills",
                                icon = Icons.Default.TrendingUp,
                                accentColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            KpiMetricCard(
                                title = "Collected",
                                value = MoneyMath.formatPkr(kpis.totalCollectedPaisa),
                                subtitle = "Received",
                                icon = Icons.Default.Payments,
                                accentColor = EmeraldAccent,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiMetricCard(
                                title = "Receivable Due",
                                value = MoneyMath.formatPkr(kpis.totalReceivablePaisa),
                                subtitle = "Pending",
                                icon = Icons.Default.AccountBalanceWallet,
                                accentColor = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                            KpiMetricCard(
                                title = "Expenses",
                                value = MoneyMath.formatPkr(kpis.totalExpensesPaisa),
                                subtitle = "Recorded",
                                icon = Icons.Default.ReceiptLong,
                                accentColor = AmberWarning,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricCard(
                        title = "Inventory Value",
                        value = MoneyMath.formatPkr(kpis.inventoryValuePaisa),
                        subtitle = "${kpis.productCount} SKUs",
                        icon = Icons.Default.Inventory2,
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = "Shops",
                        value = kpis.shopCount.toString(),
                        subtitle = "Registered stores",
                        icon = Icons.Default.Store,
                        accentColor = EmeraldAccent,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = "Bookers",
                        value = kpis.bookerCount.toString(),
                        subtitle = "Sales reps",
                        icon = Icons.Default.Badge,
                        accentColor = AmberWarning,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onNavigate(AppSection.BOOKERS) },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                    ) { Text("+ Booker") }
                    OutlinedButton(
                        onClick = { onNavigate(AppSection.SHOPS) },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                    ) { Text("+ Shop") }
                    OutlinedButton(
                        onClick = { onNavigate(AppSection.INVENTORY) },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                    ) { Text("+ Product") }
                    Button(
                        onClick = { onNavigate(AppSection.CREATE_INVOICE) },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                    ) { Text("+ Invoice") }
                }
            }

            item {
                Text(
                    text = "Recent Invoices",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (recentInvoices.isEmpty()) {
                item {
                    EmptyStateBanner(
                        icon = Icons.Default.ReceiptLong,
                        title = "Ready for your real business data",
                        message = "No invoices yet. Add your Bookers, Shops, and Products, then create your first PKR invoice.",
                        actionLabel = "Create First Invoice",
                        onAction = { onNavigate(AppSection.CREATE_INVOICE) }
                    )
                }
            } else {
                items(recentInvoices.take(10).size) { idx ->
                    val iw = recentInvoices[idx]
                    InvoiceRowCard(
                        invoiceWithItems = iw,
                        onPreviewClick = { onPreviewInvoice(iw) },
                        onRecordPaymentClick = { onRecordPayment(iw) }
                    )
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
