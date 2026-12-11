package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountingDao {

    // Bookers
    @Query("SELECT * FROM bookers ORDER BY name ASC")
    fun observeBookers(): Flow<List<BookerEntity>>

    @Query("SELECT * FROM bookers ORDER BY name ASC")
    suspend fun getAllBookers(): List<BookerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBooker(booker: BookerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookers(bookers: List<BookerEntity>)

    @Query("DELETE FROM bookers WHERE bookerId = :bookerId")
    suspend fun deleteBooker(bookerId: String)

    // Shops
    @Query("SELECT * FROM shops ORDER BY shopName ASC")
    fun observeShops(): Flow<List<ShopEntity>>

    @Query("SELECT * FROM shops ORDER BY shopName ASC")
    suspend fun getAllShops(): List<ShopEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShop(shop: ShopEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShops(shops: List<ShopEntity>)

    @Query("DELETE FROM shops WHERE shopId = :shopId")
    suspend fun deleteShop(shopId: String)

    // Products
    @Query("SELECT * FROM products ORDER BY name ASC")
    fun observeProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products ORDER BY name ASC")
    suspend fun getAllProducts(): List<ProductEntity>

    @Query("SELECT * FROM products WHERE productId = :productId LIMIT 1")
    suspend fun getProductById(productId: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProduct(product: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProducts(products: List<ProductEntity>)

    @Query("DELETE FROM products WHERE productId = :productId")
    suspend fun deleteProduct(productId: String)

    // Invoices
    @Transaction
    @Query("SELECT * FROM invoices ORDER BY dateMillis DESC, createdAtMillis DESC")
    fun observeInvoicesWithItems(): Flow<List<InvoiceWithItems>>

    @Transaction
    @Query("SELECT * FROM invoices ORDER BY dateMillis DESC, createdAtMillis DESC")
    suspend fun getAllInvoicesWithItems(): List<InvoiceWithItems>

    @Transaction
    @Query("SELECT * FROM invoices WHERE invoiceId = :invoiceId LIMIT 1")
    suspend fun getInvoiceWithItems(invoiceId: String): InvoiceWithItems?

    @Query("SELECT COUNT(*) FROM invoices")
    suspend fun getInvoiceCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInvoice(invoice: InvoiceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInvoices(invoices: List<InvoiceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInvoiceItems(items: List<InvoiceItemEntity>)

    @Query("DELETE FROM invoice_items WHERE invoiceId = :invoiceId")
    suspend fun deleteItemsForInvoice(invoiceId: String)

    @Query("DELETE FROM invoices WHERE invoiceId = :invoiceId")
    suspend fun deleteInvoice(invoiceId: String)

    // Expenses
    @Query("SELECT * FROM expenses ORDER BY dateMillis DESC, createdAtMillis DESC")
    fun observeExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY dateMillis DESC, createdAtMillis DESC")
    suspend fun getAllExpenses(): List<ExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpense(expense: ExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpenses(expenses: List<ExpenseEntity>)

    @Query("DELETE FROM expenses WHERE expenseId = :expenseId")
    suspend fun deleteExpense(expenseId: String)

    // Ledger
    @Query("SELECT * FROM ledger_entries ORDER BY dateMillis DESC, createdAtMillis DESC")
    fun observeLedgerEntries(): Flow<List<LedgerEntryEntity>>

    @Query("SELECT * FROM ledger_entries ORDER BY dateMillis DESC, createdAtMillis DESC")
    suspend fun getAllLedgerEntries(): List<LedgerEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLedgerEntries(entries: List<LedgerEntryEntity>)

    @Query("DELETE FROM ledger_entries WHERE referenceId = :referenceId")
    suspend fun deleteLedgerEntriesForReference(referenceId: String)

    // Atomic invoice + stock + double-entry ledger creation
    @Transaction
    suspend fun insertInvoiceTransaction(
        invoice: InvoiceEntity,
        items: List<InvoiceItemEntity>,
        ledgerEntries: List<LedgerEntryEntity>,
        stockDeltas: Map<String, Long>
    ) {
        upsertInvoice(invoice)
        deleteItemsForInvoice(invoice.invoiceId)
        upsertInvoiceItems(items)
        upsertLedgerEntries(ledgerEntries)
        for ((productId, delta) in stockDeltas) {
            val existing = getProductById(productId)
            if (existing != null) {
                val updatedStock = (existing.stockQty + delta).coerceAtLeast(0L)
                upsertProduct(
                    existing.copy(
                        stockQty = updatedStock,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    // Atomic payment update + ledger entry
    @Transaction
    suspend fun recordPaymentTransaction(
        updatedInvoice: InvoiceEntity,
        ledgerEntries: List<LedgerEntryEntity>
    ) {
        upsertInvoice(updatedInvoice)
        upsertLedgerEntries(ledgerEntries)
    }

    // Atomic expense + ledger entry
    @Transaction
    suspend fun insertExpenseTransaction(
        expense: ExpenseEntity,
        ledgerEntries: List<LedgerEntryEntity>
    ) {
        upsertExpense(expense)
        upsertLedgerEntries(ledgerEntries)
    }

    // Clear & restore all tables for JSON restore / cloud pull
    @Query("DELETE FROM invoice_items")
    suspend fun clearAllInvoiceItems()

    @Query("DELETE FROM invoices")
    suspend fun clearAllInvoices()

    @Query("DELETE FROM ledger_entries")
    suspend fun clearAllLedgerEntries()

    @Query("DELETE FROM expenses")
    suspend fun clearAllExpenses()

    @Query("DELETE FROM products")
    suspend fun clearAllProducts()

    @Query("DELETE FROM shops")
    suspend fun clearAllShops()

    @Query("DELETE FROM bookers")
    suspend fun clearAllBookers()

    @Transaction
    suspend fun replaceAllData(
        bookers: List<BookerEntity>,
        shops: List<ShopEntity>,
        products: List<ProductEntity>,
        invoices: List<InvoiceEntity>,
        invoiceItems: List<InvoiceItemEntity>,
        expenses: List<ExpenseEntity>,
        ledgerEntries: List<LedgerEntryEntity>
    ) {
        clearAllInvoiceItems()
        clearAllInvoices()
        clearAllLedgerEntries()
        clearAllExpenses()
        clearAllProducts()
        clearAllShops()
        clearAllBookers()

        upsertBookers(bookers)
        upsertShops(shops)
        upsertProducts(products)
        upsertInvoices(invoices)
        upsertInvoiceItems(invoiceItems)
        upsertExpenses(expenses)
        upsertLedgerEntries(ledgerEntries)
    }
}
