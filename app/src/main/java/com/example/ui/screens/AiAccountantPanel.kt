package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.MonoNumberStyle
import com.example.util.MoneyMath
import com.example.viewmodel.AiChatMessage
import com.example.viewmodel.AiConfirmationCard

@Composable
fun AiAccountantPanel(
    messages: List<AiChatMessage>,
    isThinking: Boolean,
    onSendMessage: (String) -> Unit,
    onConfirmAction: (messageId: String, card: AiConfirmationCard) -> Unit,
    onDismissAction: (messageId: String) -> Unit,
    onApplySearch: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by remember { mutableStateOf("") }

    Surface(
        modifier = modifier.fillMaxHeight(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxHeight()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = EmeraldAccent
                    )
                    Column {
                        Text(
                            text = "AI Accountant Assistant",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Text(
                            text = "English & Roman Urdu • 1-Click Confirmation",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                        )
                    }
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Close AI Assistant",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }

            // Quick bilingual suggestion chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "Total receivable balance?",
                    "Aaj 1500 fuel expense add karo",
                    "Pending bills dikhao"
                ).forEach { suggestion ->
                    AssistChip(
                        onClick = { onSendMessage(suggestion) },
                        label = { Text(suggestion, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }
            HorizontalDivider()

            // Messages list
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "Assalam-o-Alaikum! I am your AI Accountant.",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Ask me in English or Roman Urdu to check a Booker's bills, inspect a Shop's remaining balance, draft an invoice, record a payment, or log an expense.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                items(messages, key = { it.id }) { msg ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = when {
                                msg.isUser -> MaterialTheme.colorScheme.primary
                                msg.isError -> MaterialTheme.colorScheme.errorContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier.fillMaxWidth(0.92f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = when {
                                        msg.isUser -> MaterialTheme.colorScheme.onPrimary
                                        msg.isError -> MaterialTheme.colorScheme.onErrorContainer
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )

                                if (!msg.searchQueryHint.isNullOrBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedButton(
                                        onClick = { onApplySearch(msg.searchQueryHint) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Open Filter: \"${msg.searchQueryHint}\"")
                                    }
                                }
                            }
                        }

                        if (msg.confirmationCard != null) {
                            Spacer(Modifier.height(6.dp))
                            ConfirmationCardView(
                                card = msg.confirmationCard,
                                onConfirm = { onConfirmAction(msg.id, msg.confirmationCard) },
                                onDismiss = { onDismissAction(msg.id) }
                            )
                        }
                    }
                }

                if (isThinking) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Analyzing ledger...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            HorizontalDivider()

            // Input composer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Ask in English or Roman Urdu...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val toSend = inputText.trim()
                        if (toSend.isNotEmpty()) {
                            inputText = ""
                            onSendMessage(toSend)
                        }
                    },
                    enabled = inputText.isNotBlank() && !isThinking,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                }
            }
        }
    }
}

@Composable
private fun ConfirmationCardView(
    card: AiConfirmationCard,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(0.95f),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, EmeraldAccent)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            when (card) {
                is AiConfirmationCard.DraftInvoiceCard -> {
                    Text(
                        text = "Confirm ${card.type} Invoice (${card.taxMode})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Shop: ${card.shop?.shopName ?: "Not found (${card.shopNameRequested})"}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Booker: ${card.booker?.name ?: card.bookerNameRequested.ifBlank { "Direct Sale" }}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    card.lineInputs.forEach { li ->
                        Text(
                            text = "• ${li.productCode} ${li.productName} x${li.qty} @ ${MoneyMath.formatPkr(li.ratePaisa)}",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    if (card.missingProducts.isNotEmpty()) {
                        Text(
                            text = "Unmatched SKUs (add in Inventory first): ${card.missingProducts.joinToString()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Text(
                        text = "Estimated Total: ${MoneyMath.formatPkr(card.estimatedGrandTotalPaisa)} • Paid: ${MoneyMath.formatPkr(card.paidAmountPaisa)}",
                        style = MaterialTheme.typography.titleSmall.merge(MonoNumberStyle),
                        fontWeight = FontWeight.Bold
                    )
                }

                is AiConfirmationCard.RecordPaymentCard -> {
                    Text(
                        text = "Confirm Payment Receipt",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (card.targetInvoice != null) {
                            "Invoice: ${card.targetInvoice.invoice.invoiceNo} (${card.targetInvoice.invoice.shopNameSnapshot})"
                        } else {
                            "No unpaid invoice found matching \"${card.invoiceNoRequested}\""
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Amount: ${MoneyMath.formatPkr(card.paymentAmountPaisa)} (${card.paymentAccount})",
                        style = MaterialTheme.typography.titleSmall.merge(MonoNumberStyle),
                        fontWeight = FontWeight.Bold
                    )
                }

                is AiConfirmationCard.LogExpenseCard -> {
                    Text(
                        text = "Confirm Operating Expense",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("Category: ${card.category} (${card.paymentAccount})", style = MaterialTheme.typography.bodySmall)
                    Text("Description: ${card.description}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = "Amount: ${MoneyMath.formatPkr(card.amountPaisa)}",
                        style = MaterialTheme.typography.titleSmall.merge(MonoNumberStyle),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (card.isResolved) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = EmeraldContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = EmeraldOnContainer, modifier = Modifier.size(16.dp))
                        Text(
                            text = card.resolutionNote ?: "Saved",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldOnContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else {
                val canConfirm = when (card) {
                    is AiConfirmationCard.DraftInvoiceCard -> card.shop != null && card.lineInputs.isNotEmpty()
                    is AiConfirmationCard.RecordPaymentCard -> card.targetInvoice != null && card.paymentAmountPaisa > 0L
                    is AiConfirmationCard.LogExpenseCard -> card.amountPaisa > 0L
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(onClick = onDismiss) { Text("Discard") }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = onConfirm, enabled = canConfirm) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Confirm & Save")
                    }
                }
            }
        }
    }
}
