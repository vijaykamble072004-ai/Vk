package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Business
import com.example.model.DashboardKpis
import com.example.model.Order
import com.example.model.Subscription
import com.example.model.formatCurrency
import com.example.ui.components.EmptyOrdersState
import com.example.ui.components.KpiCard
import com.example.ui.components.MetricPillRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.BrandBlack
import com.example.ui.theme.BrandYellow
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.AppStrings

@Composable
fun DashboardScreen(
    strings: AppStrings,
    business: Business,
    kpis: DashboardKpis,
    recentOrders: List<Order>,
    activeSubscription: Subscription?,
    isSuperAdmin: Boolean,
    onOpenOrders: () -> Unit,
    onOpenCatalog: () -> Unit,
    onOpenQr: () -> Unit,
    onOpenKitchenMode: () -> Unit,
    onOpenCustomerPreview: () -> Unit,
    onOpenSuperAdmin: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(BrandBlack, Color(0xFF1F2430))
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = business.name,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = "${business.category} • ${business.businessCode.ifBlank { "Verification Pending" }}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BrandYellow
                                )
                            }
                            StatusPill(status = business.status)
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text(
                                    text = strings.todaySales,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                                Text(
                                    text = formatCurrency(kpis.todaySales),
                                    style = MaterialTheme.typography.displaySmall,
                                    color = BrandYellow
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.1f)
                            ) {
                                Text(
                                    text = "${kpis.todayOrders} ${strings.todayOrders}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (business.status != "APPROVED") {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    border = BorderStroke(1.dp, BrandYellow)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, tint = BrandBlack)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Status: ${business.status}. Public QR ordering activates after Super Admin approval. You can prepare products and tables now.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }

        if (isSuperAdmin) {
            item {
                Surface(
                    onClick = onOpenSuperAdmin,
                    shape = RoundedCornerShape(16.dp),
                    color = BrandYellow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("dashboard_super_admin_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = BrandBlack)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = strings.superAdminPanel,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = BrandBlack
                            )
                        }
                        Text("OPEN →", style = MaterialTheme.typography.labelMedium, color = BrandBlack)
                    }
                }
            }
        }

        item {
            SectionHeader(title = strings.quickActions)
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickActionTile(strings.addProduct, Icons.Filled.AddBox, onOpenCatalog, Modifier.weight(1f), "qa_add_item")
                QuickActionTile(strings.generateQr, Icons.Filled.QrCode2, onOpenQr, Modifier.weight(1f), "qa_new_qr")
                QuickActionTile(strings.kitchenMode, Icons.Filled.Kitchen, onOpenKitchenMode, Modifier.weight(1f), "qa_kitchen")
                QuickActionTile(strings.customerPreview, Icons.Filled.Storefront, onOpenCustomerPreview, Modifier.weight(1f), "qa_preview")
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard(strings.newOrders, kpis.newOrders.toString(), Icons.Filled.NotificationsActive, StatusInfo, modifier = Modifier.weight(1f))
                KpiCard(strings.preparing, kpis.preparingOrders.toString(), Icons.Filled.RestaurantMenu, StatusWarning, modifier = Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard(strings.ready, kpis.readyOrders.toString(), Icons.Filled.CheckCircle, StatusSuccess, modifier = Modifier.weight(1f))
                KpiCard(strings.completed, kpis.completedOrders.toString(), Icons.Filled.ReceiptLong, BrandYellow, modifier = Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard(strings.pending, kpis.acceptedOrders.toString(), Icons.Filled.Schedule, StatusWarning, modifier = Modifier.weight(1f))
                KpiCard(strings.cancelled, kpis.cancelledOrders.toString(), Icons.Filled.Cancel, StatusDanger, modifier = Modifier.weight(1f))
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Payments, contentDescription = null, tint = BrandYellow)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.paymentSummary, style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    MetricPillRow("UPI Payments", formatCurrency(kpis.upiTotal), StatusSuccess)
                    MetricPillRow("Payment Gateway", formatCurrency(kpis.gatewayTotal), StatusInfo)
                    MetricPillRow("Cash at Counter", formatCurrency(kpis.cashTotal), StatusWarning)
                    if (activeSubscription != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Plan: ${activeSubscription.planName} (${activeSubscription.status})",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Live Order Feed",
                actionText = "View All",
                onAction = onOpenOrders
            )
        }

        if (recentOrders.isEmpty()) {
            item {
                EmptyOrdersState(
                    title = strings.noOrdersYet,
                    subtitle = strings.noOrdersHint,
                    actionLabel = strings.customerPreview,
                    onAction = onOpenCustomerPreview
                )
            }
        } else {
            items(recentOrders.take(5), key = { it.id }) { order ->
                Card(
                    onClick = onOpenOrders,
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${order.orderNumber} • ${order.tableLabel}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "${order.items.size} items • ${order.paymentMethod} (${order.paymentStatus})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formatCurrency(order.totalAmount),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            StatusPill(status = order.status)
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .height(82.dp)
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(BrandYellow.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
