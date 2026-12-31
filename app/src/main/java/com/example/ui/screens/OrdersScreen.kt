package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Order
import com.example.model.OrderStatus
import com.example.model.formatCurrency
import com.example.model.parseOrderItems
import com.example.ui.components.EmptyOrdersState
import com.example.ui.components.StatusPill
import com.example.ui.theme.BrandBlack
import com.example.ui.theme.BrandYellow
import com.example.ui.theme.StatusDanger
import com.example.util.AppStrings
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun OrdersScreen(
    strings: AppStrings,
    businessName: String,
    orders: List<Order>,
    kitchenMode: Boolean,
    onToggleKitchenMode: (Boolean) -> Unit,
    onUpdateStatus: (Order, String, String) -> Unit,
    onConfirmCashPayment: (Order) -> Unit,
    onOpenCustomerPreview: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf("ALL") }
    var cancelTarget by remember { mutableStateOf<Order?>(null) }
    var cancelReason by remember { mutableStateOf("") }
    var receiptOrder by remember { mutableStateOf<Order?>(null) }

    val filters = listOf("ALL", "NEW", "ACCEPTED", "PREPARING", "READY", "COMPLETED", "CANCELLED")
    val filtered = remember(orders, selectedFilter, kitchenMode) {
        orders.filter { o ->
            val matchFilter = if (selectedFilter == "ALL") true else o.status == selectedFilter
            val matchKitchen = if (kitchenMode) o.status in listOf("NEW", "ACCEPTED", "PREPARING", "READY") else true
            matchFilter && matchKitchen
        }
    }

    val dateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(strings.navOrders, style = MaterialTheme.typography.headlineMedium)
                Text(
                    "${filtered.size} active tickets",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Kitchen, contentDescription = strings.kitchenMode, tint = if (kitchenMode) BrandYellow else MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.kitchenMode, style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = kitchenMode,
                    onCheckedChange = onToggleKitchenMode,
                    modifier = Modifier.testTag("kitchen_mode_switch")
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filters) { f ->
                FilterChip(
                    selected = selectedFilter == f,
                    onClick = { selectedFilter = f },
                    label = {
                        Text(if (f == "ALL") "All (${orders.size})" else f.lowercase().replaceFirstChar { it.uppercase() })
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            EmptyOrdersState(
                title = strings.noOrdersYet,
                subtitle = strings.noOrdersHint,
                actionLabel = strings.customerPreview,
                onAction = onOpenCustomerPreview
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { order ->
                    val items = remember(order.items) { parseOrderItems(order.items) }
                    val ts = order.createdAt?.toDate()?.let { dateFormat.format(it) } ?: "Just now"
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (kitchenMode && order.status == "NEW") {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        border = BorderStroke(
                            width = if (order.status == "NEW") 2.dp else 1.dp,
                            color = if (order.status == "NEW") BrandYellow else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(order.orderNumber, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                    Text(
                                        "${order.tableLabel} • $ts",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(
                                    status = order.status,
                                    label = OrderStatus.fromRaw(order.status).let { if (strings.isMarathi) it.labelMr else it.label }
                                )
                            }

                            if (order.customerName.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Customer: ${order.customerName}", style = MaterialTheme.typography.bodySmall)
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(8.dp))

                            items.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "${item.qty}× ${item.name}" + if (item.variant.isNotBlank()) " (${item.variant})" else "",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        formatCurrency(item.price * item.qty),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }

                            if (order.notes.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        "Note: ${order.notes}",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${order.paymentMethod} • ${order.paymentStatus}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    formatCurrency(order.totalAmount),
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Action workflow row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val nextAction: Pair<String, String>? = when (order.status) {
                                    "NEW" -> strings.accept to "ACCEPTED"
                                    "ACCEPTED" -> strings.startPreparing to "PREPARING"
                                    "PREPARING" -> strings.markReady to "READY"
                                    "READY" -> strings.complete to "COMPLETED"
                                    else -> null
                                }
                                if (nextAction != null) {
                                    Button(
                                        onClick = { onUpdateStatus(order, nextAction.second, "") },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = BrandYellow,
                                            contentColor = BrandBlack
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("order_advance_${order.id}")
                                    ) {
                                        Text(nextAction.first, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            cancelTarget = order
                                            cancelReason = ""
                                        },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text(strings.cancel, color = StatusDanger)
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = { receiptOrder = order },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Icon(Icons.Filled.Receipt, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Digital Receipt")
                                    }
                                }
                            }

                            if (order.paymentMethod == "CASH" && order.paymentStatus != "VERIFIED" && order.status != "CANCELLED") {
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = { onConfirmCashPayment(order) },
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Payments, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Confirm Cash Received")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    cancelTarget?.let { order ->
        AlertDialog(
            onDismissRequest = { cancelTarget = null },
            title = { Text("Cancel ${order.orderNumber}?") },
            text = {
                OutlinedTextField(
                    value = cancelReason,
                    onValueChange = { cancelReason = it },
                    label = { Text("Cancellation reason *") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateStatus(order, "CANCELLED", cancelReason.ifBlank { "Cancelled by business" })
                        cancelTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDanger)
                ) {
                    Text("Confirm Cancel")
                }
            },
            dismissButton = {
                TextButton(onClick = { cancelTarget = null }) { Text("Keep Order") }
            }
        )
    }

    receiptOrder?.let { order ->
        val items = parseOrderItems(order.items)
        AlertDialog(
            onDismissRequest = { receiptOrder = null },
            title = { Text("$businessName Receipt") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Order: ${order.orderNumber}", style = MaterialTheme.typography.labelMedium)
                    Text("Table: ${order.tableLabel}", style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider()
                    items.forEach {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${it.qty}× ${it.name}", style = MaterialTheme.typography.bodySmall)
                            Text(formatCurrency(it.price * it.qty), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Subtotal", style = MaterialTheme.typography.bodySmall)
                        Text(formatCurrency(order.subtotal), style = MaterialTheme.typography.labelSmall)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Tax (GST)", style = MaterialTheme.typography.bodySmall)
                        Text(formatCurrency(order.taxAmount), style = MaterialTheme.typography.labelSmall)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total Paid", style = MaterialTheme.typography.titleSmall)
                        Text(formatCurrency(order.totalAmount), style = MaterialTheme.typography.titleSmall)
                    }
                    Text("Payment: ${order.paymentMethod} (${order.paymentStatus})", style = MaterialTheme.typography.labelSmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { receiptOrder = null }) { Text("Close") }
            }
        )
    }
}
