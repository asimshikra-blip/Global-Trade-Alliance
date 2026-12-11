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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.BookerEntity
import com.example.data.local.InvoiceWithItems
import com.example.data.local.ProductEntity
import com.example.data.local.ShopEntity
import com.example.ui.components.EmptyStateBanner
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.MonoNumberStyle
import com.example.util.MoneyMath

@Composable
fun BookersScreen(
    bookers: List<BookerEntity>,
    invoices: List<InvoiceWithItems>,
    onSaveBooker: (id: String?, name: String, phone: String, area: String) -> Unit,
    onDeleteBooker: (String) -> Unit
) {
    var filter by remember { mutableStateOf("") }
    var editingBooker by remember { mutableStateOf<BookerEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = remember(bookers, filter) {
        if (filter.isBlank()) bookers
        else bookers.filter {
            it.name.contains(filter, ignoreCase = true) ||
                it.phone.contains(filter, ignoreCase = true) ||
                it.area.contains(filter, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Bookers (Sales Representatives)",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Manage sales bookers, areas, and track supplied totals",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Add Booker")
                }
            }
        }

        item {
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it },
                placeholder = { Text("Filter bookers by name, phone, or area...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateBanner(
                    icon = Icons.Default.Badge,
                    title = "No bookers added yet",
                    message = "Add your sales bookers to assign them to shops and track sales performance.",
                    actionLabel = "Add First Booker",
                    onAction = { showAddDialog = true }
                )
            }
        } else {
            items(filtered, key = { it.bookerId }) { b ->
                val bSales = invoices.filter {
                    it.invoice.type == "Sales" && it.invoice.bookerId == b.bookerId
                }
                val supplied = bSales.sumOf { it.invoice.grandTotalPaisa }
                val due = bSales.sumOf { it.invoice.balanceDuePaisa }
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(b.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Area: ${b.area.ifBlank { "N/A" }} • Phone: ${b.phone.ifBlank { "N/A" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${bSales.size} bills • Supplied: ${MoneyMath.formatPkr(supplied)} • Due: ${MoneyMath.formatPkr(due)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row {
                            IconButton(
                                onClick = { editingBooker = b },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit booker")
                            }
                            IconButton(
                                onClick = { onDeleteBooker(b.bookerId) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete booker", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAddDialog || editingBooker != null) {
        BookerDialog(
            initial = editingBooker,
            onDismiss = {
                showAddDialog = false
                editingBooker = null
            },
            onSave = { name, phone, area ->
                onSaveBooker(editingBooker?.bookerId, name, phone, area)
                showAddDialog = false
                editingBooker = null
            }
        )
    }
}

@Composable
private fun BookerDialog(
    initial: BookerEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var phone by remember(initial) { mutableStateOf(initial?.phone ?: "") }
    var area by remember(initial) { mutableStateOf(initial?.area ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Booker" else "Edit Booker") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Booker Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = area,
                    onValueChange = { area = it },
                    label = { Text("Assigned Area / Route") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, phone, area) },
                enabled = name.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ShopsScreen(
    shops: List<ShopEntity>,
    bookers: List<BookerEntity>,
    invoices: List<InvoiceWithItems>,
    onSaveShop: (id: String?, shopName: String, ownerName: String, phone: String, area: String, bookerId: String) -> Unit,
    onDeleteShop: (String) -> Unit
) {
    var filter by remember { mutableStateOf("") }
    var editingShop by remember { mutableStateOf<ShopEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val bookerMap = remember(bookers) { bookers.associateBy { it.bookerId } }
    val filtered = remember(shops, filter) {
        if (filter.isBlank()) shops
        else shops.filter {
            it.shopName.contains(filter, ignoreCase = true) ||
                it.ownerName.contains(filter, ignoreCase = true) ||
                it.phone.contains(filter, ignoreCase = true) ||
                it.addressArea.contains(filter, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Shops / Customers",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Customer accounts, assigned bookers, and outstanding balances",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Add Shop")
                }
            }
        }

        item {
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it },
                placeholder = { Text("Filter shops by name, owner, phone, or area...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateBanner(
                    icon = Icons.Default.Store,
                    title = "No shops added yet",
                    message = "Add customer shops and link them to your sales bookers.",
                    actionLabel = "Add First Shop",
                    onAction = { showAddDialog = true }
                )
            }
        } else {
            items(filtered, key = { it.shopId }) { s ->
                val bookerName = bookerMap[s.assignedBookerId]?.name ?: "Unassigned"
                val shopDue = invoices.filter {
                    it.invoice.type == "Sales" && it.invoice.shopId == s.shopId
                }.sumOf { it.invoice.balanceDuePaisa }
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.shopName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Owner: ${s.ownerName.ifBlank { "N/A" }} • Phone: ${s.phone.ifBlank { "N/A" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Area: ${s.addressArea.ifBlank { "N/A" }} • Booker: $bookerName",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Balance Due: ${MoneyMath.formatPkr(shopDue)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (shopDue > 0L) MaterialTheme.colorScheme.error else EmeraldAccent
                            )
                        }
                        Row {
                            IconButton(
                                onClick = { editingShop = s },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit shop")
                            }
                            IconButton(
                                onClick = { onDeleteShop(s.shopId) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete shop", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAddDialog || editingShop != null) {
        ShopDialog(
            initial = editingShop,
            bookers = bookers,
            onDismiss = {
                showAddDialog = false
                editingShop = null
            },
            onSave = { shopName, ownerName, phone, area, bookerId ->
                onSaveShop(editingShop?.shopId, shopName, ownerName, phone, area, bookerId)
                showAddDialog = false
                editingShop = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShopDialog(
    initial: ShopEntity?,
    bookers: List<BookerEntity>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit
) {
    var shopName by remember(initial) { mutableStateOf(initial?.shopName ?: "") }
    var ownerName by remember(initial) { mutableStateOf(initial?.ownerName ?: "") }
    var phone by remember(initial) { mutableStateOf(initial?.phone ?: "") }
    var area by remember(initial) { mutableStateOf(initial?.addressArea ?: "") }
    var assignedBookerId by remember(initial) { mutableStateOf(initial?.assignedBookerId ?: "") }
    var bookerMenuOpen by remember { mutableStateOf(false) }

    val selectedBookerName = bookers.firstOrNull { it.bookerId == assignedBookerId }?.name ?: "None"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Shop / Customer" else "Edit Shop") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = shopName,
                    onValueChange = { shopName = it },
                    label = { Text("Shop Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ownerName,
                    onValueChange = { ownerName = it },
                    label = { Text("Owner / Contact Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = area,
                    onValueChange = { area = it },
                    label = { Text("Address / Area") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ExposedDropdownMenuBox(
                    expanded = bookerMenuOpen,
                    onExpandedChange = { bookerMenuOpen = it }
                ) {
                    OutlinedTextField(
                        value = selectedBookerName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Assigned Booker") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(bookerMenuOpen) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = bookerMenuOpen,
                        onDismissRequest = { bookerMenuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("None") },
                            onClick = {
                                assignedBookerId = ""
                                bookerMenuOpen = false
                            }
                        )
                        bookers.forEach { b ->
                            DropdownMenuItem(
                                text = { Text("${b.name} (${b.area})") },
                                onClick = {
                                    assignedBookerId = b.bookerId
                                    bookerMenuOpen = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(shopName, ownerName, phone, area, assignedBookerId) },
                enabled = shopName.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun InventoryScreen(
    products: List<ProductEntity>,
    onSaveProduct: (id: String?, code: String, name: String, rateInput: String, stockInput: String, gstInput: String) -> Unit,
    onDeleteProduct: (String) -> Unit
) {
    var filter by remember { mutableStateOf("") }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = remember(products, filter) {
        if (filter.isBlank()) products
        else products.filter {
            it.productCode.contains(filter, ignoreCase = true) ||
                it.name.contains(filter, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Inventory / Products",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Manage SKU codes, PKR unit rates, stock quantities, and GST %",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Add Product")
                }
            }
        }

        item {
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it },
                placeholder = { Text("Filter products by SKU code or name...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateBanner(
                    icon = Icons.Default.Inventory2,
                    title = "Inventory is empty",
                    message = "Add your products with unique product codes, unit rates in Rs., stock counts, and GST %.",
                    actionLabel = "Add First Product",
                    onAction = { showAddDialog = true }
                )
            }
        } else {
            items(filtered, key = { it.productId }) { p ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = p.productCode,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Text(p.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Rate: ${MoneyMath.formatPkr(p.unitRatePaisa)} • Stock: ${p.stockQty} • GST: ${MoneyMath.formatBpsPercent(p.gstBps)}",
                                style = MaterialTheme.typography.bodySmall.merge(MonoNumberStyle),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row {
                            IconButton(
                                onClick = { editingProduct = p },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit product")
                            }
                            IconButton(
                                onClick = { onDeleteProduct(p.productId) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete product", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAddDialog || editingProduct != null) {
        ProductDialog(
            initial = editingProduct,
            onDismiss = {
                showAddDialog = false
                editingProduct = null
            },
            onSave = { code, name, rate, stock, gst ->
                onSaveProduct(editingProduct?.productId, code, name, rate, stock, gst)
                showAddDialog = false
                editingProduct = null
            }
        )
    }
}

@Composable
private fun ProductDialog(
    initial: ProductEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit
) {
    var code by remember(initial) { mutableStateOf(initial?.productCode ?: "") }
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var rate by remember(initial) {
        mutableStateOf(initial?.let { MoneyMath.formatPaisaAsInput(it.unitRatePaisa) } ?: "")
    }
    var stock by remember(initial) { mutableStateOf(initial?.stockQty?.toString() ?: "0") }
    var gst by remember(initial) {
        mutableStateOf(initial?.let { MoneyMath.formatBpsAsInput(it.gstBps) } ?: "18")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Product" else "Edit Product") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Product Code (SKU) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Product Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = rate,
                    onValueChange = { rate = it },
                    label = { Text("Unit Rate (Rs.) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = stock,
                        onValueChange = { stock = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Stock Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = gst,
                        onValueChange = { gst = it },
                        label = { Text("GST %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(code, name, rate, stock, gst) },
                enabled = code.isNotBlank() && name.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
