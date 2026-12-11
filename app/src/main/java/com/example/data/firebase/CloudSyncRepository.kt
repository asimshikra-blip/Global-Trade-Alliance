package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.local.BookerEntity
import com.example.data.local.BusinessSettings
import com.example.data.local.ExpenseEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceItemEntity
import com.example.data.local.InvoiceWithItems
import com.example.data.local.LedgerEntryEntity
import com.example.data.local.ProductEntity
import com.example.data.local.ShopEntity
import com.example.data.repository.FullAccountingSnapshot
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class CloudSyncSummary(
    val syncedBookers: Int,
    val syncedShops: Int,
    val syncedProducts: Int,
    val syncedInvoices: Int,
    val syncedExpenses: Int,
    val syncedLedgerEntries: Int
)

data class PulledCloudData(
    val bookers: List<BookerEntity>,
    val shops: List<ShopEntity>,
    val products: List<ProductEntity>,
    val invoices: List<InvoiceWithItems>,
    val expenses: List<ExpenseEntity>,
    val ledgerEntries: List<LedgerEntryEntity>,
    val businessSettings: BusinessSettings?
)

class CloudSyncRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before syncing to Cloud Firestore.")
    }

    suspend fun pushAllToCloud(
        snapshot: FullAccountingSnapshot,
        settings: BusinessSettings
    ): Result<CloudSyncSummary> {
        var activePath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userDoc = db.collection("users").document(uid)

            // 1. Bookers
            for (b in snapshot.bookers) {
                val docRef = userDoc.collection("bookers").document(b.bookerId)
                activePath = docRef.path
                val existingSnap = docRef.get().await()
                if (!existingSnap.exists()) {
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "name" to b.name.take(100),
                            "phone" to b.phone.take(40),
                            "area" to b.area.take(120),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    docRef.update(
                        mapOf(
                            "name" to b.name.take(100),
                            "phone" to b.phone.take(40),
                            "area" to b.area.take(120),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            // 2. Shops
            for (s in snapshot.shops) {
                val docRef = userDoc.collection("shops").document(s.shopId)
                activePath = docRef.path
                val existingSnap = docRef.get().await()
                if (!existingSnap.exists()) {
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "shopName" to s.shopName.take(120),
                            "ownerName" to s.ownerName.take(100),
                            "phone" to s.phone.take(40),
                            "addressArea" to s.addressArea.take(200),
                            "assignedBookerId" to s.assignedBookerId.take(128),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    docRef.update(
                        mapOf(
                            "shopName" to s.shopName.take(120),
                            "ownerName" to s.ownerName.take(100),
                            "phone" to s.phone.take(40),
                            "addressArea" to s.addressArea.take(200),
                            "assignedBookerId" to s.assignedBookerId.take(128),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            // 3. Products
            for (p in snapshot.products) {
                val docRef = userDoc.collection("products").document(p.productId)
                activePath = docRef.path
                val existingSnap = docRef.get().await()
                if (!existingSnap.exists()) {
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "productCode" to p.productCode.take(60),
                            "name" to p.name.take(150),
                            "unitRatePaisa" to p.unitRatePaisa,
                            "stockQty" to p.stockQty,
                            "gstBps" to p.gstBps,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    docRef.update(
                        mapOf(
                            "productCode" to p.productCode.take(60),
                            "name" to p.name.take(150),
                            "unitRatePaisa" to p.unitRatePaisa,
                            "stockQty" to p.stockQty,
                            "gstBps" to p.gstBps,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            // 4. Invoices
            for (iw in snapshot.invoices) {
                val inv = iw.invoice
                val docRef = userDoc.collection("invoices").document(inv.invoiceId)
                activePath = docRef.path
                val existingSnap = docRef.get().await()
                val itemMaps = iw.items.sortedBy { it.lineOrder }.take(100).map { it ->
                    mapOf(
                        "itemId" to it.itemId,
                        "lineOrder" to it.lineOrder,
                        "productId" to it.productId,
                        "productCode" to it.productCode,
                        "productName" to it.productName,
                        "qty" to it.qty,
                        "ratePaisa" to it.ratePaisa,
                        "grossPaisa" to it.grossPaisa,
                        "discountPaisa" to it.discountPaisa,
                        "discountBps" to it.discountBps,
                        "afterDiscountPaisa" to it.afterDiscountPaisa,
                        "gstPaisa" to it.gstPaisa,
                        "gstBps" to it.gstBps,
                        "totalPaisa" to it.totalPaisa
                    )
                }
                if (!existingSnap.exists()) {
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "invoiceNo" to inv.invoiceNo.take(60),
                            "dateMillis" to inv.dateMillis,
                            "status" to inv.status,
                            "type" to inv.type,
                            "taxMode" to inv.taxMode,
                            "shopId" to inv.shopId,
                            "shopNameSnapshot" to inv.shopNameSnapshot.take(120),
                            "shopPhoneSnapshot" to inv.shopPhoneSnapshot.take(40),
                            "shopAreaSnapshot" to inv.shopAreaSnapshot.take(200),
                            "bookerId" to inv.bookerId,
                            "bookerNameSnapshot" to inv.bookerNameSnapshot.take(100),
                            "items" to itemMaps,
                            "subtotalPaisa" to inv.subtotalPaisa,
                            "totalDiscountPaisa" to inv.totalDiscountPaisa,
                            "afterDiscountPaisa" to inv.afterDiscountPaisa,
                            "totalGstPaisa" to inv.totalGstPaisa,
                            "paidAmountPaisa" to inv.paidAmountPaisa,
                            "balanceDuePaisa" to inv.balanceDuePaisa,
                            "grandTotalPaisa" to inv.grandTotalPaisa,
                            "notes" to inv.notes.take(500),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else if (existingSnap.getString("status") != "Paid") {
                    docRef.update(
                        mapOf(
                            "invoiceNo" to inv.invoiceNo.take(60),
                            "dateMillis" to inv.dateMillis,
                            "status" to inv.status,
                            "type" to inv.type,
                            "taxMode" to inv.taxMode,
                            "shopId" to inv.shopId,
                            "shopNameSnapshot" to inv.shopNameSnapshot.take(120),
                            "shopPhoneSnapshot" to inv.shopPhoneSnapshot.take(40),
                            "shopAreaSnapshot" to inv.shopAreaSnapshot.take(200),
                            "bookerId" to inv.bookerId,
                            "bookerNameSnapshot" to inv.bookerNameSnapshot.take(100),
                            "items" to itemMaps,
                            "subtotalPaisa" to inv.subtotalPaisa,
                            "totalDiscountPaisa" to inv.totalDiscountPaisa,
                            "afterDiscountPaisa" to inv.afterDiscountPaisa,
                            "totalGstPaisa" to inv.totalGstPaisa,
                            "paidAmountPaisa" to inv.paidAmountPaisa,
                            "balanceDuePaisa" to inv.balanceDuePaisa,
                            "grandTotalPaisa" to inv.grandTotalPaisa,
                            "notes" to inv.notes.take(500),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            // 5. Expenses
            for (e in snapshot.expenses) {
                val docRef = userDoc.collection("expenses").document(e.expenseId)
                activePath = docRef.path
                val existingSnap = docRef.get().await()
                if (!existingSnap.exists()) {
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "dateMillis" to e.dateMillis,
                            "category" to e.category.take(80),
                            "description" to e.description.take(250),
                            "amountPaisa" to e.amountPaisa,
                            "paymentAccount" to e.paymentAccount,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            // 6. Ledger Entries (immutable once created)
            for (l in snapshot.ledgerEntries) {
                val docRef = userDoc.collection("ledger").document(l.entryId)
                activePath = docRef.path
                val existingSnap = docRef.get().await()
                if (!existingSnap.exists()) {
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "transactionGroupId" to l.transactionGroupId,
                            "dateMillis" to l.dateMillis,
                            "referenceType" to l.referenceType,
                            "referenceId" to l.referenceId,
                            "referenceLabel" to l.referenceLabel.take(120),
                            "accountName" to l.accountName.take(100),
                            "debitPaisa" to l.debitPaisa,
                            "creditPaisa" to l.creditPaisa,
                            "narration" to l.narration.take(300),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            // 7. Business Settings
            val settingsRef = userDoc.collection("settings").document("business_profile")
            activePath = settingsRef.path
            val existingSettings = settingsRef.get().await()
            if (!existingSettings.exists()) {
                settingsRef.set(
                    mapOf(
                        "userId" to uid,
                        "businessName" to settings.businessName.take(120),
                        "businessSubtitle" to settings.businessSubtitle.take(160),
                        "businessAddress" to settings.businessAddress.take(300),
                        "businessPhone" to settings.businessPhone.take(40),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                settingsRef.update(
                    mapOf(
                        "businessName" to settings.businessName.take(120),
                        "businessSubtitle" to settings.businessSubtitle.take(160),
                        "businessAddress" to settings.businessAddress.take(300),
                        "businessPhone" to settings.businessPhone.take(40),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(
                CloudSyncSummary(
                    syncedBookers = snapshot.bookers.size,
                    syncedShops = snapshot.shops.size,
                    syncedProducts = snapshot.products.size,
                    syncedInvoices = snapshot.invoices.size,
                    syncedExpenses = snapshot.expenses.size,
                    syncedLedgerEntries = snapshot.ledgerEntries.size
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, activePath)
            Result.failure(e)
        }
    }

    suspend fun pullAllFromCloud(): Result<PulledCloudData> {
        var activePath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userDoc = db.collection("users").document(uid)

            activePath = "users/$uid/bookers"
            val bookerDocs = userDoc.collection("bookers").get().await()
            val bookers = bookerDocs.documents.map { doc ->
                BookerEntity(
                    bookerId = doc.id,
                    name = doc.getString("name") ?: "",
                    phone = doc.getString("phone") ?: "",
                    area = doc.getString("area") ?: "",
                    createdAtMillis = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: System.currentTimeMillis(),
                    updatedAtMillis = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: System.currentTimeMillis()
                )
            }

            activePath = "users/$uid/shops"
            val shopDocs = userDoc.collection("shops").get().await()
            val shops = shopDocs.documents.map { doc ->
                ShopEntity(
                    shopId = doc.id,
                    shopName = doc.getString("shopName") ?: "",
                    ownerName = doc.getString("ownerName") ?: "",
                    phone = doc.getString("phone") ?: "",
                    addressArea = doc.getString("addressArea") ?: "",
                    assignedBookerId = doc.getString("assignedBookerId") ?: "",
                    createdAtMillis = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: System.currentTimeMillis(),
                    updatedAtMillis = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: System.currentTimeMillis()
                )
            }

            activePath = "users/$uid/products"
            val productDocs = userDoc.collection("products").get().await()
            val products = productDocs.documents.map { doc ->
                ProductEntity(
                    productId = doc.id,
                    productCode = doc.getString("productCode") ?: "",
                    name = doc.getString("name") ?: "",
                    unitRatePaisa = doc.getLong("unitRatePaisa") ?: 0L,
                    stockQty = doc.getLong("stockQty") ?: 0L,
                    gstBps = (doc.getLong("gstBps") ?: 0L).toInt(),
                    createdAtMillis = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: System.currentTimeMillis(),
                    updatedAtMillis = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: System.currentTimeMillis()
                )
            }

            activePath = "users/$uid/invoices"
            val invoiceDocs = userDoc.collection("invoices").get().await()
            val invoices = invoiceDocs.documents.map { doc ->
                val invId = doc.id
                val entity = InvoiceEntity(
                    invoiceId = invId,
                    invoiceNo = doc.getString("invoiceNo") ?: "",
                    dateMillis = doc.getLong("dateMillis") ?: System.currentTimeMillis(),
                    status = doc.getString("status") ?: "Issued",
                    type = doc.getString("type") ?: "Sales",
                    taxMode = doc.getString("taxMode") ?: "Without GST",
                    shopId = doc.getString("shopId") ?: "",
                    shopNameSnapshot = doc.getString("shopNameSnapshot") ?: "",
                    shopPhoneSnapshot = doc.getString("shopPhoneSnapshot") ?: "",
                    shopAreaSnapshot = doc.getString("shopAreaSnapshot") ?: "",
                    bookerId = doc.getString("bookerId") ?: "",
                    bookerNameSnapshot = doc.getString("bookerNameSnapshot") ?: "",
                    subtotalPaisa = doc.getLong("subtotalPaisa") ?: 0L,
                    totalDiscountPaisa = doc.getLong("totalDiscountPaisa") ?: 0L,
                    afterDiscountPaisa = doc.getLong("afterDiscountPaisa") ?: 0L,
                    totalGstPaisa = doc.getLong("totalGstPaisa") ?: 0L,
                    paidAmountPaisa = doc.getLong("paidAmountPaisa") ?: 0L,
                    balanceDuePaisa = doc.getLong("balanceDuePaisa") ?: 0L,
                    grandTotalPaisa = doc.getLong("grandTotalPaisa") ?: 0L,
                    notes = doc.getString("notes") ?: "",
                    createdAtMillis = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: System.currentTimeMillis(),
                    updatedAtMillis = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: System.currentTimeMillis()
                )
                @Suppress("UNCHECKED_CAST")
                val rawItems = doc.get("items") as? List<Map<String, Any?>> ?: emptyList()
                val items = rawItems.mapIndexed { idx, map ->
                    InvoiceItemEntity(
                        itemId = (map["itemId"] as? String)?.takeIf { it.isNotBlank() } ?: "item_${UUID.randomUUID().toString().take(8)}",
                        invoiceId = invId,
                        lineOrder = (map["lineOrder"] as? Number)?.toInt() ?: (idx + 1),
                        productId = map["productId"] as? String ?: "",
                        productCode = map["productCode"] as? String ?: "",
                        productName = map["productName"] as? String ?: "",
                        qty = (map["qty"] as? Number)?.toLong() ?: 0L,
                        ratePaisa = (map["ratePaisa"] as? Number)?.toLong() ?: 0L,
                        grossPaisa = (map["grossPaisa"] as? Number)?.toLong() ?: 0L,
                        discountPaisa = (map["discountPaisa"] as? Number)?.toLong() ?: 0L,
                        discountBps = (map["discountBps"] as? Number)?.toInt() ?: 0,
                        afterDiscountPaisa = (map["afterDiscountPaisa"] as? Number)?.toLong() ?: 0L,
                        gstPaisa = (map["gstPaisa"] as? Number)?.toLong() ?: 0L,
                        gstBps = (map["gstBps"] as? Number)?.toInt() ?: 0,
                        totalPaisa = (map["totalPaisa"] as? Number)?.toLong() ?: 0L
                    )
                }
                InvoiceWithItems(entity, items)
            }

            activePath = "users/$uid/expenses"
            val expenseDocs = userDoc.collection("expenses").get().await()
            val expenses = expenseDocs.documents.map { doc ->
                ExpenseEntity(
                    expenseId = doc.id,
                    dateMillis = doc.getLong("dateMillis") ?: System.currentTimeMillis(),
                    category = doc.getString("category") ?: "General",
                    description = doc.getString("description") ?: "",
                    amountPaisa = doc.getLong("amountPaisa") ?: 0L,
                    paymentAccount = doc.getString("paymentAccount") ?: "Cash",
                    createdAtMillis = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: System.currentTimeMillis(),
                    updatedAtMillis = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: System.currentTimeMillis()
                )
            }

            activePath = "users/$uid/ledger"
            val ledgerDocs = userDoc.collection("ledger").get().await()
            val ledgerEntries = ledgerDocs.documents.map { doc ->
                LedgerEntryEntity(
                    entryId = doc.id,
                    transactionGroupId = doc.getString("transactionGroupId") ?: "",
                    dateMillis = doc.getLong("dateMillis") ?: System.currentTimeMillis(),
                    referenceType = doc.getString("referenceType") ?: "Invoice",
                    referenceId = doc.getString("referenceId") ?: "",
                    referenceLabel = doc.getString("referenceLabel") ?: "",
                    accountName = doc.getString("accountName") ?: "",
                    debitPaisa = doc.getLong("debitPaisa") ?: 0L,
                    creditPaisa = doc.getLong("creditPaisa") ?: 0L,
                    narration = doc.getString("narration") ?: "",
                    createdAtMillis = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: System.currentTimeMillis(),
                    updatedAtMillis = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: System.currentTimeMillis()
                )
            }

            activePath = "users/$uid/settings/business_profile"
            val settingsDoc = userDoc.collection("settings").document("business_profile").get().await()
            val settings = if (settingsDoc.exists()) {
                BusinessSettings(
                    businessName = settingsDoc.getString("businessName") ?: BusinessSettings.DEFAULT_BUSINESS_NAME,
                    businessSubtitle = settingsDoc.getString("businessSubtitle") ?: BusinessSettings.DEFAULT_BUSINESS_SUBTITLE,
                    businessAddress = settingsDoc.getString("businessAddress") ?: BusinessSettings.DEFAULT_BUSINESS_ADDRESS,
                    businessPhone = settingsDoc.getString("businessPhone") ?: ""
                )
            } else null

            Result.success(
                PulledCloudData(
                    bookers = bookers,
                    shops = shops,
                    products = products,
                    invoices = invoices,
                    expenses = expenses,
                    ledgerEntries = ledgerEntries,
                    businessSettings = settings
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, activePath)
            Result.failure(e)
        }
    }
}
