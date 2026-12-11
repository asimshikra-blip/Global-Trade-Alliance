package com.example.data.firebase

import android.util.Log
import com.example.data.repository.FullAccountingSnapshot
import com.example.util.MoneyMath
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val AI_TAG = "AiAccountantService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

enum class AiActionType {
    NONE,
    CREATE_INVOICE,
    RECORD_PAYMENT,
    LOG_EXPENSE,
    SEARCH_FILTER
}

data class AiProposedLineItem(
    val productCode: String,
    val productName: String,
    val qty: Long,
    val discountPercent: Double
)

data class AiAccountantResponse(
    val reply: String,
    val actionType: AiActionType,
    val searchQuery: String = "",
    val shopName: String = "",
    val bookerName: String = "",
    val invoiceNo: String = "",
    val invoiceType: String = "Sales",
    val taxMode: String = "Without GST",
    val paidAmountPaisa: Long = 0L,
    val expenseCategory: String = "",
    val expenseDescription: String = "",
    val expenseAmountPaisa: Long = 0L,
    val paymentAccount: String = "Cash",
    val lineItems: List<AiProposedLineItem> = emptyList()
)

class AiAccountantService {

    private val responseSchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string(description = "Helpful response in English or Roman Urdu matching the user's language."),
            "actionType" to Schema.enumeration(
                values = listOf("NONE", "CREATE_INVOICE", "RECORD_PAYMENT", "LOG_EXPENSE", "SEARCH_FILTER"),
                description = "Database action proposed for 1-click user confirmation, or NONE / SEARCH_FILTER."
            ),
            "searchQuery" to Schema.string(description = "Search query string when actionType is SEARCH_FILTER."),
            "shopName" to Schema.string(description = "Target customer shop name."),
            "bookerName" to Schema.string(description = "Target booker name."),
            "invoiceNo" to Schema.string(description = "Invoice number for payment or reference."),
            "invoiceType" to Schema.enumeration(values = listOf("Sales", "Return")),
            "taxMode" to Schema.enumeration(values = listOf("Without GST", "With GST")),
            "paidAmountRupees" to Schema.string(description = "Amount paid in PKR rupees as decimal string e.g. '5000' or '0'."),
            "expenseCategory" to Schema.string(description = "Expense category e.g. Fuel, Rent, Utilities, Salary."),
            "expenseDescription" to Schema.string(description = "Expense description."),
            "expenseAmountRupees" to Schema.string(description = "Expense amount in PKR rupees as string."),
            "paymentAccount" to Schema.enumeration(values = listOf("Cash", "Bank")),
            "lineItems" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "productCode" to Schema.string(description = "SKU product code"),
                        "productName" to Schema.string(description = "Product name"),
                        "qty" to Schema.integer(description = "Quantity"),
                        "discountPercent" to Schema.string(description = "Discount percentage e.g. '5' or '0'")
                    ),
                    optionalProperties = listOf("discountPercent")
                ),
                description = "Line items when drafting an invoice."
            )
        ),
        optionalProperties = listOf(
            "searchQuery", "shopName", "bookerName", "invoiceNo", "invoiceType",
            "taxMode", "paidAmountRupees", "expenseCategory", "expenseDescription",
            "expenseAmountRupees", "paymentAccount", "lineItems"
        )
    )

    private val systemPrompt = content("system") {
        text(
            """
            You are the AirCore Studios AI Accountant Assistant for a Pakistani wholesale distribution business.
            You understand both English and Roman Urdu (e.g., "Bilal booker ki bills dikhao", "Al-Noor Store ka baqi balance batao", "petrol expense 2500 add karo", "invoice draft karo").
            All monetary values are in PKR (Rs.).
            You will receive a compact live JSON snapshot of the user's real database (Bookers, Shops, Products, Invoices, Expenses, Summary Totals).
            RULES:
            1. Never invent fake numbers, invoices, shops, or products not present in the snapshot (unless drafting a new record the user explicitly asked to create).
            2. If the database is empty, clearly inform the user in English or Roman Urdu (matching their language) and offer next steps.
            3. When the user asks to create an invoice, record a payment, or log an expense, populate the structured fields accurately with `actionType` = CREATE_INVOICE, RECORD_PAYMENT, or LOG_EXPENSE so the app shows a 1-click confirmation card. Do not claim it is already saved—say it is ready for 1-click confirmation.
            4. When the user asks to view/filter bills for a specific Booker, Shop, Phone, or Product Code, answer their question using the live snapshot AND set `actionType` = SEARCH_FILTER with `searchQuery` so they can jump straight to those filtered results if helpful.
            5. Keep responses concise, accurate, and formatted cleanly in plain text.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = this@AiAccountantService.responseSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary AI model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(AI_TAG, "Primary AI model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun buildDatabaseContextJson(snapshot: FullAccountingSnapshot): String {
        val root = JSONObject()

        val bookersArr = JSONArray()
        snapshot.bookers.take(50).forEach { b ->
            bookersArr.put(JSONObject().apply {
                put("name", b.name)
                put("phone", b.phone)
                put("area", b.area)
            })
        }
        root.put("bookers", bookersArr)

        val shopsArr = JSONArray()
        val bookerNameMap = snapshot.bookers.associateBy({ it.bookerId }, { it.name })
        snapshot.shops.take(80).forEach { s ->
            shopsArr.put(JSONObject().apply {
                put("shopName", s.shopName)
                put("ownerName", s.ownerName)
                put("phone", s.phone)
                put("area", s.addressArea)
                put("assignedBooker", bookerNameMap[s.assignedBookerId] ?: "")
            })
        }
        root.put("shops", shopsArr)

        val prodArr = JSONArray()
        snapshot.products.take(100).forEach { p ->
            prodArr.put(JSONObject().apply {
                put("code", p.productCode)
                put("name", p.name)
                put("ratePkr", MoneyMath.formatPkr(p.unitRatePaisa))
                put("stockQty", p.stockQty)
                put("gstPercent", MoneyMath.formatBpsPercent(p.gstBps))
            })
        }
        root.put("products", prodArr)

        val invArr = JSONArray()
        snapshot.invoices.take(60).forEach { iw ->
            val inv = iw.invoice
            invArr.put(JSONObject().apply {
                put("invoiceNo", inv.invoiceNo)
                put("date", MoneyMath.formatDate(inv.dateMillis))
                put("type", inv.type)
                put("status", inv.status)
                put("taxMode", inv.taxMode)
                put("shop", inv.shopNameSnapshot)
                put("booker", inv.bookerNameSnapshot)
                put("grandTotalPkr", MoneyMath.formatPkr(inv.grandTotalPaisa))
                put("paidPkr", MoneyMath.formatPkr(inv.paidAmountPaisa))
                put("balanceDuePkr", MoneyMath.formatPkr(inv.balanceDuePaisa))
                put("items", JSONArray(iw.items.map { "${it.productCode} (${it.productName}) x${it.qty}" }))
            })
        }
        root.put("invoices", invArr)

        val totalSupplied = snapshot.invoices.filter { it.invoice.type == "Sales" }.sumOf { it.invoice.grandTotalPaisa }
        val totalPaid = snapshot.invoices.filter { it.invoice.type == "Sales" }.sumOf { it.invoice.paidAmountPaisa }
        val totalDue = snapshot.invoices.filter { it.invoice.type == "Sales" }.sumOf { it.invoice.balanceDuePaisa }
        val totalExpenses = snapshot.expenses.sumOf { it.amountPaisa }

        root.put("summary", JSONObject().apply {
            put("totalSalesPkr", MoneyMath.formatPkr(totalSupplied))
            put("totalCollectedPkr", MoneyMath.formatPkr(totalPaid))
            put("totalBalanceDuePkr", MoneyMath.formatPkr(totalDue))
            put("totalExpensesPkr", MoneyMath.formatPkr(totalExpenses))
        })

        return root.toString()
    }

    suspend fun askAssistant(
        userMessage: String,
        snapshot: FullAccountingSnapshot
    ): AiAccountantResponse {
        val dbContext = buildDatabaseContextJson(snapshot)
        val promptText = """
            LIVE_DATABASE_JSON:
            $dbContext

            USER_COMMAND:
            $userMessage
        """.trimIndent()

        val jsonStr = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptText).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonStr.isBlank()) {
            throw IllegalStateException("AI Assistant returned an empty response.")
        }

        val json = JSONObject(jsonStr)
        val reply = json.optString("reply", "I could not process that request.")
        val actionRaw = json.optString("actionType", "NONE")
        val actionType = AiActionType.entries.firstOrNull { it.name == actionRaw } ?: AiActionType.NONE

        val lineItems = mutableListOf<AiProposedLineItem>()
        val itemsArr = json.optJSONArray("lineItems")
        if (itemsArr != null) {
            for (i in 0 until itemsArr.length()) {
                val itemObj = itemsArr.getJSONObject(i)
                lineItems += AiProposedLineItem(
                    productCode = itemObj.optString("productCode", ""),
                    productName = itemObj.optString("productName", ""),
                    qty = itemObj.optLong("qty", 1L).coerceAtLeast(1L),
                    discountPercent = itemObj.optString("discountPercent", "0").toDoubleOrNull() ?: 0.0
                )
            }
        }

        return AiAccountantResponse(
            reply = reply,
            actionType = actionType,
            searchQuery = json.optString("searchQuery", ""),
            shopName = json.optString("shopName", ""),
            bookerName = json.optString("bookerName", ""),
            invoiceNo = json.optString("invoiceNo", ""),
            invoiceType = json.optString("invoiceType", "Sales").let { if (it == "Return") "Return" else "Sales" },
            taxMode = json.optString("taxMode", "Without GST").let { if (it == "With GST") "With GST" else "Without GST" },
            paidAmountPaisa = MoneyMath.parseRupeesToPaisa(json.optString("paidAmountRupees", "0")),
            expenseCategory = json.optString("expenseCategory", "General"),
            expenseDescription = json.optString("expenseDescription", ""),
            expenseAmountPaisa = MoneyMath.parseRupeesToPaisa(json.optString("expenseAmountRupees", "0")),
            paymentAccount = json.optString("paymentAccount", "Cash").let { if (it == "Bank") "Bank" else "Cash" },
            lineItems = lineItems
        )
    }
}
