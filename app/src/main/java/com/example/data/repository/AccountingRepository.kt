package com.example.data.repository

import com.example.data.local.AccountingDao
import com.example.data.local.BookerEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceItemEntity
import com.example.data.local.InvoiceWithItems
import com.example.data.local.LedgerEntryEntity
import com.example.data.local.ProductEntity
import com.example.data.local.ShopEntity
import com.example.util.MoneyMath
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class DraftInvoiceLineInput(
    val productId: String,
    val productCode: String,
    val productName: String,
    val qty: Long,
    val ratePaisa: Long,
    val discountBps: Int,
    val explicitDiscountPaisa: Long? = null,
    val gstBps: Int
)

class AccountingRepository(private val dao: AccountingDao) {

    val bookersFlow: Flow<List<BookerEntity>> = dao.observeBookers()
    val shopsFlow: Flow<List<ShopEntity>> = dao.observeShops()
    val productsFlow: Flow<List<ProductEntity>> = dao.observeProducts()
    val invoicesFlow: Flow<List<InvoiceWithItems>> = dao.observeInvoicesWithItems()
    val expensesFlow: Flow<List<ExpenseEntity>> = dao.observeExpenses()
    val ledgerEntriesFlow: Flow<List<LedgerEntryEntity>> = dao.observeLedgerEntries()

    suspend fun saveBooker(
        bookerId: String? = null,
        name: String,
        phone: String,
        area: String
    ): BookerEntity {
        val now = System.currentTimeMillis()
        val id = bookerId?.takeIf { it.isNotBlank() } ?: "bk_${UUID.randomUUID().toString().take(8)}"
        val existing = dao.getAllBookers().firstOrNull { it.bookerId == id }
        val entity = BookerEntity(
            bookerId = id,
            name = name.trim(),
            phone = phone.trim(),
            area = area.trim(),
            createdAtMillis = existing?.createdAtMillis ?: now,
            updatedAtMillis = now
        )
        dao.upsertBooker(entity)
        return entity
    }

    suspend fun deleteBooker(bookerId: String) {
        dao.deleteBooker(bookerId)
    }

    suspend fun saveShop(
        shopId: String? = null,
        shopName: String,
        ownerName: String,
        phone: String,
        addressArea: String,
        assignedBookerId: String
    ): ShopEntity {
        val now = System.currentTimeMillis()
        val id = shopId?.takeIf { it.isNotBlank() } ?: "sh_${UUID.randomUUID().toString().take(8)}"
        val existing = dao.getAllShops().firstOrNull { it.shopId == id }
        val entity = ShopEntity(
            shopId = id,
            shopName = shopName.trim(),
            ownerName = ownerName.trim(),
            phone = phone.trim(),
            addressArea = addressArea.trim(),
            assignedBookerId = assignedBookerId.trim(),
            createdAtMillis = existing?.createdAtMillis ?: now,
            updatedAtMillis = now
        )
        dao.upsertShop(entity)
        return entity
    }

    suspend fun deleteShop(shopId: String) {
        dao.deleteShop(shopId)
    }

    suspend fun saveProduct(
        productId: String? = null,
        productCode: String,
        name: String,
        unitRatePaisa: Long,
        stockQty: Long,
        gstBps: Int
    ): ProductEntity {
        val now = System.currentTimeMillis()
        val id = productId?.takeIf { it.isNotBlank() } ?: "pr_${UUID.randomUUID().toString().take(8)}"
        val existing = dao.getAllProducts().firstOrNull { it.productId == id }
        val entity = ProductEntity(
            productId = id,
            productCode = productCode.trim().uppercase(),
            name = name.trim(),
            unitRatePaisa = unitRatePaisa.coerceAtLeast(0L),
            stockQty = stockQty.coerceAtLeast(0L),
            gstBps = gstBps.coerceIn(0, 10000),
            createdAtMillis = existing?.createdAtMillis ?: now,
            updatedAtMillis = now
        )
        dao.upsertProduct(entity)
        return entity
    }

    suspend fun deleteProduct(productId: String) {
        dao.deleteProduct(productId)
    }

    suspend fun generateNextInvoiceNumber(): String {
        val all = dao.getAllInvoicesWithItems()
        val maxNum = all.mapNotNull { inv ->
            inv.invoice.invoiceNo.removePrefix("INV-").toIntOrNull()
        }.maxOrNull() ?: 0
        val next = maxNum + 1
        return "INV-${next.toString().padStart(4, '0')}"
    }

    suspend fun createInvoice(
        invoiceNoInput: String?,
        dateMillis: Long,
        type: String, // "Sales" or "Return"
        taxMode: String, // "Without GST" or "With GST"
        shop: ShopEntity,
        booker: BookerEntity?,
        lineInputs: List<DraftInvoiceLineInput>,
        paidAmountPaisaInput: Long,
        notes: String = ""
    ): InvoiceWithItems {
        require(lineInputs.isNotEmpty()) { "Invoice must contain at least one item." }

        val now = System.currentTimeMillis()
        val invoiceId = "inv_${UUID.randomUUID().toString().take(10)}"
        val invoiceNo = invoiceNoInput?.trim()?.takeIf { it.isNotBlank() } ?: generateNextInvoiceNumber()
        val withGst = taxMode == "With GST"

        var subtotalPaisa = 0L
        var totalDiscountPaisa = 0L
        var afterDiscountPaisa = 0L
        var totalGstPaisa = 0L
        var grandTotalPaisa = 0L

        val stockDeltas = mutableMapOf<String, Long>()
        val items = lineInputs.mapIndexed { index, line ->
            val computed = MoneyMath.computeLineAmounts(
                qty = line.qty,
                ratePaisa = line.ratePaisa,
                discountBps = line.discountBps,
                explicitDiscountPaisa = line.explicitDiscountPaisa,
                gstBps = line.gstBps,
                withGst = withGst
            )
            subtotalPaisa += computed.grossPaisa
            totalDiscountPaisa += computed.discountPaisa
            afterDiscountPaisa += computed.afterDiscountPaisa
            totalGstPaisa += computed.gstPaisa
            grandTotalPaisa += computed.totalPaisa

            val delta = if (type == "Return") line.qty else -line.qty
            stockDeltas[line.productId] = (stockDeltas[line.productId] ?: 0L) + delta

            InvoiceItemEntity(
                itemId = "item_${UUID.randomUUID().toString().take(10)}",
                invoiceId = invoiceId,
                lineOrder = index + 1,
                productId = line.productId,
                productCode = line.productCode,
                productName = line.productName,
                qty = line.qty,
                ratePaisa = line.ratePaisa,
                grossPaisa = computed.grossPaisa,
                discountPaisa = computed.discountPaisa,
                discountBps = computed.discountBps,
                afterDiscountPaisa = computed.afterDiscountPaisa,
                gstPaisa = computed.gstPaisa,
                gstBps = computed.gstBps,
                totalPaisa = computed.totalPaisa
            )
        }

        val paidPaisa = paidAmountPaisaInput.coerceIn(0L, grandTotalPaisa)
        val balanceDuePaisa = (grandTotalPaisa - paidPaisa).coerceAtLeast(0L)
        val status = when {
            balanceDuePaisa == 0L -> "Paid"
            paidPaisa > 0L -> "Partial"
            else -> "Issued"
        }

        val invoiceEntity = InvoiceEntity(
            invoiceId = invoiceId,
            invoiceNo = invoiceNo,
            dateMillis = dateMillis,
            status = status,
            type = type,
            taxMode = taxMode,
            shopId = shop.shopId,
            shopNameSnapshot = shop.shopName,
            shopPhoneSnapshot = shop.phone,
            shopAreaSnapshot = shop.addressArea,
            bookerId = booker?.bookerId ?: "",
            bookerNameSnapshot = booker?.name ?: "Direct Sale",
            subtotalPaisa = subtotalPaisa,
            totalDiscountPaisa = totalDiscountPaisa,
            afterDiscountPaisa = afterDiscountPaisa,
            totalGstPaisa = totalGstPaisa,
            paidAmountPaisa = paidPaisa,
            balanceDuePaisa = balanceDuePaisa,
            grandTotalPaisa = grandTotalPaisa,
            notes = notes.trim(),
            createdAtMillis = now,
            updatedAtMillis = now
        )

        val txGroupId = "tx_${UUID.randomUUID().toString().take(10)}"
        val ledgerEntries = mutableListOf<LedgerEntryEntity>()

        if (type == "Sales") {
            if (paidPaisa > 0L) {
                ledgerEntries += LedgerEntryEntity(
                    entryId = "led_${UUID.randomUUID().toString().take(10)}",
                    transactionGroupId = txGroupId,
                    dateMillis = dateMillis,
                    referenceType = "Invoice",
                    referenceId = invoiceId,
                    referenceLabel = invoiceNo,
                    accountName = "Cash / Bank",
                    debitPaisa = paidPaisa,
                    creditPaisa = 0L,
                    narration = "Cash received on $invoiceNo (${shop.shopName})",
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            }
            if (balanceDuePaisa > 0L) {
                ledgerEntries += LedgerEntryEntity(
                    entryId = "led_${UUID.randomUUID().toString().take(10)}",
                    transactionGroupId = txGroupId,
                    dateMillis = dateMillis,
                    referenceType = "Invoice",
                    referenceId = invoiceId,
                    referenceLabel = invoiceNo,
                    accountName = "Accounts Receivable",
                    debitPaisa = balanceDuePaisa,
                    creditPaisa = 0L,
                    narration = "Receivable from ${shop.shopName} ($invoiceNo)",
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            }
            if (totalDiscountPaisa > 0L) {
                ledgerEntries += LedgerEntryEntity(
                    entryId = "led_${UUID.randomUUID().toString().take(10)}",
                    transactionGroupId = txGroupId,
                    dateMillis = dateMillis,
                    referenceType = "Invoice",
                    referenceId = invoiceId,
                    referenceLabel = invoiceNo,
                    accountName = "Discount Allowed",
                    debitPaisa = totalDiscountPaisa,
                    creditPaisa = 0L,
                    narration = "Trade discount on $invoiceNo",
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            }
            if (subtotalPaisa > 0L) {
                ledgerEntries += LedgerEntryEntity(
                    entryId = "led_${UUID.randomUUID().toString().take(10)}",
                    transactionGroupId = txGroupId,
                    dateMillis = dateMillis,
                    referenceType = "Invoice",
                    referenceId = invoiceId,
                    referenceLabel = invoiceNo,
                    accountName = "Sales Revenue",
                    debitPaisa = 0L,
                    creditPaisa = subtotalPaisa,
                    narration = "Gross sales to ${shop.shopName} ($invoiceNo)",
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            }
            if (totalGstPaisa > 0L) {
                ledgerEntries += LedgerEntryEntity(
                    entryId = "led_${UUID.randomUUID().toString().take(10)}",
                    transactionGroupId = txGroupId,
                    dateMillis = dateMillis,
                    referenceType = "Invoice",
                    referenceId = invoiceId,
                    referenceLabel = invoiceNo,
                    accountName = "GST Payable",
                    debitPaisa = 0L,
                    creditPaisa = totalGstPaisa,
                    narration = "Output GST on $invoiceNo",
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            }
        } else {
            // Sales Return: Debit Sales Returns + GST Payable, Credit Accounts Receivable/Cash + Discount Allowed
            if (subtotalPaisa > 0L) {
                ledgerEntries += LedgerEntryEntity(
                    entryId = "led_${UUID.randomUUID().toString().take(10)}",
                    transactionGroupId = txGroupId,
                    dateMillis = dateMillis,
                    referenceType = "Return",
                    referenceId = invoiceId,
                    referenceLabel = invoiceNo,
                    accountName = "Sales Returns",
                    debitPaisa = subtotalPaisa,
                    creditPaisa = 0L,
                    narration = "Sales return from ${shop.shopName} ($invoiceNo)",
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            }
            if (totalGstPaisa > 0L) {
                ledgerEntries += LedgerEntryEntity(
                    entryId = "led_${UUID.randomUUID().toString().take(10)}",
                    transactionGroupId = txGroupId,
                    dateMillis = dateMillis,
                    referenceType = "Return",
                    referenceId = invoiceId,
                    referenceLabel = invoiceNo,
                    accountName = "GST Payable",
                    debitPaisa = totalGstPaisa,
                    creditPaisa = 0L,
                    narration = "GST reversal on return $invoiceNo",
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            }
            if (totalDiscountPaisa > 0L) {
                ledgerEntries += LedgerEntryEntity(
                    entryId = "led_${UUID.randomUUID().toString().take(10)}",
                    transactionGroupId = txGroupId,
                    dateMillis = dateMillis,
                    referenceType = "Return",
                    referenceId = invoiceId,
                    referenceLabel = invoiceNo,
                    accountName = "Discount Allowed",
                    debitPaisa = 0L,
                    creditPaisa = totalDiscountPaisa,
                    narration = "Discount reversal on return $invoiceNo",
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            }
            if (paidPaisa > 0L) {
                ledgerEntries += LedgerEntryEntity(
                    entryId = "led_${UUID.randomUUID().toString().take(10)}",
                    transactionGroupId = txGroupId,
                    dateMillis = dateMillis,
                    referenceType = "Return",
                    referenceId = invoiceId,
                    referenceLabel = invoiceNo,
                    accountName = "Cash / Bank",
                    debitPaisa = 0L,
                    creditPaisa = paidPaisa,
                    narration = "Cash refunded on return $invoiceNo",
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            }
            if (balanceDuePaisa > 0L) {
                ledgerEntries += LedgerEntryEntity(
                    entryId = "led_${UUID.randomUUID().toString().take(10)}",
                    transactionGroupId = txGroupId,
                    dateMillis = dateMillis,
                    referenceType = "Return",
                    referenceId = invoiceId,
                    referenceLabel = invoiceNo,
                    accountName = "Accounts Receivable",
                    debitPaisa = 0L,
                    creditPaisa = balanceDuePaisa,
                    narration = "Receivable credit note for ${shop.shopName} ($invoiceNo)",
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            }
        }

        dao.insertInvoiceTransaction(invoiceEntity, items, ledgerEntries, stockDeltas)
        return InvoiceWithItems(invoiceEntity, items)
    }

    suspend fun recordInvoicePayment(
        invoiceId: String,
        paymentAmountPaisa: Long,
        paymentAccount: String = "Cash / Bank"
    ): InvoiceEntity? {
        val current = dao.getInvoiceWithItems(invoiceId)?.invoice ?: return null
        if (current.balanceDuePaisa <= 0L || paymentAmountPaisa <= 0L) return current

        val now = System.currentTimeMillis()
        val applied = paymentAmountPaisa.coerceAtMost(current.balanceDuePaisa)
        val newPaid = current.paidAmountPaisa + applied
        val newBalance = (current.grandTotalPaisa - newPaid).coerceAtLeast(0L)
        val newStatus = when {
            newBalance == 0L -> "Paid"
            newPaid > 0L -> "Partial"
            else -> "Issued"
        }

        val updated = current.copy(
            paidAmountPaisa = newPaid,
            balanceDuePaisa = newBalance,
            status = newStatus,
            updatedAtMillis = now
        )

        val txGroupId = "tx_${UUID.randomUUID().toString().take(10)}"
        val debitAcct = if (paymentAccount.contains("Bank", ignoreCase = true)) "Bank" else "Cash / Bank"
        val entries = listOf(
            LedgerEntryEntity(
                entryId = "led_${UUID.randomUUID().toString().take(10)}",
                transactionGroupId = txGroupId,
                dateMillis = now,
                referenceType = "Payment",
                referenceId = current.invoiceId,
                referenceLabel = current.invoiceNo,
                accountName = debitAcct,
                debitPaisa = applied,
                creditPaisa = 0L,
                narration = "Payment received from ${current.shopNameSnapshot} for ${current.invoiceNo}",
                createdAtMillis = now,
                updatedAtMillis = now
            ),
            LedgerEntryEntity(
                entryId = "led_${UUID.randomUUID().toString().take(10)}",
                transactionGroupId = txGroupId,
                dateMillis = now,
                referenceType = "Payment",
                referenceId = current.invoiceId,
                referenceLabel = current.invoiceNo,
                accountName = "Accounts Receivable",
                debitPaisa = 0L,
                creditPaisa = applied,
                narration = "Receivable settled on ${current.invoiceNo}",
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )

        dao.recordPaymentTransaction(updated, entries)
        return updated
    }

    suspend fun recordExpense(
        dateMillis: Long,
        category: String,
        description: String,
        amountPaisa: Long,
        paymentAccount: String
    ): ExpenseEntity {
        require(amountPaisa > 0L) { "Expense amount must be greater than zero." }
        val now = System.currentTimeMillis()
        val expenseId = "exp_${UUID.randomUUID().toString().take(10)}"
        val acct = if (paymentAccount == "Bank") "Bank" else "Cash"
        val expense = ExpenseEntity(
            expenseId = expenseId,
            dateMillis = dateMillis,
            category = category.trim().ifBlank { "General" },
            description = description.trim(),
            amountPaisa = amountPaisa,
            paymentAccount = acct,
            createdAtMillis = now,
            updatedAtMillis = now
        )

        val txGroupId = "tx_${UUID.randomUUID().toString().take(10)}"
        val creditAccount = if (acct == "Bank") "Bank" else "Cash / Bank"
        val entries = listOf(
            LedgerEntryEntity(
                entryId = "led_${UUID.randomUUID().toString().take(10)}",
                transactionGroupId = txGroupId,
                dateMillis = dateMillis,
                referenceType = "Expense",
                referenceId = expenseId,
                referenceLabel = expense.category,
                accountName = "Expense - ${expense.category}",
                debitPaisa = amountPaisa,
                creditPaisa = 0L,
                narration = expense.description,
                createdAtMillis = now,
                updatedAtMillis = now
            ),
            LedgerEntryEntity(
                entryId = "led_${UUID.randomUUID().toString().take(10)}",
                transactionGroupId = txGroupId,
                dateMillis = dateMillis,
                referenceType = "Expense",
                referenceId = expenseId,
                referenceLabel = expense.category,
                accountName = creditAccount,
                debitPaisa = 0L,
                creditPaisa = amountPaisa,
                narration = "Paid ${expense.category}: ${expense.description}",
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )

        dao.insertExpenseTransaction(expense, entries)
        return expense
    }

    suspend fun deleteExpense(expenseId: String) {
        dao.deleteExpense(expenseId)
        dao.deleteLedgerEntriesForReference(expenseId)
    }

    suspend fun replaceAllFromCloud(
        bookers: List<BookerEntity>,
        shops: List<ShopEntity>,
        products: List<ProductEntity>,
        invoices: List<InvoiceWithItems>,
        expenses: List<ExpenseEntity>,
        ledgerEntries: List<LedgerEntryEntity>
    ) {
        dao.replaceAllData(
            bookers = bookers,
            shops = shops,
            products = products,
            invoices = invoices.map { it.invoice },
            invoiceItems = invoices.flatMap { it.items },
            expenses = expenses,
            ledgerEntries = ledgerEntries
        )
    }

    suspend fun getAllDataSnapshot(): FullAccountingSnapshot {
        return FullAccountingSnapshot(
            bookers = dao.getAllBookers(),
            shops = dao.getAllShops(),
            products = dao.getAllProducts(),
            invoices = dao.getAllInvoicesWithItems(),
            expenses = dao.getAllExpenses(),
            ledgerEntries = dao.getAllLedgerEntries()
        )
    }

    suspend fun exportJsonBackup(): String {
        val snap = getAllDataSnapshot()
        val root = JSONObject()
        root.put("schemaVersion", 1)
        root.put("exportedAtMillis", System.currentTimeMillis())

        val bookersArr = JSONArray()
        snap.bookers.forEach { b ->
            bookersArr.put(JSONObject().apply {
                put("bookerId", b.bookerId)
                put("name", b.name)
                put("phone", b.phone)
                put("area", b.area)
                put("createdAtMillis", b.createdAtMillis)
                put("updatedAtMillis", b.updatedAtMillis)
            })
        }
        root.put("bookers", bookersArr)

        val shopsArr = JSONArray()
        snap.shops.forEach { s ->
            shopsArr.put(JSONObject().apply {
                put("shopId", s.shopId)
                put("shopName", s.shopName)
                put("ownerName", s.ownerName)
                put("phone", s.phone)
                put("addressArea", s.addressArea)
                put("assignedBookerId", s.assignedBookerId)
                put("createdAtMillis", s.createdAtMillis)
                put("updatedAtMillis", s.updatedAtMillis)
            })
        }
        root.put("shops", shopsArr)

        val productsArr = JSONArray()
        snap.products.forEach { p ->
            productsArr.put(JSONObject().apply {
                put("productId", p.productId)
                put("productCode", p.productCode)
                put("name", p.name)
                put("unitRatePaisa", p.unitRatePaisa)
                put("stockQty", p.stockQty)
                put("gstBps", p.gstBps)
                put("createdAtMillis", p.createdAtMillis)
                put("updatedAtMillis", p.updatedAtMillis)
            })
        }
        root.put("products", productsArr)

        val invoicesArr = JSONArray()
        snap.invoices.forEach { iw ->
            val inv = iw.invoice
            val itemsArr = JSONArray()
            iw.items.sortedBy { it.lineOrder }.forEach { it ->
                itemsArr.put(JSONObject().apply {
                    put("itemId", it.itemId)
                    put("invoiceId", it.invoiceId)
                    put("lineOrder", it.lineOrder)
                    put("productId", it.productId)
                    put("productCode", it.productCode)
                    put("productName", it.productName)
                    put("qty", it.qty)
                    put("ratePaisa", it.ratePaisa)
                    put("grossPaisa", it.grossPaisa)
                    put("discountPaisa", it.discountPaisa)
                    put("discountBps", it.discountBps)
                    put("afterDiscountPaisa", it.afterDiscountPaisa)
                    put("gstPaisa", it.gstPaisa)
                    put("gstBps", it.gstBps)
                    put("totalPaisa", it.totalPaisa)
                })
            }
            invoicesArr.put(JSONObject().apply {
                put("invoiceId", inv.invoiceId)
                put("invoiceNo", inv.invoiceNo)
                put("dateMillis", inv.dateMillis)
                put("status", inv.status)
                put("type", inv.type)
                put("taxMode", inv.taxMode)
                put("shopId", inv.shopId)
                put("shopNameSnapshot", inv.shopNameSnapshot)
                put("shopPhoneSnapshot", inv.shopPhoneSnapshot)
                put("shopAreaSnapshot", inv.shopAreaSnapshot)
                put("bookerId", inv.bookerId)
                put("bookerNameSnapshot", inv.bookerNameSnapshot)
                put("subtotalPaisa", inv.subtotalPaisa)
                put("totalDiscountPaisa", inv.totalDiscountPaisa)
                put("afterDiscountPaisa", inv.afterDiscountPaisa)
                put("totalGstPaisa", inv.totalGstPaisa)
                put("paidAmountPaisa", inv.paidAmountPaisa)
                put("balanceDuePaisa", inv.balanceDuePaisa)
                put("grandTotalPaisa", inv.grandTotalPaisa)
                put("notes", inv.notes)
                put("createdAtMillis", inv.createdAtMillis)
                put("updatedAtMillis", inv.updatedAtMillis)
                put("items", itemsArr)
            })
        }
        root.put("invoices", invoicesArr)

        val expensesArr = JSONArray()
        snap.expenses.forEach { e ->
            expensesArr.put(JSONObject().apply {
                put("expenseId", e.expenseId)
                put("dateMillis", e.dateMillis)
                put("category", e.category)
                put("description", e.description)
                put("amountPaisa", e.amountPaisa)
                put("paymentAccount", e.paymentAccount)
                put("createdAtMillis", e.createdAtMillis)
                put("updatedAtMillis", e.updatedAtMillis)
            })
        }
        root.put("expenses", expensesArr)

        val ledgerArr = JSONArray()
        snap.ledgerEntries.forEach { l ->
            ledgerArr.put(JSONObject().apply {
                put("entryId", l.entryId)
                put("transactionGroupId", l.transactionGroupId)
                put("dateMillis", l.dateMillis)
                put("referenceType", l.referenceType)
                put("referenceId", l.referenceId)
                put("referenceLabel", l.referenceLabel)
                put("accountName", l.accountName)
                put("debitPaisa", l.debitPaisa)
                put("creditPaisa", l.creditPaisa)
                put("narration", l.narration)
                put("createdAtMillis", l.createdAtMillis)
                put("updatedAtMillis", l.updatedAtMillis)
            })
        }
        root.put("ledgerEntries", ledgerArr)

        return root.toString(2)
    }

    suspend fun restoreJsonBackup(jsonStr: String) {
        val root = JSONObject(jsonStr)
        val bookers = mutableListOf<BookerEntity>()
        val bArr = root.optJSONArray("bookers") ?: JSONArray()
        for (i in 0 until bArr.length()) {
            val o = bArr.getJSONObject(i)
            bookers += BookerEntity(
                bookerId = o.getString("bookerId"),
                name = o.getString("name"),
                phone = o.optString("phone", ""),
                area = o.optString("area", ""),
                createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis())
            )
        }

        val shops = mutableListOf<ShopEntity>()
        val sArr = root.optJSONArray("shops") ?: JSONArray()
        for (i in 0 until sArr.length()) {
            val o = sArr.getJSONObject(i)
            shops += ShopEntity(
                shopId = o.getString("shopId"),
                shopName = o.getString("shopName"),
                ownerName = o.optString("ownerName", ""),
                phone = o.optString("phone", ""),
                addressArea = o.optString("addressArea", ""),
                assignedBookerId = o.optString("assignedBookerId", ""),
                createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis())
            )
        }

        val products = mutableListOf<ProductEntity>()
        val pArr = root.optJSONArray("products") ?: JSONArray()
        for (i in 0 until pArr.length()) {
            val o = pArr.getJSONObject(i)
            products += ProductEntity(
                productId = o.getString("productId"),
                productCode = o.getString("productCode"),
                name = o.getString("name"),
                unitRatePaisa = o.optLong("unitRatePaisa", 0L),
                stockQty = o.optLong("stockQty", 0L),
                gstBps = o.optInt("gstBps", 0),
                createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis())
            )
        }

        val invoices = mutableListOf<InvoiceEntity>()
        val items = mutableListOf<InvoiceItemEntity>()
        val iArr = root.optJSONArray("invoices") ?: JSONArray()
        for (i in 0 until iArr.length()) {
            val o = iArr.getJSONObject(i)
            val invoiceId = o.getString("invoiceId")
            invoices += InvoiceEntity(
                invoiceId = invoiceId,
                invoiceNo = o.getString("invoiceNo"),
                dateMillis = o.getLong("dateMillis"),
                status = o.optString("status", "Issued"),
                type = o.optString("type", "Sales"),
                taxMode = o.optString("taxMode", "Without GST"),
                shopId = o.optString("shopId", ""),
                shopNameSnapshot = o.optString("shopNameSnapshot", ""),
                shopPhoneSnapshot = o.optString("shopPhoneSnapshot", ""),
                shopAreaSnapshot = o.optString("shopAreaSnapshot", ""),
                bookerId = o.optString("bookerId", ""),
                bookerNameSnapshot = o.optString("bookerNameSnapshot", ""),
                subtotalPaisa = o.optLong("subtotalPaisa", 0L),
                totalDiscountPaisa = o.optLong("totalDiscountPaisa", 0L),
                afterDiscountPaisa = o.optLong("afterDiscountPaisa", 0L),
                totalGstPaisa = o.optLong("totalGstPaisa", 0L),
                paidAmountPaisa = o.optLong("paidAmountPaisa", 0L),
                balanceDuePaisa = o.optLong("balanceDuePaisa", 0L),
                grandTotalPaisa = o.optLong("grandTotalPaisa", 0L),
                notes = o.optString("notes", ""),
                createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis())
            )
            val itArr = o.optJSONArray("items") ?: JSONArray()
            for (j in 0 until itArr.length()) {
                val itObj = itArr.getJSONObject(j)
                items += InvoiceItemEntity(
                    itemId = itObj.getString("itemId"),
                    invoiceId = invoiceId,
                    lineOrder = itObj.optInt("lineOrder", j + 1),
                    productId = itObj.optString("productId", ""),
                    productCode = itObj.optString("productCode", ""),
                    productName = itObj.optString("productName", ""),
                    qty = itObj.optLong("qty", 0L),
                    ratePaisa = itObj.optLong("ratePaisa", 0L),
                    grossPaisa = itObj.optLong("grossPaisa", 0L),
                    discountPaisa = itObj.optLong("discountPaisa", 0L),
                    discountBps = itObj.optInt("discountBps", 0),
                    afterDiscountPaisa = itObj.optLong("afterDiscountPaisa", 0L),
                    gstPaisa = itObj.optLong("gstPaisa", 0L),
                    gstBps = itObj.optInt("gstBps", 0),
                    totalPaisa = itObj.optLong("totalPaisa", 0L)
                )
            }
        }

        val expenses = mutableListOf<ExpenseEntity>()
        val eArr = root.optJSONArray("expenses") ?: JSONArray()
        for (i in 0 until eArr.length()) {
            val o = eArr.getJSONObject(i)
            expenses += ExpenseEntity(
                expenseId = o.getString("expenseId"),
                dateMillis = o.getLong("dateMillis"),
                category = o.optString("category", "General"),
                description = o.optString("description", ""),
                amountPaisa = o.optLong("amountPaisa", 0L),
                paymentAccount = o.optString("paymentAccount", "Cash"),
                createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis())
            )
        }

        val ledgerEntries = mutableListOf<LedgerEntryEntity>()
        val lArr = root.optJSONArray("ledgerEntries") ?: JSONArray()
        for (i in 0 until lArr.length()) {
            val o = lArr.getJSONObject(i)
            ledgerEntries += LedgerEntryEntity(
                entryId = o.getString("entryId"),
                transactionGroupId = o.getString("transactionGroupId"),
                dateMillis = o.getLong("dateMillis"),
                referenceType = o.optString("referenceType", "Invoice"),
                referenceId = o.optString("referenceId", ""),
                referenceLabel = o.optString("referenceLabel", ""),
                accountName = o.optString("accountName", ""),
                debitPaisa = o.optLong("debitPaisa", 0L),
                creditPaisa = o.optLong("creditPaisa", 0L),
                narration = o.optString("narration", ""),
                createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis())
            )
        }

        dao.replaceAllData(
            bookers = bookers,
            shops = shops,
            products = products,
            invoices = invoices,
            invoiceItems = items,
            expenses = expenses,
            ledgerEntries = ledgerEntries
        )
    }
}

data class FullAccountingSnapshot(
    val bookers: List<BookerEntity>,
    val shops: List<ShopEntity>,
    val products: List<ProductEntity>,
    val invoices: List<InvoiceWithItems>,
    val expenses: List<ExpenseEntity>,
    val ledgerEntries: List<LedgerEntryEntity>
)
