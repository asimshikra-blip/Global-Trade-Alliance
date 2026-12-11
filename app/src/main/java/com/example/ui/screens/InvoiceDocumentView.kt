package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.BusinessSettings
import com.example.data.local.InvoiceWithItems
import com.example.print.InvoicePrintHelper
import com.example.ui.components.StatusBadge
import com.example.ui.theme.MonoNumberStyle
import com.example.util.MoneyMath
import java.io.File

/**
 * Full-screen/dialog preview of the customer invoice strictly displaying the user's business
 * ("Friends Trading") with ZERO mention of AirCore Studios.
 */
@Composable
fun InvoicePreviewDialog(
    invoiceWithItems: InvoiceWithItems,
    settings: BusinessSettings,
    onDismiss: () -> Unit,
    onRecordPaymentClick: () -> Unit
) {
    val context = LocalContext.current
    val inv = invoiceWithItems.invoice
    val items = invoiceWithItems.items.sortedBy { it.lineOrder }

    val customLogoBitmap = remember(settings.customLogoPath) {
        if (settings.customLogoPath.isNotBlank() && File(settings.customLogoPath).exists()) {
            BitmapFactory.decodeFile(settings.customLogoPath)?.asImageBitmap()
        } else null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            contentColor = Color(0xFF0F172A)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Action toolbar (outside printed paper surface)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFF1F5F9))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Customer Invoice Preview (${inv.invoiceNo})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F2942)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (inv.balanceDuePaisa > 0L) {
                            OutlinedButton(
                                onClick = onRecordPaymentClick,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Payments, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Receive Payment")
                            }
                        }
                        Button(
                            onClick = { InvoicePrintHelper.printInvoice(context, invoiceWithItems, settings) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("print_save_pdf_button")
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Print / Save PDF")
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close preview", tint = Color(0xFF0F172A))
                        }
                    }
                }

                // Exact Friends Trading Invoice Paper Layout
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Top Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Row(
                            modifier = Modifier.weight(1.4f),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(8.dp))
                                    .padding(4.dp)
                            ) {
                                if (customLogoBitmap != null) {
                                    Image(
                                        bitmap = customLogoBitmap,
                                        contentDescription = "${settings.businessName} Logo",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Fit
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_friends_trading_logo),
                                        contentDescription = "${settings.businessName} Logo",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Fit
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = settings.businessName,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF0F2942)
                                )
                                if (settings.businessSubtitle.isNotBlank()) {
                                    Text(
                                        text = settings.businessSubtitle,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF059669)
                                    )
                                }
                                if (settings.businessAddress.isNotBlank()) {
                                    Text(
                                        text = settings.businessAddress,
                                        fontSize = 11.sp,
                                        color = Color(0xFF475569)
                                    )
                                }
                                if (settings.businessPhone.isNotBlank()) {
                                    Text(
                                        text = "Phone: ${settings.businessPhone}",
                                        fontSize = 11.sp,
                                        color = Color(0xFF475569)
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = "INVOICE",
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.5.sp,
                                color = Color(0xFF0F2942)
                            )
                            Text(
                                text = "INVOICE NO.: ${inv.invoiceNo}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                style = MonoNumberStyle,
                                color = Color(0xFF0F172A)
                            )
                            Text(
                                text = "INVOICE DATE: ${MoneyMath.formatDate(inv.dateMillis)}",
                                fontSize = 11.sp,
                                color = Color(0xFF475569)
                            )
                            Spacer(Modifier.height(6.dp))
                            StatusBadge(inv.status)
                        }
                    }

                    HorizontalDivider(thickness = 2.dp, color = Color(0xFF0F2942))

                    // Middle 2-Column Info Grid
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFF8FAFC),
                            border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "BILL TO",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF0F2942)
                                )
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = Color(0xFFCBD5E1))
                                Text(inv.shopNameSnapshot, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                if (inv.shopAreaSnapshot.isNotBlank()) {
                                    Text(inv.shopAreaSnapshot, fontSize = 11.sp, color = Color(0xFF475569))
                                }
                                if (inv.shopPhoneSnapshot.isNotBlank()) {
                                    Text("Phone: ${inv.shopPhoneSnapshot}", fontSize = 11.sp, color = Color(0xFF475569))
                                }
                            }
                        }
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFF8FAFC),
                            border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "INVOICE INFORMATION",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF0F2942)
                                )
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = Color(0xFFCBD5E1))
                                Text("Type: ${inv.type}", fontSize = 12.sp)
                                Text("Tax Mode: ${inv.taxMode}", fontSize = 12.sp)
                                Text("Currency: PKR (Rs.)", fontSize = 12.sp)
                            }
                        }
                    }

                    // Booker Bar
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFF0FDF4),
                        border = BorderStroke(1.dp, Color(0xFF86EFAC))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "BOOKING & SALES CONTACTS",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF065F46)
                            )
                            Text(
                                text = "Booker: ${inv.bookerNameSnapshot}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                        }
                    }

                    // Items Table (horizontally scrollable on narrow screens, full-width on PC)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(6.dp))
                    ) {
                        // Dark Header Bar
                        Row(
                            modifier = Modifier
                                .background(Color(0xFF0F2942))
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TableHeaderCell("#", 32.dp, TextAlign.Center)
                            TableHeaderCell("Description", 190.dp, TextAlign.Start)
                            TableHeaderCell("Qty", 54.dp, TextAlign.End)
                            TableHeaderCell("Rate", 84.dp, TextAlign.End)
                            TableHeaderCell("Gross", 90.dp, TextAlign.End)
                            TableHeaderCell("Discount", 90.dp, TextAlign.End)
                            TableHeaderCell("After Disc.", 94.dp, TextAlign.End)
                            TableHeaderCell("GST", 86.dp, TextAlign.End)
                            TableHeaderCell("Total", 96.dp, TextAlign.End)
                        }

                        items.forEachIndexed { idx, item ->
                            val rowBg = if (idx % 2 == 1) Color(0xFFF8FAFC) else Color.White
                            Row(
                                modifier = Modifier
                                    .background(rowBg)
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    modifier = Modifier.width(32.dp),
                                    textAlign = TextAlign.Center,
                                    fontSize = 11.sp
                                )
                                Column(modifier = Modifier.width(190.dp)) {
                                    Text(
                                        text = item.productName,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        color = Color(0xFF0F172A)
                                    )
                                    Text(
                                        text = "Code: ${item.productCode}",
                                        style = MonoNumberStyle,
                                        fontSize = 10.sp,
                                        color = Color(0xFF64748B)
                                    )
                                }
                                TableMonoCell(item.qty.toString(), 54.dp)
                                TableMonoCell(MoneyMath.formatPkr(item.ratePaisa), 84.dp)
                                TableMonoCell(MoneyMath.formatPkr(item.grossPaisa), 90.dp)
                                Column(modifier = Modifier.width(90.dp), horizontalAlignment = Alignment.End) {
                                    Text(MoneyMath.formatPkr(item.discountPaisa), style = MonoNumberStyle, fontSize = 11.sp)
                                    Text("(${MoneyMath.formatBpsPercent(item.discountBps)})", fontSize = 10.sp, color = Color(0xFF64748B))
                                }
                                TableMonoCell(MoneyMath.formatPkr(item.afterDiscountPaisa), 94.dp)
                                Column(modifier = Modifier.width(86.dp), horizontalAlignment = Alignment.End) {
                                    Text(MoneyMath.formatPkr(item.gstPaisa), style = MonoNumberStyle, fontSize = 11.sp)
                                    Text("(${MoneyMath.formatBpsPercent(item.gstBps)})", fontSize = 10.sp, color = Color(0xFF64748B))
                                }
                                TableMonoCell(MoneyMath.formatPkr(item.totalPaisa), 96.dp, FontWeight.Bold)
                            }
                            HorizontalDivider(color = Color(0xFFE2E8F0))
                        }
                    }

                    // Bottom Right-Aligned Summary
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Surface(
                            modifier = Modifier.width(290.dp),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                            color = Color.White
                        ) {
                            Column {
                                InvoiceSummaryRow("Subtotal", MoneyMath.formatPkr(inv.subtotalPaisa))
                                InvoiceSummaryRow("Discount", "-${MoneyMath.formatPkr(inv.totalDiscountPaisa)}")
                                InvoiceSummaryRow("After Discount", MoneyMath.formatPkr(inv.afterDiscountPaisa))
                                InvoiceSummaryRow("GST", MoneyMath.formatPkr(inv.totalGstPaisa))
                                InvoiceSummaryRow("Paid", MoneyMath.formatPkr(inv.paidAmountPaisa))
                                InvoiceSummaryRow("Balance Due", MoneyMath.formatPkr(inv.balanceDuePaisa), bold = true)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFF0F2942))
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Grand Total",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = MoneyMath.formatPkr(inv.grandTotalPaisa),
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        style = MonoNumberStyle,
                                        fontSize = 15.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TableHeaderCell(text: String, width: androidx.compose.ui.unit.Dp, align: TextAlign) {
    Text(
        text = text,
        color = Color.White,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        textAlign = align,
        modifier = Modifier.width(width)
    )
}

@Composable
private fun TableMonoCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    weight: FontWeight = FontWeight.Normal
) {
    Text(
        text = text,
        style = MonoNumberStyle,
        fontSize = 11.sp,
        fontWeight = weight,
        textAlign = TextAlign.End,
        modifier = Modifier.width(width)
    )
}

@Composable
private fun InvoiceSummaryRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 11.sp, color = Color(0xFF475569))
        Text(
            text = value,
            fontSize = 11.sp,
            style = MonoNumberStyle,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = Color(0xFF0F172A)
        )
    }
    HorizontalDivider(color = Color(0xFFE2E8F0))
}
