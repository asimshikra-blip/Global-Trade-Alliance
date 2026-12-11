package com.example.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.AiAccountantResponse
import com.example.data.firebase.AiAccountantService
import com.example.data.firebase.AiActionType
import com.example.data.firebase.CloudSyncRepository
import com.example.data.local.BookerEntity
import com.example.data.local.BusinessSettings
import com.example.data.local.ExpenseEntity
import com.example.data.local.InvoiceWithItems
import com.example.data.local.LedgerEntryEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SettingsDataStore
import com.example.data.local.ShopEntity
import com.example.data.repository.AccountingRepository
import com.example.data.repository.DraftInvoiceLineInput
import com.example.util.MoneyMath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

enum class AppSection(val label: String) {
    DASHBOARD("Dashboard"),
    CREATE_INVOICE("Create Invoice"),
    INVOICES_REPORTS("Invoices & Booker Reports"),
    SHOPS("Shops / Customers"),
    BOOKERS("Bookers"),
    INVENTORY("Inventory / Products"),
    EXPENSES_LEDGER("Expenses & Ledger"),
    SETTINGS("Settings")
}

data class SuppliedProductBreakdown(
    val productCode: String,
    val productName: String,
    val totalQty: Long,
    val totalAmountPaisa: Long
)

data class SearchAnalytics(
    val query: String,
    val matchingInvoices: List<InvoiceWithItems>,
    val totalSuppliedPaisa: Long,
    val totalPaidPaisa: Long,
    val totalBalanceDuePaisa: Long,
    val productBreakdown: List<SuppliedProductBreakdown>
)

data class DashboardKpis(
    val totalSalesPaisa: Long = 0L,
    val totalCollectedPaisa: Long = 0L,
    val totalReceivablePaisa: Long = 0L,
    val totalExpensesPaisa: Long = 0L,
    val inventoryValuePaisa: Long = 0L,
    val invoiceCount: Int = 0,
    val shopCount: Int = 0,
    val bookerCount: Int = 0,
    val productCount: Int = 0
)

sealed interface AiConfirmationCard {
    val cardId: String
    val isResolved: Boolean
    val resolutionNote: String?

    data class DraftInvoiceCard(
        override val cardId: String,
        val shop: ShopEntity?,
        val shopNameRequested: String,
        val booker: BookerEntity?,
        val bookerNameRequested: String,
        val type: String,
        val taxMode: String,
        val lineInputs: List<DraftInvoiceLineInput>,
        val missingProducts: List<String>,
        val paidAmountPaisa: Long,
        val estimatedGrandTotalPaisa: Long,
        override val isResolved: Boolean = false,
        override val resolutionNote: String? = null
    ) : AiConfirmationCard

    data class RecordPaymentCard(
        override val cardId: String,
        val targetInvoice: InvoiceWithItems?,
        val invoiceNoRequested: String,
        val paymentAmountPaisa: Long,
        val paymentAccount: String,
        override val isResolved: Boolean = false,
        override val resolutionNote: String? = null
    ) : AiConfirmationCard

    data class LogExpenseCard(
        override val cardId: String,
        val category: String,
        val description: String,
        val amountPaisa: Long,
        val paymentAccount: String,
        override val isResolved: Boolean = false,
        override val resolutionNote: String? = null
    ) : AiConfirmationCard
}

data class AiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val searchQueryHint: String? = null,
    val confirmationCard: AiConfirmationCard? = null,
    val isError: Boolean = false
)

sealed interface SyncState {
    data object Idle : SyncState
    data object Syncing : SyncState
    data class Success(val message: String) : SyncState
    data class Error(val message: String) : SyncState
}

class MainViewModel(
    private val repository: AccountingRepository,
    private val settingsStore: SettingsDataStore,
    private val cloudSyncRepository: CloudSyncRepository,
    private val aiService: AiAccountantService
) : ViewModel() {

    val bookers: StateFlow<List<BookerEntity>> = repository.bookersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val shops: StateFlow<List<ShopEntity>> = repository.shopsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val products: StateFlow<List<ProductEntity>> = repository.productsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val invoices: StateFlow<List<InvoiceWithItems>> = repository.invoicesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val expenses: StateFlow<List<ExpenseEntity>> = repository.expensesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val ledgerEntries: StateFlow<List<LedgerEntryEntity>> = repository.ledgerEntriesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val businessSettings: StateFlow<BusinessSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), BusinessSettings())

    private val _activeSection = MutableStateFlow(AppSection.DASHBOARD)
    val activeSection: StateFlow<AppSection> = _activeSection.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedInvoiceForPreview = MutableStateFlow<InvoiceWithItems?>(null)
    val selectedInvoiceForPreview: StateFlow<InvoiceWithItems?> = _selectedInvoiceForPreview.asStateFlow()

    private val _isAiSidebarOpen = MutableStateFlow(false)
    val isAiSidebarOpen: StateFlow<Boolean> = _isAiSidebarOpen.asStateFlow()

    private val _aiMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val aiMessages: StateFlow<List<AiChatMessage>> = _aiMessages.asStateFlow()

    private val _isAiThinking = MutableStateFlow(false)
    val isAiThinking: StateFlow<Boolean> = _isAiThinking.asStateFlow()

    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val dashboardKpis: StateFlow<DashboardKpis> = combine(
        invoices,
        expenses,
        products,
        shops,
        bookers
    ) { invList, expList, prodList, shopList, bookerList ->
        val salesInvoices = invList.filter { it.invoice.type == "Sales" }
        val returnInvoices = invList.filter { it.invoice.type == "Return" }
        val netSales = salesInvoices.sumOf { it.invoice.grandTotalPaisa } -
            returnInvoices.sumOf { it.invoice.grandTotalPaisa }
        val totalCollected = salesInvoices.sumOf { it.invoice.paidAmountPaisa }
        val totalReceivable = salesInvoices.sumOf { it.invoice.balanceDuePaisa }
        val totalExp = expList.sumOf { it.amountPaisa }
        val invValue = prodList.sumOf { it.unitRatePaisa * it.stockQty }

        DashboardKpis(
            totalSalesPaisa = netSales.coerceAtLeast(0L),
            totalCollectedPaisa = totalCollected,
            totalReceivablePaisa = totalReceivable,
            totalExpensesPaisa = totalExp,
            inventoryValuePaisa = invValue,
            invoiceCount = invList.size,
            shopCount = shopList.size,
            bookerCount = bookerList.size,
            productCount = prodList.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DashboardKpis())

    val searchAnalytics: StateFlow<SearchAnalytics> = combine(
        _searchQuery,
        invoices,
        shops,
        bookers
    ) { rawQuery, invList, shopList, bookerList ->
        val q = rawQuery.trim()
        val shopMap = shopList.associateBy { it.shopId }
        val bookerMap = bookerList.associateBy { it.bookerId }

        val matched = if (q.isEmpty()) {
            invList
        } else {
            val lq = q.lowercase()
            invList.filter { iw ->
                val inv = iw.invoice
                val liveShop = shopMap[inv.shopId]
                val liveBooker = bookerMap[inv.bookerId]
                inv.invoiceNo.lowercase().contains(lq) ||
                    inv.bookerNameSnapshot.lowercase().contains(lq) ||
                    (liveBooker?.name?.lowercase()?.contains(lq) == true) ||
                    (liveBooker?.phone?.lowercase()?.contains(lq) == true) ||
                    inv.shopNameSnapshot.lowercase().contains(lq) ||
                    inv.shopPhoneSnapshot.lowercase().contains(lq) ||
                    (liveShop?.shopName?.lowercase()?.contains(lq) == true) ||
                    (liveShop?.phone?.lowercase()?.contains(lq) == true) ||
                    (liveShop?.ownerName?.lowercase()?.contains(lq) == true) ||
                    iw.items.any { item ->
                        item.productCode.lowercase().contains(lq) ||
                            item.productName.lowercase().contains(lq)
                    }
            }
        }

        val salesMatched = matched.filter { it.invoice.type == "Sales" }
        val totalSupplied = salesMatched.sumOf { it.invoice.grandTotalPaisa }
        val totalPaid = salesMatched.sumOf { it.invoice.paidAmountPaisa }
        val totalDue = salesMatched.sumOf { it.invoice.balanceDuePaisa }

        val breakdownMap = linkedMapOf<String, SuppliedProductBreakdown>()
        salesMatched.forEach { iw ->
            iw.items.forEach { item ->
                val key = "${item.productCode}::${item.productName}"
                val prev = breakdownMap[key]
                breakdownMap[key] = if (prev == null) {
                    SuppliedProductBreakdown(
                        productCode = item.productCode,
                        productName = item.productName,
                        totalQty = item.qty,
                        totalAmountPaisa = item.totalPaisa
                    )
                } else {
                    prev.copy(
                        totalQty = prev.totalQty + item.qty,
                        totalAmountPaisa = prev.totalAmountPaisa + item.totalPaisa
                    )
                }
            }
        }

        SearchAnalytics(
            query = q,
            matchingInvoices = matched,
            totalSuppliedPaisa = totalSupplied,
            totalPaidPaisa = totalPaid,
            totalBalanceDuePaisa = totalDue,
            productBreakdown = breakdownMap.values.sortedByDescending { it.totalAmountPaisa }
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        SearchAnalytics("", emptyList(), 0L, 0L, 0L, emptyList())
    )

    fun navigateTo(section: AppSection) {
        _activeSection.value = section
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun openInvoicePreview(invoice: InvoiceWithItems?) {
        _selectedInvoiceForPreview.value = invoice
    }

    fun toggleAiSidebar(open: Boolean? = null) {
        _isAiSidebarOpen.value = open ?: !_isAiSidebarOpen.value
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showStatus(msg: String) {
        _statusMessage.value = msg
    }

    // --- Bookers ---
    fun saveBooker(bookerId: String?, name: String, phone: String, area: String) {
        if (name.isBlank()) {
            _statusMessage.value = "Booker name is required."
            return
        }
        viewModelScope.launch {
            repository.saveBooker(bookerId, name, phone, area)
            _statusMessage.value = if (bookerId == null) "Booker added." else "Booker updated."
        }
    }

    fun deleteBooker(bookerId: String) {
        viewModelScope.launch {
            repository.deleteBooker(bookerId)
            _statusMessage.value = "Booker removed."
        }
    }

    // --- Shops ---
    fun saveShop(
        shopId: String?,
        shopName: String,
        ownerName: String,
        phone: String,
        addressArea: String,
        assignedBookerId: String
    ) {
        if (shopName.isBlank()) {
            _statusMessage.value = "Shop name is required."
            return
        }
        viewModelScope.launch {
            repository.saveShop(shopId, shopName, ownerName, phone, addressArea, assignedBookerId)
            _statusMessage.value = if (shopId == null) "Shop added." else "Shop updated."
        }
    }

    fun deleteShop(shopId: String) {
        viewModelScope.launch {
            repository.deleteShop(shopId)
            _statusMessage.value = "Shop removed."
        }
    }

    // --- Products ---
    fun saveProduct(
        productId: String?,
        productCode: String,
        name: String,
        unitRateInput: String,
        stockQtyInput: String,
        gstPercentInput: String
    ) {
        if (productCode.isBlank() || name.isBlank()) {
            _statusMessage.value = "Product code and name are required."
            return
        }
        val ratePaisa = MoneyMath.parseRupeesToPaisa(unitRateInput)
        val stockQty = stockQtyInput.trim().toLongOrNull() ?: 0L
        val gstBps = MoneyMath.parsePercentToBps(gstPercentInput)
        viewModelScope.launch {
            repository.saveProduct(productId, productCode, name, ratePaisa, stockQty, gstBps)
            _statusMessage.value = if (productId == null) "Product added." else "Product updated."
        }
    }

    fun deleteProduct(productId: String) {
        viewModelScope.launch {
            repository.deleteProduct(productId)
            _statusMessage.value = "Product removed."
        }
    }

    // --- Invoices ---
    fun createInvoice(
        invoiceNoInput: String?,
        dateMillis: Long,
        type: String,
        taxMode: String,
        shop: ShopEntity,
        booker: BookerEntity?,
        lineInputs: List<DraftInvoiceLineInput>,
        paidAmountPaisa: Long,
        notes: String,
        onCreated: (InvoiceWithItems) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val created = repository.createInvoice(
                    invoiceNoInput = invoiceNoInput,
                    dateMillis = dateMillis,
                    type = type,
                    taxMode = taxMode,
                    shop = shop,
                    booker = booker,
                    lineInputs = lineInputs,
                    paidAmountPaisaInput = paidAmountPaisa,
                    notes = notes
                )
                _statusMessage.value = "Invoice ${created.invoice.invoiceNo} saved (${MoneyMath.formatPkr(created.invoice.grandTotalPaisa)})."
                onCreated(created)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Failed to create invoice."
            }
        }
    }

    fun recordInvoicePayment(invoiceId: String, amountPaisa: Long, paymentAccount: String = "Cash / Bank") {
        if (amountPaisa <= 0L) {
            _statusMessage.value = "Enter a valid payment amount."
            return
        }
        viewModelScope.launch {
            val updated = repository.recordInvoicePayment(invoiceId, amountPaisa, paymentAccount)
            if (updated != null) {
                val refreshed = invoices.value.firstOrNull { it.invoice.invoiceId == invoiceId }
                if (refreshed != null && _selectedInvoiceForPreview.value?.invoice?.invoiceId == invoiceId) {
                    _selectedInvoiceForPreview.value = refreshed
                }
                _statusMessage.value = "Payment recorded on ${updated.invoiceNo}. Status: ${updated.status}."
            }
        }
    }

    // --- Expenses ---
    fun recordExpense(
        dateMillis: Long,
        category: String,
        description: String,
        amountInput: String,
        paymentAccount: String
    ) {
        val amountPaisa = MoneyMath.parseRupeesToPaisa(amountInput)
        if (amountPaisa <= 0L || description.isBlank()) {
            _statusMessage.value = "Expense description and positive amount are required."
            return
        }
        viewModelScope.launch {
            repository.recordExpense(dateMillis, category, description, amountPaisa, paymentAccount)
            _statusMessage.value = "Expense recorded (${MoneyMath.formatPkr(amountPaisa)})."
        }
    }

    fun deleteExpense(expenseId: String) {
        viewModelScope.launch {
            repository.deleteExpense(expenseId)
            _statusMessage.value = "Expense deleted."
        }
    }

    // --- Business Settings & Logo ---
    fun updateBusinessProfile(name: String, subtitle: String, address: String, phone: String) {
        viewModelScope.launch {
            settingsStore.updateBusinessProfile(name, subtitle, address, phone)
            _statusMessage.value = "Invoice business profile saved."
        }
    }

    fun setCustomLogo(uri: Uri) {
        viewModelScope.launch {
            settingsStore.saveCustomLogoFromUri(uri)
            _statusMessage.value = "Custom company logo updated."
        }
    }

    fun resetCustomLogo() {
        viewModelScope.launch {
            settingsStore.clearCustomLogo()
            _statusMessage.value = "Restored default Friends Trading logo."
        }
    }

    // --- JSON Backup / Restore ---
    suspend fun generateBackupJson(): String = repository.exportJsonBackup()

    fun restoreFromBackupJson(json: String) {
        viewModelScope.launch {
            try {
                repository.restoreJsonBackup(json)
                _statusMessage.value = "Backup restored successfully."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = "Invalid backup file: ${e.localizedMessage}"
            }
        }
    }

    // --- Cloud Firestore Sync ---
    fun pushToCloud() {
        viewModelScope.launch {
            _syncState.value = SyncState.Syncing
            val snapshot = repository.getAllDataSnapshot()
            val settings = businessSettings.value
            val result = cloudSyncRepository.pushAllToCloud(snapshot, settings)
            result.onSuccess { summary ->
                settingsStore.updateLastCloudSync(System.currentTimeMillis())
                val msg = "Synced ${summary.syncedInvoices} invoices, ${summary.syncedShops} shops, ${summary.syncedProducts} products to Firestore."
                _syncState.value = SyncState.Success(msg)
                _statusMessage.value = msg
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Cloud sync failed."
                _syncState.value = SyncState.Error(msg)
                _statusMessage.value = msg
            }
        }
    }

    fun pullFromCloud() {
        viewModelScope.launch {
            _syncState.value = SyncState.Syncing
            val result = cloudSyncRepository.pullAllFromCloud()
            result.onSuccess { pulled ->
                repository.replaceAllFromCloud(
                    bookers = pulled.bookers,
                    shops = pulled.shops,
                    products = pulled.products,
                    invoices = pulled.invoices,
                    expenses = pulled.expenses,
                    ledgerEntries = pulled.ledgerEntries
                )
                pulled.businessSettings?.let { bs ->
                    settingsStore.updateBusinessProfile(
                        bs.businessName,
                        bs.businessSubtitle,
                        bs.businessAddress,
                        bs.businessPhone
                    )
                }
                settingsStore.updateLastCloudSync(System.currentTimeMillis())
                val msg = "Restored ${pulled.invoices.size} invoices and ${pulled.shops.size} shops from Firestore."
                _syncState.value = SyncState.Success(msg)
                _statusMessage.value = msg
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Cloud pull failed."
                _syncState.value = SyncState.Error(msg)
                _statusMessage.value = msg
            }
        }
    }

    // --- Gemini AI Accountant Assistant ---
    fun sendAiMessage(userText: String) {
        val trimmed = userText.trim()
        if (trimmed.isEmpty() || _isAiThinking.value) return

        _aiMessages.value = _aiMessages.value + AiChatMessage(isUser = true, text = trimmed)
        _isAiThinking.value = true

        viewModelScope.launch {
            try {
                val snapshot = repository.getAllDataSnapshot()
                val response = aiService.askAssistant(trimmed, snapshot)
                val confirmationCard = buildConfirmationCard(response)
                _aiMessages.value = _aiMessages.value + AiChatMessage(
                    isUser = false,
                    text = response.reply,
                    searchQueryHint = response.searchQuery.takeIf {
                        response.actionType == AiActionType.SEARCH_FILTER && it.isNotBlank()
                    },
                    confirmationCard = confirmationCard
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("MainViewModel", "AI Accountant error", e)
                _aiMessages.value = _aiMessages.value + AiChatMessage(
                    isUser = false,
                    text = e.localizedMessage ?: "AI Assistant request failed. Please try again.",
                    isError = true
                )
            } finally {
                _isAiThinking.value = false
            }
        }
    }

    private fun buildConfirmationCard(resp: AiAccountantResponse): AiConfirmationCard? {
        return when (resp.actionType) {
            AiActionType.CREATE_INVOICE -> {
                val matchedShop = shops.value.firstOrNull {
                    it.shopName.equals(resp.shopName, ignoreCase = true)
                } ?: shops.value.firstOrNull {
                    resp.shopName.isNotBlank() && it.shopName.contains(resp.shopName, ignoreCase = true)
                }
                val matchedBooker = if (resp.bookerName.isNotBlank()) {
                    bookers.value.firstOrNull { it.name.contains(resp.bookerName, ignoreCase = true) }
                } else {
                    matchedShop?.assignedBookerId?.let { id ->
                        bookers.value.firstOrNull { it.bookerId == id }
                    }
                }

                val missingProducts = mutableListOf<String>()
                val lineInputs = mutableListOf<DraftInvoiceLineInput>()
                val withGst = resp.taxMode == "With GST"
                var grandTotal = 0L

                for (li in resp.lineItems) {
                    val product = products.value.firstOrNull { p ->
                        (li.productCode.isNotBlank() && p.productCode.equals(li.productCode, ignoreCase = true)) ||
                            (li.productName.isNotBlank() && p.name.contains(li.productName, ignoreCase = true))
                    }
                    if (product == null) {
                        missingProducts += li.productName.ifBlank { li.productCode }
                    } else {
                        val discBps = (li.discountPercent * 100).toInt().coerceIn(0, 10000)
                        val computed = MoneyMath.computeLineAmounts(
                            qty = li.qty,
                            ratePaisa = product.unitRatePaisa,
                            discountBps = discBps,
                            explicitDiscountPaisa = null,
                            gstBps = product.gstBps,
                            withGst = withGst
                        )
                        grandTotal += computed.totalPaisa
                        lineInputs += DraftInvoiceLineInput(
                            productId = product.productId,
                            productCode = product.productCode,
                            productName = product.name,
                            qty = li.qty,
                            ratePaisa = product.unitRatePaisa,
                            discountBps = discBps,
                            gstBps = product.gstBps
                        )
                    }
                }

                AiConfirmationCard.DraftInvoiceCard(
                    cardId = UUID.randomUUID().toString(),
                    shop = matchedShop,
                    shopNameRequested = resp.shopName,
                    booker = matchedBooker,
                    bookerNameRequested = resp.bookerName,
                    type = resp.invoiceType,
                    taxMode = resp.taxMode,
                    lineInputs = lineInputs,
                    missingProducts = missingProducts,
                    paidAmountPaisa = resp.paidAmountPaisa,
                    estimatedGrandTotalPaisa = grandTotal
                )
            }

            AiActionType.RECORD_PAYMENT -> {
                val targetInv = invoices.value.firstOrNull {
                    resp.invoiceNo.isNotBlank() && it.invoice.invoiceNo.equals(resp.invoiceNo, ignoreCase = true)
                } ?: invoices.value.firstOrNull {
                    resp.shopName.isNotBlank() &&
                        it.invoice.shopNameSnapshot.contains(resp.shopName, ignoreCase = true) &&
                        it.invoice.balanceDuePaisa > 0L
                }
                AiConfirmationCard.RecordPaymentCard(
                    cardId = UUID.randomUUID().toString(),
                    targetInvoice = targetInv,
                    invoiceNoRequested = resp.invoiceNo.ifBlank { resp.shopName },
                    paymentAmountPaisa = resp.paidAmountPaisa,
                    paymentAccount = resp.paymentAccount
                )
            }

            AiActionType.LOG_EXPENSE -> {
                AiConfirmationCard.LogExpenseCard(
                    cardId = UUID.randomUUID().toString(),
                    category = resp.expenseCategory.ifBlank { "General" },
                    description = resp.expenseDescription.ifBlank { resp.expenseCategory },
                    amountPaisa = resp.expenseAmountPaisa,
                    paymentAccount = resp.paymentAccount
                )
            }

            AiActionType.NONE, AiActionType.SEARCH_FILTER -> null
        }
    }

    fun confirmAiAction(messageId: String, card: AiConfirmationCard) {
        viewModelScope.launch {
            when (card) {
                is AiConfirmationCard.DraftInvoiceCard -> {
                    val shop = card.shop ?: return@launch
                    if (card.lineInputs.isEmpty()) return@launch
                    val created = repository.createInvoice(
                        invoiceNoInput = null,
                        dateMillis = System.currentTimeMillis(),
                        type = card.type,
                        taxMode = card.taxMode,
                        shop = shop,
                        booker = card.booker,
                        lineInputs = card.lineInputs,
                        paidAmountPaisaInput = card.paidAmountPaisa,
                        notes = "Drafted via AI Accountant"
                    )
                    markAiCardResolved(messageId, "Saved ${created.invoice.invoiceNo} (${MoneyMath.formatPkr(created.invoice.grandTotalPaisa)})")
                }

                is AiConfirmationCard.RecordPaymentCard -> {
                    val inv = card.targetInvoice ?: return@launch
                    val updated = repository.recordInvoicePayment(
                        invoiceId = inv.invoice.invoiceId,
                        paymentAmountPaisa = card.paymentAmountPaisa,
                        paymentAccount = card.paymentAccount
                    )
                    if (updated != null) {
                        markAiCardResolved(messageId, "Payment saved on ${updated.invoiceNo}. Status: ${updated.status}")
                    }
                }

                is AiConfirmationCard.LogExpenseCard -> {
                    if (card.amountPaisa <= 0L) return@launch
                    repository.recordExpense(
                        dateMillis = System.currentTimeMillis(),
                        category = card.category,
                        description = card.description,
                        amountPaisa = card.amountPaisa,
                        paymentAccount = card.paymentAccount
                    )
                    markAiCardResolved(messageId, "Expense saved: ${MoneyMath.formatPkr(card.amountPaisa)}")
                }
            }
        }
    }

    fun dismissAiAction(messageId: String) {
        markAiCardResolved(messageId, "Cancelled")
    }

    private fun markAiCardResolved(messageId: String, note: String) {
        _aiMessages.value = _aiMessages.value.map { msg ->
            if (msg.id == messageId && msg.confirmationCard != null) {
                val updatedCard = when (val c = msg.confirmationCard) {
                    is AiConfirmationCard.DraftInvoiceCard -> c.copy(isResolved = true, resolutionNote = note)
                    is AiConfirmationCard.RecordPaymentCard -> c.copy(isResolved = true, resolutionNote = note)
                    is AiConfirmationCard.LogExpenseCard -> c.copy(isResolved = true, resolutionNote = note)
                }
                msg.copy(confirmationCard = updatedCard)
            } else msg
        }
        _statusMessage.value = note
    }

    fun applyAiSearchFilter(query: String) {
        _searchQuery.value = query
        _activeSection.value = AppSection.INVOICES_REPORTS
    }
}
