package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.BookerEntity
import com.example.data.local.InvoiceWithItems
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.InvoiceRowCard
import com.example.ui.components.SearchResultsAnalyticsBlock
import com.example.ui.components.UniversalSearchBar
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.MonoNumberStyle
import com.example.util.MoneyMath
import com.example.viewmodel.SearchAnalytics

@Composable
fun InvoicesReportsScreen(
    searchQuery: String,
    searchAnalytics: SearchAnalytics,
    bookers: List<BookerEntity>,
    allInvoices: List<InvoiceWithItems>,
    onSearchQueryChange: (String) -> Unit,
    onPreviewInvoice: (InvoiceWithItems) -> Unit,
    onRecordPayment: (InvoiceWithItems) -> Unit,
    onCreateInvoiceClick: () -> Unit
) {
    var statusFilter by remember { mutableStateOf("All") }

    val filteredList = remember(searchAnalytics.matchingInvoices, statusFilter) {
        when (statusFilter) {
            "All" -> searchAnalytics.matchingInvoices
            "Sales", "Return" -> searchAnalytics.matchingInvoices.filter { it.invoice.type == statusFilter }
            else -> searchAnalytics.matchingInvoices.filter { it.invoice.status == statusFilter }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "All Invoices & Booker Reports",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Instant filtering by Booker, Shop, Phone, or Product Code with supplied breakdown",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            UniversalSearchBar(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                resultCount = searchAnalytics.matchingInvoices.size
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("All", "Issued", "Partial", "Paid", "Sales", "Return").forEach { filter ->
                    FilterChip(
                        selected = statusFilter == filter,
                        onClick = { statusFilter = filter },
                        label = { Text(filter) }
                    )
                }
            }
        }

        if (searchQuery.isNotBlank()) {
            item {
                SearchResultsAnalyticsBlock(
                    analytics = searchAnalytics.copy(matchingInvoices = filteredList),
                    onPreviewInvoice = onPreviewInvoice,
                    onRecordPayment = onRecordPayment
                )
            }
        } else {
            if (bookers.isNotEmpty() && allInvoices.isNotEmpty()) {
                item {
                    Text(
                        text = "Booker Sales & Recovery Summary (Tap to Filter)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        bookers.forEach { booker ->
                            val bInvoices = allInvoices.filter {
                                it.invoice.type == "Sales" &&
                                    (it.invoice.bookerId == booker.bookerId ||
                                        it.invoice.bookerNameSnapshot.equals(booker.name, ignoreCase = true))
                            }
                            val supplied = bInvoices.sumOf { it.invoice.grandTotalPaisa }
                            val paid = bInvoices.sumOf { it.invoice.paidAmountPaisa }
                            val due = bInvoices.sumOf { it.invoice.balanceDuePaisa }
                            Card(
                                onClick = { onSearchQueryChange(booker.name) },
                                modifier = Modifier.width(220.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        androidx.compose.material3.Icon(
                                            Icons.Default.Badge,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = booker.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "${bInvoices.size} bills • ${booker.area}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "Supplied: ${MoneyMath.formatPkr(supplied)}",
                                        style = MaterialTheme.typography.bodySmall.merge(MonoNumberStyle)
                                    )
                                    Text(
                                        text = "Paid: ${MoneyMath.formatPkr(paid)}",
                                        style = MaterialTheme.typography.bodySmall.merge(MonoNumberStyle),
                                        color = EmeraldAccent
                                    )
                                    Text(
                                        text = "Due: ${MoneyMath.formatPkr(due)}",
                                        style = MaterialTheme.typography.bodySmall.merge(MonoNumberStyle),
                                        color = MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (filteredList.isEmpty()) {
                item {
                    EmptyStateBanner(
                        icon = Icons.Default.ReceiptLong,
                        title = "No invoices found",
                        message = if (allInvoices.isEmpty()) {
                            "Create your first invoice to begin tracking sales, payments, and booker performance."
                        } else {
                            "No invoices match the selected filter \"$statusFilter\"."
                        },
                        actionLabel = if (allInvoices.isEmpty()) "Create Invoice" else null,
                        onAction = if (allInvoices.isEmpty()) onCreateInvoiceClick else null
                    )
                }
            } else {
                items(filteredList, key = { it.invoice.invoiceId }) { iw ->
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

@Composable
fun RecordPaymentDialog(
    invoiceWithItems: InvoiceWithItems,
    onDismiss: () -> Unit,
    onConfirmPayment: (amountPaisa: Long, account: String) -> Unit
) {
    val inv = invoiceWithItems.invoice
    var amountText by remember(inv.invoiceId) {
        mutableStateOf(MoneyMath.formatPaisaAsInput(inv.balanceDuePaisa))
    }
    var paymentAccount by remember { mutableStateOf("Cash / Bank") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Receive Payment (${inv.invoiceNo})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Shop: ${inv.shopNameSnapshot}")
                Text(
                    text = "Balance Due: ${MoneyMath.formatPkr(inv.balanceDuePaisa)}",
                    style = MaterialTheme.typography.titleSmall.merge(MonoNumberStyle),
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Payment Amount (Rs.)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Cash / Bank", "Bank").forEach { acct ->
                        FilterChip(
                            selected = paymentAccount == acct,
                            onClick = { paymentAccount = acct },
                            label = { Text(acct) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            val paisa = MoneyMath.parseRupeesToPaisa(amountText)
            Button(
                onClick = { onConfirmPayment(paisa, paymentAccount) },
                enabled = paisa > 0L
            ) {
                Text("Save Payment")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
