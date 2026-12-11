package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.AiAccountantService
import com.example.data.firebase.CloudSyncRepository
import com.example.data.firebase.authStateFlow
import com.example.data.firebase.configureAppCheck
import com.example.data.local.AppDatabase
import com.example.data.local.InvoiceWithItems
import com.example.data.local.SettingsDataStore
import com.example.data.repository.AccountingRepository
import com.example.ui.components.SplashOverlay
import com.example.ui.screens.AiAccountantPanel
import com.example.ui.screens.BookersScreen
import com.example.ui.screens.CreateInvoiceScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExpensesLedgerScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.InvoicePreviewDialog
import com.example.ui.screens.InvoicesReportsScreen
import com.example.ui.screens.RecordPaymentDialog
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShopsScreen
import com.example.ui.theme.AirCoreAccountingTheme
import com.example.ui.theme.EmeraldAccent
import com.example.viewmodel.AppSection
import com.example.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            AirCoreAccountingTheme {
                val vm: MainViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val db = AppDatabase.getInstance(app)
                            val repository = AccountingRepository(db.accountingDao())
                            val settingsStore = SettingsDataStore(app)
                            val firestoreDbId = app.getString(R.string.firestore_database_id)
                            val firestore = FirebaseFirestore.getInstance(firestoreDbId)
                            val cloudSync = CloudSyncRepository(firestore)
                            val aiService = AiAccountantService()
                            MainViewModel(
                                repository = repository,
                                settingsStore = settingsStore,
                                cloudSyncRepository = cloudSync,
                                aiService = aiService
                            )
                        }
                    }
                )
                AirCoreAppRoot(vm)
            }
        }
    }
}

private fun AppSection.icon(): ImageVector = when (this) {
    AppSection.DASHBOARD -> Icons.Default.Dashboard
    AppSection.CREATE_INVOICE -> Icons.Default.AddCircle
    AppSection.INVOICES_REPORTS -> Icons.Default.ReceiptLong
    AppSection.SHOPS -> Icons.Default.Store
    AppSection.BOOKERS -> Icons.Default.Badge
    AppSection.INVENTORY -> Icons.Default.Inventory2
    AppSection.EXPENSES_LEDGER -> Icons.Default.AccountBalance
    AppSection.SETTINGS -> Icons.Default.Settings
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AirCoreAppRoot(viewModel: MainViewModel) {
    val activeSection by viewModel.activeSection.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchAnalytics by viewModel.searchAnalytics.collectAsStateWithLifecycle()
    val kpis by viewModel.dashboardKpis.collectAsStateWithLifecycle()
    val bookers by viewModel.bookers.collectAsStateWithLifecycle()
    val shops by viewModel.shops.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val invoices by viewModel.invoices.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val ledgerEntries by viewModel.ledgerEntries.collectAsStateWithLifecycle()
    val settings by viewModel.businessSettings.collectAsStateWithLifecycle()
    val previewInvoice by viewModel.selectedInvoiceForPreview.collectAsStateWithLifecycle()
    val isAiOpen by viewModel.isAiSidebarOpen.collectAsStateWithLifecycle()
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val isAiThinking by viewModel.isAiThinking.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val currentUser by Firebase.auth.authStateFlow().collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    var showSplash by remember { mutableStateOf(true) }
    var paymentDialogInvoice by remember { mutableStateOf<InvoiceWithItems?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        delay(1100L)
        showSplash = false
    }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    // Handle Back button cleanly across custom section switching & AI panel
    BackHandler(enabled = previewInvoice != null || isAiOpen || activeSection != AppSection.DASHBOARD) {
        when {
            previewInvoice != null -> viewModel.openInvoicePreview(null)
            isAiOpen -> viewModel.toggleAiSidebar(false)
            activeSection != AppSection.DASHBOARD -> viewModel.navigateTo(AppSection.DASHBOARD)
        }
    }

    val nextInvoiceNo = remember(invoices) {
        val maxNum = invoices.mapNotNull { it.invoice.invoiceNo.removePrefix("INV-").toIntOrNull() }.maxOrNull() ?: 0
        "INV-${(maxNum + 1).toString().padStart(4, '0')}"
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isDesktopWide = maxWidth >= 900.dp
            val isMediumTablet = maxWidth in 600.dp..899.dp

            if (isDesktopWide) {
                // Desktop / Wide Tablet Layout: Permanent Sidebar + Content + Collapsible AI Sidebar
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    PermanentDrawerSheet(
                        modifier = Modifier.width(268.dp),
                        drawerContainerColor = MaterialTheme.colorScheme.surface
                    ) {
                        SidebarBrandingHeader()
                        HorizontalDivider()
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 8.dp)
                        ) {
                            AppSection.entries.forEach { section ->
                                NavigationDrawerItem(
                                    icon = { Icon(section.icon(), contentDescription = null) },
                                    label = { Text(section.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    selected = activeSection == section,
                                    onClick = { viewModel.navigateTo(section) },
                                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                )
                            }
                        }
                        HorizontalDivider()
                        Box(modifier = Modifier.padding(12.dp)) {
                            TextButton(
                                onClick = { viewModel.toggleAiSidebar() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = EmeraldAccent)
                                Spacer(Modifier.width(8.dp))
                                Text(if (isAiOpen) "Hide AI Accountant" else "Open AI Accountant")
                            }
                        }
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f),
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets.safeDrawing,
                        topBar = {
                            TopAppBar(
                                title = { Text(activeSection.label, fontWeight = FontWeight.SemiBold) },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ),
                                actions = {
                                    TextButton(
                                        onClick = { viewModel.toggleAiSidebar() },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = EmeraldAccent)
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (isAiOpen) "Close AI" else "AI Accountant")
                                    }
                                }
                            )
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            SectionContentRouter(
                                activeSection = activeSection,
                                isWideScreen = true,
                                viewModel = viewModel,
                                kpis = kpis,
                                searchQuery = searchQuery,
                                searchAnalytics = searchAnalytics,
                                bookers = bookers,
                                shops = shops,
                                products = products,
                                invoices = invoices,
                                expenses = expenses,
                                ledgerEntries = ledgerEntries,
                                settings = settings,
                                currentUser = currentUser,
                                syncState = syncState,
                                nextInvoiceNo = nextInvoiceNo,
                                onOpenPaymentDialog = { paymentDialogInvoice = it }
                            )
                        }
                    }

                    AnimatedVisibility(visible = isAiOpen) {
                        AiAccountantPanel(
                            messages = aiMessages,
                            isThinking = isAiThinking,
                            onSendMessage = viewModel::sendAiMessage,
                            onConfirmAction = viewModel::confirmAiAction,
                            onDismissAction = viewModel::dismissAiAction,
                            onApplySearch = { q ->
                                viewModel.applyAiSearchFilter(q)
                            },
                            onClose = { viewModel.toggleAiSidebar(false) },
                            modifier = Modifier
                                .width(360.dp)
                                .fillMaxHeight()
                        )
                    }
                }
            } else {
                // Mobile / Medium Tablet Layout: ModalDrawer + (NavigationRail on Medium OR NavigationBar on Compact) + AI Modal Bottom Sheet
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(modifier = Modifier.width(280.dp)) {
                            SidebarBrandingHeader()
                            HorizontalDivider()
                            Column(
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = 8.dp)
                            ) {
                                AppSection.entries.forEach { section ->
                                    NavigationDrawerItem(
                                        icon = { Icon(section.icon(), contentDescription = null) },
                                        label = { Text(section.label) },
                                        selected = activeSection == section,
                                        onClick = {
                                            viewModel.navigateTo(section)
                                            scope.launch { drawerState.close() }
                                        },
                                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                    )
                                }
                            }
                        }
                    }
                ) {
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets.safeDrawing,
                        topBar = {
                            TopAppBar(
                                title = {
                                    Column {
                                        Text(
                                            text = activeSection.label,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "AirCore Studios Accounting Software",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                },
                                navigationIcon = {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Default.Menu, contentDescription = "Open Navigation Menu")
                                    }
                                },
                                actions = {
                                    IconButton(
                                        onClick = { viewModel.toggleAiSidebar(true) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            Icons.Default.AutoAwesome,
                                            contentDescription = "Open AI Accountant",
                                            tint = EmeraldAccent
                                        )
                                    }
                                }
                            )
                        },
                        bottomBar = {
                            if (!isMediumTablet) {
                                NavigationBar {
                                    listOf(
                                        AppSection.DASHBOARD to "Home",
                                        AppSection.CREATE_INVOICE to "Bill",
                                        AppSection.INVOICES_REPORTS to "Invoices",
                                        AppSection.EXPENSES_LEDGER to "Ledger"
                                    ).forEach { (section, shortLabel) ->
                                        NavigationBarItem(
                                            selected = activeSection == section,
                                            onClick = { viewModel.navigateTo(section) },
                                            icon = { Icon(section.icon(), contentDescription = shortLabel) },
                                            label = { Text(shortLabel) }
                                        )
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
                            if (isMediumTablet) {
                                NavigationRail {
                                    AppSection.entries.forEach { section ->
                                        NavigationRailItem(
                                            selected = activeSection == section,
                                            onClick = { viewModel.navigateTo(section) },
                                            icon = { Icon(section.icon(), contentDescription = section.label) },
                                            label = { Text(section.label.split(" ").first()) }
                                        )
                                    }
                                }
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                SectionContentRouter(
                                    activeSection = activeSection,
                                    isWideScreen = isMediumTablet,
                                    viewModel = viewModel,
                                    kpis = kpis,
                                    searchQuery = searchQuery,
                                    searchAnalytics = searchAnalytics,
                                    bookers = bookers,
                                    shops = shops,
                                    products = products,
                                    invoices = invoices,
                                    expenses = expenses,
                                    ledgerEntries = ledgerEntries,
                                    settings = settings,
                                    currentUser = currentUser,
                                    syncState = syncState,
                                    nextInvoiceNo = nextInvoiceNo,
                                    onOpenPaymentDialog = { paymentDialogInvoice = it }
                                )
                            }
                        }
                    }
                }

                if (isAiOpen) {
                    ModalBottomSheet(
                        onDismissRequest = { viewModel.toggleAiSidebar(false) },
                        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                    ) {
                        AiAccountantPanel(
                            messages = aiMessages,
                            isThinking = isAiThinking,
                            onSendMessage = viewModel::sendAiMessage,
                            onConfirmAction = viewModel::confirmAiAction,
                            onDismissAction = viewModel::dismissAiAction,
                            onApplySearch = { q ->
                                viewModel.toggleAiSidebar(false)
                                viewModel.applyAiSearchFilter(q)
                            },
                            onClose = { viewModel.toggleAiSidebar(false) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(560.dp)
                        )
                    }
                }
            }
        }

        // Invoice Preview & Print/Save PDF Dialog
        previewInvoice?.let { iw ->
            InvoicePreviewDialog(
                invoiceWithItems = iw,
                settings = settings,
                onDismiss = { viewModel.openInvoicePreview(null) },
                onRecordPaymentClick = { paymentDialogInvoice = iw }
            )
        }

        // Record Payment Dialog
        paymentDialogInvoice?.let { iw ->
            RecordPaymentDialog(
                invoiceWithItems = iw,
                onDismiss = { paymentDialogInvoice = null },
                onConfirmPayment = { amountPaisa, account ->
                    viewModel.recordInvoicePayment(iw.invoice.invoiceId, amountPaisa, account)
                    paymentDialogInvoice = null
                }
            )
        }

        // Launch Splash Screen
        SplashOverlay(
            visible = showSplash,
            onDismiss = { showSplash = false }
        )
    }
}

@Composable
private fun SidebarBrandingHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_aircore_mark),
            contentDescription = "AirCore Studios Logo",
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp)),
            contentScale = ContentScale.Crop
        )
        Column {
            Text(
                text = "AirCore Studios",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Accounting Software",
                style = MaterialTheme.typography.labelMedium,
                color = EmeraldAccent,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun SectionContentRouter(
    activeSection: AppSection,
    isWideScreen: Boolean,
    viewModel: MainViewModel,
    kpis: com.example.viewmodel.DashboardKpis,
    searchQuery: String,
    searchAnalytics: com.example.viewmodel.SearchAnalytics,
    bookers: List<com.example.data.local.BookerEntity>,
    shops: List<com.example.data.local.ShopEntity>,
    products: List<com.example.data.local.ProductEntity>,
    invoices: List<InvoiceWithItems>,
    expenses: List<com.example.data.local.ExpenseEntity>,
    ledgerEntries: List<com.example.data.local.LedgerEntryEntity>,
    settings: com.example.data.local.BusinessSettings,
    currentUser: com.google.firebase.auth.FirebaseUser?,
    syncState: com.example.viewmodel.SyncState,
    nextInvoiceNo: String,
    onOpenPaymentDialog: (InvoiceWithItems) -> Unit
) {
    when (activeSection) {
        AppSection.DASHBOARD -> DashboardScreen(
            kpis = kpis,
            searchQuery = searchQuery,
            searchAnalytics = searchAnalytics,
            recentInvoices = invoices,
            isWideScreen = isWideScreen,
            onSearchQueryChange = viewModel::updateSearchQuery,
            onNavigate = viewModel::navigateTo,
            onPreviewInvoice = viewModel::openInvoicePreview,
            onRecordPayment = onOpenPaymentDialog
        )

        AppSection.CREATE_INVOICE -> CreateInvoiceScreen(
            shops = shops,
            bookers = bookers,
            products = products,
            nextInvoiceNoHint = nextInvoiceNo,
            onNavigate = viewModel::navigateTo,
            onSaveInvoice = { invoiceNo, dateMillis, type, taxMode, shop, booker, lines, paidPaisa, notes, andPrint ->
                viewModel.createInvoice(
                    invoiceNoInput = invoiceNo,
                    dateMillis = dateMillis,
                    type = type,
                    taxMode = taxMode,
                    shop = shop,
                    booker = booker,
                    lineInputs = lines,
                    paidAmountPaisa = paidPaisa,
                    notes = notes
                ) { created ->
                    if (andPrint) {
                        viewModel.openInvoicePreview(created)
                    } else {
                        viewModel.navigateTo(AppSection.INVOICES_REPORTS)
                    }
                }
            }
        )

        AppSection.INVOICES_REPORTS -> InvoicesReportsScreen(
            searchQuery = searchQuery,
            searchAnalytics = searchAnalytics,
            bookers = bookers,
            allInvoices = invoices,
            onSearchQueryChange = viewModel::updateSearchQuery,
            onPreviewInvoice = viewModel::openInvoicePreview,
            onRecordPayment = onOpenPaymentDialog,
            onCreateInvoiceClick = { viewModel.navigateTo(AppSection.CREATE_INVOICE) }
        )

        AppSection.SHOPS -> ShopsScreen(
            shops = shops,
            bookers = bookers,
            invoices = invoices,
            onSaveShop = viewModel::saveShop,
            onDeleteShop = viewModel::deleteShop
        )

        AppSection.BOOKERS -> BookersScreen(
            bookers = bookers,
            invoices = invoices,
            onSaveBooker = viewModel::saveBooker,
            onDeleteBooker = viewModel::deleteBooker
        )

        AppSection.INVENTORY -> InventoryScreen(
            products = products,
            onSaveProduct = viewModel::saveProduct,
            onDeleteProduct = viewModel::deleteProduct
        )

        AppSection.EXPENSES_LEDGER -> ExpensesLedgerScreen(
            expenses = expenses,
            ledgerEntries = ledgerEntries,
            onAddExpense = viewModel::recordExpense,
            onDeleteExpense = viewModel::deleteExpense
        )

        AppSection.SETTINGS -> SettingsScreen(
            settings = settings,
            currentUser = currentUser,
            syncState = syncState,
            onSaveBusinessProfile = viewModel::updateBusinessProfile,
            onPickCustomLogo = viewModel::setCustomLogo,
            onResetLogo = viewModel::resetCustomLogo,
            onExportJsonBackup = viewModel::generateBackupJson,
            onRestoreJsonBackup = viewModel::restoreFromBackupJson,
            onPushToCloud = viewModel::pushToCloud,
            onPullFromCloud = viewModel::pullFromCloud,
            onShowMessage = viewModel::showStatus
        )
    }
}
