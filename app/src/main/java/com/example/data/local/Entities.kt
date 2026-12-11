package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "bookers")
data class BookerEntity(
    @PrimaryKey val bookerId: String,
    val name: String,
    val phone: String,
    val area: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "shops",
    indices = [Index("assignedBookerId")]
)
data class ShopEntity(
    @PrimaryKey val shopId: String,
    val shopName: String,
    val ownerName: String,
    val phone: String,
    val addressArea: String,
    val assignedBookerId: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "products",
    indices = [Index("productCode")]
)
data class ProductEntity(
    @PrimaryKey val productId: String,
    val productCode: String,
    val name: String,
    val unitRatePaisa: Long,
    val stockQty: Long,
    val gstBps: Int,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "invoices",
    indices = [Index("shopId"), Index("bookerId"), Index("invoiceNo")]
)
data class InvoiceEntity(
    @PrimaryKey val invoiceId: String,
    val invoiceNo: String,
    val dateMillis: Long,
    val status: String, // "Issued", "Paid", "Partial"
    val type: String, // "Sales", "Return"
    val taxMode: String, // "Without GST", "With GST"
    val shopId: String,
    val shopNameSnapshot: String,
    val shopPhoneSnapshot: String,
    val shopAreaSnapshot: String,
    val bookerId: String,
    val bookerNameSnapshot: String,
    val subtotalPaisa: Long,
    val totalDiscountPaisa: Long,
    val afterDiscountPaisa: Long,
    val totalGstPaisa: Long,
    val paidAmountPaisa: Long,
    val balanceDuePaisa: Long,
    val grandTotalPaisa: Long,
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "invoice_items",
    foreignKeys = [
        ForeignKey(
            entity = InvoiceEntity::class,
            parentColumns = ["invoiceId"],
            childColumns = ["invoiceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("invoiceId"), Index("productCode")]
)
data class InvoiceItemEntity(
    @PrimaryKey val itemId: String,
    val invoiceId: String,
    val lineOrder: Int,
    val productId: String,
    val productCode: String,
    val productName: String,
    val qty: Long,
    val ratePaisa: Long,
    val grossPaisa: Long,
    val discountPaisa: Long,
    val discountBps: Int,
    val afterDiscountPaisa: Long,
    val gstPaisa: Long,
    val gstBps: Int,
    val totalPaisa: Long
)

data class InvoiceWithItems(
    @Embedded val invoice: InvoiceEntity,
    @Relation(
        parentColumn = "invoiceId",
        entityColumn = "invoiceId"
    )
    val items: List<InvoiceItemEntity>
)

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey val expenseId: String,
    val dateMillis: Long,
    val category: String,
    val description: String,
    val amountPaisa: Long,
    val paymentAccount: String, // "Cash", "Bank"
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "ledger_entries",
    indices = [Index("transactionGroupId"), Index("referenceId")]
)
data class LedgerEntryEntity(
    @PrimaryKey val entryId: String,
    val transactionGroupId: String,
    val dateMillis: Long,
    val referenceType: String, // "Invoice", "Payment", "Expense", "Return"
    val referenceId: String,
    val referenceLabel: String,
    val accountName: String,
    val debitPaisa: Long,
    val creditPaisa: Long,
    val narration: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)
