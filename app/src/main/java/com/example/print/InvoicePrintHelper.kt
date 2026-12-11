package com.example.print

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.print.PrintAttributes
import android.print.PrintManager
import android.util.Base64
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.R
import com.example.data.local.BusinessSettings
import com.example.data.local.InvoiceWithItems
import com.example.util.MoneyMath
import java.io.ByteArrayOutputStream
import java.io.File

object InvoicePrintHelper {

    private fun escapeHtml(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

    private fun loadLogoDataUri(context: Context, settings: BusinessSettings): String {
        val bitmap: Bitmap? = if (settings.customLogoPath.isNotBlank() && File(settings.customLogoPath).exists()) {
            BitmapFactory.decodeFile(settings.customLogoPath)
        } else {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_friends_trading_logo)
        }
        if (bitmap == null) return ""
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 90, baos)
        val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        return "data:image/png;base64,$b64"
    }

    /**
     * Builds exact Friends Trading A4 printable HTML invoice with zero mention of AirCore Studios.
     */
    fun buildInvoiceHtml(
        context: Context,
        invoiceWithItems: InvoiceWithItems,
        settings: BusinessSettings
    ): String {
        val inv = invoiceWithItems.invoice
        val items = invoiceWithItems.items.sortedBy { it.lineOrder }
        val logoDataUri = loadLogoDataUri(context, settings)

        val statusClass = when (inv.status) {
            "Paid" -> "status-paid"
            "Partial" -> "status-partial"
            else -> "status-issued"
        }

        val itemRowsHtml = items.mapIndexed { idx, item ->
            val discPct = MoneyMath.formatBpsPercent(item.discountBps)
            val gstPct = MoneyMath.formatBpsPercent(item.gstBps)
            """
            <tr>
              <td class="c-center">${idx + 1}</td>
              <td>
                <div class="prod-name">${escapeHtml(item.productName)}</div>
                <div class="prod-code">Code: ${escapeHtml(item.productCode)}</div>
              </td>
              <td class="c-right mono">${item.qty}</td>
              <td class="c-right mono">${MoneyMath.formatPkr(item.ratePaisa)}</td>
              <td class="c-right mono">${MoneyMath.formatPkr(item.grossPaisa)}</td>
              <td class="c-right mono">
                <div>${MoneyMath.formatPkr(item.discountPaisa)}</div>
                <div class="sub-pct">($discPct)</div>
              </td>
              <td class="c-right mono">${MoneyMath.formatPkr(item.afterDiscountPaisa)}</td>
              <td class="c-right mono">
                <div>${MoneyMath.formatPkr(item.gstPaisa)}</div>
                <div class="sub-pct">($gstPct)</div>
              </td>
              <td class="c-right mono bold">${MoneyMath.formatPkr(item.totalPaisa)}</td>
            </tr>
            """.trimIndent()
        }.joinToString("\n")

        return """
        <!DOCTYPE html>
        <html lang="en">
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1" />
          <style>
            @page { size: A4; margin: 14mm; }
            * { box-sizing: border-box; }
            body {
              font-family: 'Segoe UI', Roboto, Arial, sans-serif;
              color: #0F172A;
              margin: 0;
              padding: 18px;
              font-size: 12px;
              line-height: 1.4;
              background: #FFFFFF;
            }
            .header {
              display: flex;
              justify-content: space-between;
              align-items: flex-start;
              border-bottom: 2px solid #0F2942;
              padding-bottom: 14px;
              margin-bottom: 16px;
            }
            .brand-left {
              display: flex;
              align-items: flex-start;
              gap: 14px;
              max-width: 62%;
            }
            .logo-box img {
              width: 64px;
              height: 64px;
              object-fit: contain;
              border-radius: 6px;
              border: 1px solid #E2E8F0;
              padding: 2px;
            }
            .company-name {
              font-size: 22px;
              font-weight: 800;
              color: #0F2942;
              margin: 0;
            }
            .company-sub {
              font-size: 12px;
              font-weight: 600;
              color: #059669;
              margin: 2px 0 4px 0;
            }
            .company-addr {
              font-size: 11px;
              color: #475569;
              margin: 0;
            }
            .inv-right {
              text-align: right;
            }
            .inv-title {
              font-size: 26px;
              font-weight: 900;
              letter-spacing: 1.5px;
              color: #0F2942;
              margin: 0 0 8px 0;
            }
            .meta-line {
              font-size: 11px;
              color: #334155;
              margin: 2px 0;
            }
            .meta-label {
              font-weight: 700;
              color: #64748B;
              margin-right: 6px;
            }
            .status-badge {
              display: inline-block;
              padding: 3px 10px;
              border-radius: 999px;
              font-size: 11px;
              font-weight: 700;
              margin-top: 6px;
              text-transform: uppercase;
            }
            .status-paid { background: #D1FAE5; color: #065F46; }
            .status-partial { background: #FEF3C7; color: #92400E; }
            .status-issued { background: #E2E8F0; color: #1E293B; }

            .info-grid {
              display: flex;
              gap: 16px;
              margin-bottom: 12px;
            }
            .info-box {
              flex: 1;
              border: 1px solid #CBD5E1;
              border-radius: 6px;
              padding: 10px 12px;
              background: #F8FAFC;
            }
            .box-heading {
              font-size: 10px;
              font-weight: 800;
              text-transform: uppercase;
              letter-spacing: 0.8px;
              color: #0F2942;
              border-bottom: 1px solid #CBD5E1;
              padding-bottom: 4px;
              margin-bottom: 6px;
            }
            .booker-bar {
              border: 1px solid #CBD5E1;
              border-left: 4px solid #059669;
              border-radius: 6px;
              padding: 8px 12px;
              margin-bottom: 14px;
              background: #F0FDF4;
              display: flex;
              justify-content: space-between;
              align-items: center;
            }
            .booker-label {
              font-size: 10px;
              font-weight: 800;
              text-transform: uppercase;
              letter-spacing: 0.8px;
              color: #065F46;
            }
            .booker-val {
              font-size: 13px;
              font-weight: 700;
              color: #0F172A;
            }
            table {
              width: 100%;
              border-collapse: collapse;
              margin-bottom: 16px;
            }
            thead th {
              background: #0F2942;
              color: #FFFFFF;
              font-size: 10px;
              font-weight: 700;
              text-transform: uppercase;
              padding: 8px 6px;
              text-align: left;
              border: 1px solid #0F2942;
            }
            thead th.c-right { text-align: right; }
            thead th.c-center { text-align: center; }
            tbody td {
              padding: 7px 6px;
              border-bottom: 1px solid #E2E8F0;
              border-left: 1px solid #E2E8F0;
              border-right: 1px solid #E2E8F0;
              vertical-align: top;
              font-size: 11px;
            }
            tbody tr:nth-child(even) { background: #F8FAFC; }
            .c-right { text-align: right; }
            .c-center { text-align: center; }
            .mono { font-family: 'Consolas', 'Courier New', monospace; }
            .bold { font-weight: 700; }
            .prod-name { font-weight: 600; color: #0F172A; }
            .prod-code { font-size: 10px; color: #64748B; font-family: 'Consolas', monospace; }
            .sub-pct { font-size: 10px; color: #64748B; }

            .summary-wrap {
              display: flex;
              justify-content: flex-end;
            }
            .summary-box {
              width: 280px;
              border: 1px solid #CBD5E1;
              border-radius: 6px;
              overflow: hidden;
            }
            .sum-row {
              display: flex;
              justify-content: space-between;
              padding: 6px 12px;
              border-bottom: 1px solid #E2E8F0;
              font-size: 11px;
            }
            .sum-grand {
              background: #0F2942;
              color: #FFFFFF;
              font-size: 14px;
              font-weight: 800;
              padding: 9px 12px;
              display: flex;
              justify-content: space-between;
            }
            @media print {
              body { padding: 0; }
            }
          </style>
        </head>
        <body>
          <div class="header">
            <div class="brand-left">
              ${if (logoDataUri.isNotBlank()) "<div class=\"logo-box\"><img src=\"$logoDataUri\" alt=\"Logo\" /></div>" else ""}
              <div>
                <h1 class="company-name">${escapeHtml(settings.businessName)}</h1>
                ${if (settings.businessSubtitle.isNotBlank()) "<p class=\"company-sub\">${escapeHtml(settings.businessSubtitle)}</p>" else ""}
                ${if (settings.businessAddress.isNotBlank()) "<p class=\"company-addr\">${escapeHtml(settings.businessAddress)}</p>" else ""}
                ${if (settings.businessPhone.isNotBlank()) "<p class=\"company-addr\">Phone: ${escapeHtml(settings.businessPhone)}</p>" else ""}
              </div>
            </div>
            <div class="inv-right">
              <div class="inv-title">INVOICE</div>
              <div class="meta-line"><span class="meta-label">INVOICE NO.:</span><span class="mono bold">${escapeHtml(inv.invoiceNo)}</span></div>
              <div class="meta-line"><span class="meta-label">INVOICE DATE:</span><span>${escapeHtml(MoneyMath.formatDate(inv.dateMillis))}</span></div>
              <div><span class="status-badge $statusClass">${escapeHtml(inv.status)}</span></div>
            </div>
          </div>

          <div class="info-grid">
            <div class="info-box">
              <div class="box-heading">Bill To</div>
              <div class="bold">${escapeHtml(inv.shopNameSnapshot)}</div>
              ${if (inv.shopAreaSnapshot.isNotBlank()) "<div>${escapeHtml(inv.shopAreaSnapshot)}</div>" else ""}
              ${if (inv.shopPhoneSnapshot.isNotBlank()) "<div>Phone: ${escapeHtml(inv.shopPhoneSnapshot)}</div>" else ""}
            </div>
            <div class="info-box">
              <div class="box-heading">Invoice Information</div>
              <div><span class="meta-label">Type:</span> ${escapeHtml(inv.type)}</div>
              <div><span class="meta-label">Tax Mode:</span> ${escapeHtml(inv.taxMode)}</div>
              <div><span class="meta-label">Currency:</span> PKR (Rs.)</div>
            </div>
          </div>

          <div class="booker-bar">
            <span class="booker-label">Booking &amp; Sales Contacts</span>
            <span class="booker-val">Booker: ${escapeHtml(inv.bookerNameSnapshot)}</span>
          </div>

          <table>
            <thead>
              <tr>
                <th class="c-center">#</th>
                <th>Description</th>
                <th class="c-right">Qty</th>
                <th class="c-right">Rate</th>
                <th class="c-right">Gross</th>
                <th class="c-right">Discount</th>
                <th class="c-right">After Disc.</th>
                <th class="c-right">GST</th>
                <th class="c-right">Total</th>
              </tr>
            </thead>
            <tbody>
              $itemRowsHtml
            </tbody>
          </table>

          <div class="summary-wrap">
            <div class="summary-box">
              <div class="sum-row"><span>Subtotal</span><span class="mono">${MoneyMath.formatPkr(inv.subtotalPaisa)}</span></div>
              <div class="sum-row"><span>Discount</span><span class="mono">-${MoneyMath.formatPkr(inv.totalDiscountPaisa)}</span></div>
              <div class="sum-row"><span>After Discount</span><span class="mono">${MoneyMath.formatPkr(inv.afterDiscountPaisa)}</span></div>
              <div class="sum-row"><span>GST</span><span class="mono">${MoneyMath.formatPkr(inv.totalGstPaisa)}</span></div>
              <div class="sum-row"><span>Paid</span><span class="mono">${MoneyMath.formatPkr(inv.paidAmountPaisa)}</span></div>
              <div class="sum-row"><span>Balance Due</span><span class="mono bold">${MoneyMath.formatPkr(inv.balanceDuePaisa)}</span></div>
              <div class="sum-grand"><span>Grand Total</span><span class="mono">${MoneyMath.formatPkr(inv.grandTotalPaisa)}</span></div>
            </div>
          </div>
        </body>
        </html>
        """.trimIndent()
    }

    fun printInvoice(
        context: Context,
        invoiceWithItems: InvoiceWithItems,
        settings: BusinessSettings
    ) {
        val html = buildInvoiceHtml(context, invoiceWithItems, settings)
        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
                val jobName = "${settings.businessName} - ${invoiceWithItems.invoice.invoiceNo}"
                val adapter = webView.createPrintDocumentAdapter(jobName)
                val attrs = PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()
                printManager.print(jobName, adapter, attrs)
            }
        }
        webView.loadDataWithBaseURL(null, html, "text/HTML", "UTF-8", null)
    }
}
