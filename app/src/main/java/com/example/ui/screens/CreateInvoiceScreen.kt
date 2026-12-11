package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.BookerEntity
import com.example.data.local.InvoiceWithItems
import com.example.data.local.ProductEntity
import com.example.data.local.ShopEntity
import com.example.data.repository.DraftInvoiceLineInput
import com.example.ui.components.EmptyStateBanner
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.MonoNumberStyle
import com.example.util.MoneyMath
import com.example.viewmodel.AppSection

private data class EditableInvoiceLine(
    val product: ProductEntity,
    val qty: Long,
    val ratePaisa: Long,
    val discountBps: Int,
    val gstBps: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateInvoiceScreen(
    shops: List<ShopEntity>,
    bookers: List<BookerEntity>,
    products: List<ProductEntity>,
    nextInvoiceNoHint: String,
    onNavigate: (AppSection) -> Unit,
    onSaveInvoice: (
        invoiceNo: String?,
        dateMillis: Long,
        type: String,
        taxMode: String,
        shop: ShopEntity,
        booker: BookerEntity?,
        lines: List<DraftInvoiceLineInput>,
        paidAmountPaisa: Long,
        notes: String,
        andPrint: Boolean
    ) -> Unit
) {
    var invoiceNoText by remember(nextInvoiceNoHint) { mutableStateOf(nextInvoiceNoHint) }
    var invoiceType by remember { mutableStateOf("Sales") }
    var taxMode by remember { mutableStateOf("Without GST") }
    var selectedShop by remember { mutableStateOf<ShopEntity?>(null) }
    var selectedBooker by remember { mutableStateOf<BookerEntity?>(null) }
    var paidAmountText by remember { mutableStateOf("0") }
    var notesText by remember { mutableStateOf("") }

    var shopExpanded by remember { mutableStateOf(false) }
    var bookerExpanded by remember { mutableStateOf(false) }

    var productExpanded by remember { mutableStateOf(false) }
    var pickerProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var pickerQtyText by remember { mutableStateOf("1") }
    var pickerDiscountText by remember { mutableStateOf("0") }
    var pickerRateText by remember { mutableStateOf("") }

    val draftLines = remember { mutableStateListOf<EditableInvoiceLine>() }

    val withGst = taxMode == "With GST"
    val computedLines = draftLines.map { line ->
        line to MoneyMath.computeLineAmounts(
            qty = line.qty,
            ratePaisa = line.ratePaisa,
            discountBps = line.discountBps,
            explicitDiscountPaisa = null,
            gstBps = line.gstBps,
            withGst = withGst
        )
    }

    val subtotalPaisa = computedLines.sumOf { it.second.grossPaisa }
    val totalDiscountPaisa = computedLines.sumOf { it.second.discountPaisa }
    val afterDiscountPaisa = computedLines.sumOf { it.second.afterDiscountPaisa }
    val totalGstPaisa = computedLines.sumOf { it.second.gstPaisa }
    val grandTotalPaisa = computedLines.sumOf { it.second.totalPaisa }
    val paidPaisa = MoneyMath.parseRupeesToPaisa(paidAmountText).coerceIn(0L, grandTotalPaisa)
    val balanceDuePaisa = (grandTotalPaisa - paidPaisa).coerceAtLeast(0L)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Create New Invoice",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "All calculations run in exact PKR paisa integers and auto-post double-entry ledger entries.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (shops.isEmpty() || products.isEmpty()) {
            item {
                EmptyStateBanner(
                    icon = Icons.Default.Store,
                    title = if (shops.isEmpty()) "Add a Shop first" else "Add Products first",
                    message = "You need at least one Customer Shop and one Inventory Product before issuing an invoice.",
                    actionLabel = if (shops.isEmpty()) "Go to Shops" else "Go to Inventory",
                    onAction = {
                        onNavigate(if (shops.isEmpty()) AppSection.SHOPS else AppSection.INVENTORY)
                    }
                )
            }
        } else {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "1. Invoice Header & Customer",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = invoiceNoText,
                                onValueChange = { invoiceNoText = it },
                                label = { Text("Invoice No.") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )

                            Column(modifier = Modifier.weight(1f)) {
                                Text("Type", style = MaterialTheme.typography.labelMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Sales", "Return").forEach { t ->
                                        FilterChip(
                                            selected = invoiceType == t,
                                            onClick = { invoiceType = t },
                                            label = { Text(t) }
                                        )
                                    }
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text("Tax Mode", style = MaterialTheme.typography.labelMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Without GST", "With GST").forEach { m ->
                                        FilterChip(
                                            selected = taxMode == m,
                                            onClick = { taxMode = m },
                                            label = { Text(m) }
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ExposedDropdownMenuBox(
                                expanded = shopExpanded,
                                onExpandedChange = { shopExpanded = it },
                                modifier = Modifier.weight(1f)
                            ) {
                                OutlinedTextField(
                                    value = selectedShop?.let { "${it.shopName} (${it.addressArea})" } ?: "",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Bill To (Shop / Customer) *") },
                                    placeholder = { Text("Select shop") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(shopExpanded) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                )
                                ExposedDropdownMenu(
                                    expanded = shopExpanded,
                                    onDismissRequest = { shopExpanded = false }
                                ) {
                                    shops.forEach { shop ->
                                        DropdownMenuItem(
                                            text = { Text("${shop.shopName} • ${shop.phone}") },
                                            onClick = {
                                                selectedShop = shop
                                                if (shop.assignedBookerId.isNotBlank()) {
                                                    selectedBooker = bookers.firstOrNull {
                                                        it.bookerId == shop.assignedBookerId
                                                    }
                                                }
                                                shopExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            ExposedDropdownMenuBox(
                                expanded = bookerExpanded,
                                onExpandedChange = { bookerExpanded = it },
                                modifier = Modifier.weight(1f)
                            ) {
                                OutlinedTextField(
                                    value = selectedBooker?.name ?: "Direct Sale (No Booker)",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Booking & Sales Contact (Booker)") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(bookerExpanded) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                )
                                ExposedDropdownMenu(
                                    expanded = bookerExpanded,
                                    onDismissRequest = { bookerExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Direct Sale (No Booker)") },
                                        onClick = {
                                            selectedBooker = null
                                            bookerExpanded = false
                                        }
                                    )
                                    bookers.forEach { booker ->
                                        DropdownMenuItem(
                                            text = { Text("${booker.name} (${booker.area})") },
                                            onClick = {
                                                selectedBooker = booker
                                                bookerExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "2. Add Products",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ExposedDropdownMenuBox(
                                expanded = productExpanded,
                                onExpandedChange = { productExpanded = it },
                                modifier = Modifier.weight(2f)
                            ) {
                                OutlinedTextField(
                                    value = pickerProduct?.let { "${it.productCode} - ${it.name}" } ?: "",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Select Product") },
                                    placeholder = { Text("Choose SKU") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(productExpanded) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                )
                                ExposedDropdownMenu(
                                    expanded = productExpanded,
                                    onDismissRequest = { productExpanded = false }
                                ) {
                                    products.forEach { prod ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    "${prod.productCode} • ${prod.name} (${MoneyMath.formatPkr(prod.unitRatePaisa)}, Stock: ${prod.stockQty})"
                                                )
                                            },
                                            onClick = {
                                                pickerProduct = prod
                                                pickerRateText = MoneyMath.formatPaisaAsInput(prod.unitRatePaisa)
                                                productExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = pickerQtyText,
                                onValueChange = { pickerQtyText = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Qty") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(0.7f)
                            )

                            OutlinedTextField(
                                value = pickerRateText,
                                onValueChange = { pickerRateText = it },
                                label = { Text("Rate (Rs.)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(0.9f)
                            )

                            OutlinedTextField(
                                value = pickerDiscountText,
                                onValueChange = { pickerDiscountText = it },
                                label = { Text("Disc %") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(0.7f)
                            )

                            Button(
                                onClick = {
                                    val prod = pickerProduct ?: return@Button
                                    val qty = pickerQtyText.toLongOrNull()?.coerceAtLeast(1L) ?: 1L
                                    val rate = MoneyMath.parseRupeesToPaisa(pickerRateText)
                                        .takeIf { it > 0L } ?: prod.unitRatePaisa
                                    val discBps = MoneyMath.parsePercentToBps(pickerDiscountText)
                                    draftLines += EditableInvoiceLine(
                                        product = prod,
                                        qty = qty,
                                        ratePaisa = rate,
                                        discountBps = discBps,
                                        gstBps = prod.gstBps
                                    )
                                    pickerProduct = null
                                    pickerQtyText = "1"
                                    pickerDiscountText = "0"
                                    pickerRateText = ""
                                },
                                enabled = pickerProduct != null,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Add item")
                                Spacer(Modifier.width(4.dp))
                                Text("Add")
                            }
                        }

                        if (computedLines.isNotEmpty()) {
                            HorizontalDivider()
                            computedLines.forEachIndexed { idx, (line, calc) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(2f)) {
                                        Text(
                                            text = "${idx + 1}. ${line.product.name}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Code: ${line.product.productCode} • Qty: ${line.qty} x ${MoneyMath.formatPkr(line.ratePaisa)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        horizontalAlignment = Alignment.End
                                    ) {
                                        Text(
                                            text = "Disc: ${MoneyMath.formatPkr(calc.discountPaisa)} (${MoneyMath.formatBpsPercent(calc.discountBps)})",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        if (withGst) {
                                            Text(
                                                text = "GST: ${MoneyMath.formatPkr(calc.gstPaisa)} (${MoneyMath.formatBpsPercent(calc.gstBps)})",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                    Text(
                                        text = MoneyMath.formatPkr(calc.totalPaisa),
                                        style = MaterialTheme.typography.titleSmall.merge(MonoNumberStyle),
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    )
                                    IconButton(
                                        onClick = { draftLines.removeAt(idx) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Remove line",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "3. Payment & Totals Summary",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = paidAmountText,
                                    onValueChange = { paidAmountText = it },
                                    label = { Text("Paid Amount (Rs.)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = { paidAmountText = "0" }) {
                                        Text("Credit (Rs. 0)")
                                    }
                                    TextButton(onClick = {
                                        paidAmountText = MoneyMath.formatPaisaAsInput(grandTotalPaisa).ifEmpty { "0" }
                                    }) {
                                        Text("Full Paid")
                                    }
                                }
                                OutlinedTextField(
                                    value = notesText,
                                    onValueChange = { notesText = it },
                                    label = { Text("Notes (Optional)") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SummaryLine("Subtotal", MoneyMath.formatPkr(subtotalPaisa))
                                SummaryLine("Discount", "-${MoneyMath.formatPkr(totalDiscountPaisa)}")
                                SummaryLine("After Discount", MoneyMath.formatPkr(afterDiscountPaisa))
                                SummaryLine("GST", MoneyMath.formatPkr(totalGstPaisa))
                                SummaryLine("Paid", MoneyMath.formatPkr(paidPaisa), EmeraldAccent)
                                SummaryLine("Balance Due", MoneyMath.formatPkr(balanceDuePaisa), MaterialTheme.colorScheme.error)
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Grand Total",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = MoneyMath.formatPkr(grandTotalPaisa),
                                        style = MaterialTheme.typography.titleLarge.merge(MonoNumberStyle),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            val canSave = selectedShop != null && draftLines.isNotEmpty()
                            OutlinedButton(
                                onClick = {
                                    val shop = selectedShop ?: return@OutlinedButton
                                    onSaveInvoice(
                                        invoiceNoText,
                                        System.currentTimeMillis(),
                                        invoiceType,
                                        taxMode,
                                        shop,
                                        selectedBooker,
                                        draftLines.map {
                                            DraftInvoiceLineInput(
                                                productId = it.product.productId,
                                                productCode = it.product.productCode,
                                                productName = it.product.name,
                                                qty = it.qty,
                                                ratePaisa = it.ratePaisa,
                                                discountBps = it.discountBps,
                                                gstBps = it.gstBps
                                            )
                                        },
                                        paidPaisa,
                                        notesText,
                                        false
                                    )
                                    draftLines.clear()
                                    paidAmountText = "0"
                                    notesText = ""
                                },
                                enabled = canSave,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("save_invoice_button")
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Save Invoice")
                            }
                            Spacer(Modifier.width(10.dp))
                            Button(
                                onClick = {
                                    val shop = selectedShop ?: return@Button
                                    onSaveInvoice(
                                        invoiceNoText,
                                        System.currentTimeMillis(),
                                        invoiceType,
                                        taxMode,
                                        shop,
                                        selectedBooker,
                                        draftLines.map {
                                            DraftInvoiceLineInput(
                                                productId = it.product.productId,
                                                productCode = it.product.productCode,
                                                productName = it.product.name,
                                                qty = it.qty,
                                                ratePaisa = it.ratePaisa,
                                                discountBps = it.discountBps,
                                                gstBps = it.gstBps
                                            )
                                        },
                                        paidPaisa,
                                        notesText,
                                        true
                                    )
                                    draftLines.clear()
                                    paidAmountText = "0"
                                    notesText = ""
                                },
                                enabled = canSave,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("save_and_print_invoice_button")
                            ) {
                                Icon(Icons.Default.Print, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Save & Preview / Print")
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun SummaryLine(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.merge(MonoNumberStyle),
            fontWeight = FontWeight.SemiBold,
            color = color
        )
    }
}
