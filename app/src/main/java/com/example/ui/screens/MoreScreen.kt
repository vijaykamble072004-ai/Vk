package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.AppThemeMode
import com.example.model.Business
import com.example.model.BusinessSetting
import com.example.model.BusinessUser
import com.example.model.Order
import com.example.model.PaymentRecord
import com.example.model.StaffRole
import com.example.model.Subscription
import com.example.model.SubscriptionPlan
import com.example.model.formatCurrency
import com.example.model.parseOrderItems
import com.example.ui.components.MetricPillRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.BrandBlack
import com.example.ui.theme.BrandYellow
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.AppStrings
import com.example.util.QrCodeGenerator

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoreScreen(
    strings: AppStrings,
    business: Business,
    orders: List<Order>,
    payments: List<PaymentRecord>,
    staff: List<BusinessUser>,
    plans: List<SubscriptionPlan>,
    subscriptions: List<Subscription>,
    settings: BusinessSetting?,
    themeMode: AppThemeMode,
    isSuperAdmin: Boolean,
    onSetLanguage: (String) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSaveSettings: (String, Boolean, Boolean, Double, String, String, Boolean, String) -> Unit,
    onAddStaff: (String, String, String, String) -> Unit,
    onRemoveStaff: (BusinessUser) -> Unit,
    onRequestSubscription: (SubscriptionPlan, String) -> Unit,
    onSubmitSupport: (String, String) -> Unit,
    onOpenSuperAdmin: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(strings.reports, strings.payments, strings.staff, strings.subscription, strings.settings)

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title) }
                )
            }
        }

        when (selectedTab) {
            0 -> ReportsTab(business, orders) {
                QrCodeGenerator.exportOrdersCsv(context, business.name, orders)
            }
            1 -> PaymentsTab(business, settings, payments, onSaveSettings)
            2 -> StaffTab(staff, onAddStaff, onRemoveStaff)
            3 -> SubscriptionsTab(plans, subscriptions, onRequestSubscription)
            4 -> SettingsTab(
                strings = strings,
                business = business,
                themeMode = themeMode,
                isSuperAdmin = isSuperAdmin,
                onSetLanguage = onSetLanguage,
                onSetThemeMode = onSetThemeMode,
                onSubmitSupport = onSubmitSupport,
                onOpenSuperAdmin = onOpenSuperAdmin,
                onSignOut = onSignOut
            )
        }
    }
}

@Composable
private fun ReportsTab(
    business: Business,
    orders: List<Order>,
    onExportCsv: () -> Unit
) {
    val valid = remember(orders) { orders.filter { it.status != "CANCELLED" } }
    val totalRevenue = valid.sumOf { it.totalAmount }
    val upi = valid.filter { it.paymentMethod == "UPI" }.sumOf { it.totalAmount }
    val gateway = valid.filter { it.paymentMethod == "GATEWAY" }.sumOf { it.totalAmount }
    val cash = valid.filter { it.paymentMethod == "CASH" }.sumOf { it.totalAmount }

    val topProducts = remember(valid) {
        valid.flatMap { parseOrderItems(it.items) }
            .groupBy { it.name }
            .mapValues { (_, list) -> list.sumOf { it.qty } }
            .entries
            .sortedByDescending { it.value }
            .take(5)
    }

    val chartBars = listOf(
        "UPI" to upi.toFloat(),
        "Gateway" to gateway.toFloat(),
        "Cash" to cash.toFloat()
    )
    val maxVal = (chartBars.maxOfOrNull { it.second } ?: 1f).coerceAtLeast(1f)

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.BarChart, contentDescription = null, tint = BrandYellow)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Analytics & Reports", style = MaterialTheme.typography.titleLarge)
                }
                Button(
                    onClick = onExportCsv,
                    colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = BrandBlack),
                    modifier = Modifier.height(48.dp).testTag("export_csv_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("CSV")
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Total Sales (${business.businessCode.ifBlank { business.name }})", style = MaterialTheme.typography.bodySmall)
                    Text(formatCurrency(totalRevenue), style = MaterialTheme.typography.displaySmall)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Total: ${orders.size} • Completed: ${orders.count { it.status == "COMPLETED" }} • Cancelled: ${orders.count { it.status == "CANCELLED" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                    ) {
                        val barWidth = size.width / (chartBars.size * 2f)
                        val gap = barWidth
                        val colors = listOf(StatusSuccess, StatusInfo, StatusWarning)
                        chartBars.forEachIndexed { idx, (_, value) ->
                            val barH = ((value / maxVal) * (size.height - 20f)).coerceAtLeast(8f)
                            val x = gap / 2f + idx * (barWidth + gap)
                            val y = size.height - barH
                            drawRoundRect(
                                color = colors[idx % colors.size],
                                topLeft = Offset(x, y),
                                size = Size(barWidth, barH),
                                cornerRadius = CornerRadius(12f, 12f)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    MetricPillRow("UPI", formatCurrency(upi), StatusSuccess)
                    MetricPillRow("Payment Gateway", formatCurrency(gateway), StatusInfo)
                    MetricPillRow("Cash at Counter", formatCurrency(cash), StatusWarning)
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Most Ordered Products", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    if (topProducts.isEmpty()) {
                        Text("No completed sales data yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        topProducts.forEach { (name, qty) ->
                            MetricPillRow(name, "$qty sold", BrandYellow)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentsTab(
    business: Business,
    settings: BusinessSetting?,
    payments: List<PaymentRecord>,
    onSaveSettings: (String, Boolean, Boolean, Double, String, String, Boolean, String) -> Unit
) {
    var upiId by remember(settings) { mutableStateOf(settings?.upiId.orEmpty()) }
    var taxText by remember(settings) { mutableStateOf((settings?.taxPercent ?: 5.0).toString()) }
    var gstNumber by remember(settings) { mutableStateOf(settings?.gstNumber.orEmpty()) }
    var gatewayEnabled by remember(settings) { mutableStateOf(settings?.gatewayEnabled ?: false) }
    var cashEnabled by remember(settings) { mutableStateOf(settings?.cashEnabled ?: true) }
    var acceptingOrders by remember(settings) { mutableStateOf(settings?.acceptingOrders ?: true) }
    var showUpiPreview by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Payments, contentDescription = null, tint = BrandYellow)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Payment & Tax Configuration", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Gateway API secrets are stored exclusively on backend Cloud Functions webhooks — never inside client apps.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(upiId, { upiId = it }, label = { Text("UPI VPA ID (e.g., shop@upi)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            taxText, { taxText = it }, label = { Text("GST Tax %") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(0.6f)
                        )
                        OutlinedTextField(gstNumber, { gstNumber = it }, label = { Text("GSTIN (Optional)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Cash at Counter")
                        Switch(checked = cashEnabled, onCheckedChange = { cashEnabled = it })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Webhook Payment Gateway")
                        Switch(checked = gatewayEnabled, onCheckedChange = { gatewayEnabled = it })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Accepting Live QR Orders")
                        Switch(checked = acceptingOrders, onCheckedChange = { acceptingOrders = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                onSaveSettings(
                                    upiId, gatewayEnabled, cashEnabled,
                                    taxText.toDoubleOrNull() ?: 5.0,
                                    "INR", gstNumber, acceptingOrders,
                                    "Thank you for visiting ${business.name}!"
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = BrandBlack),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Save Settings", fontWeight = FontWeight.Bold) }
                        if (upiId.isNotBlank()) {
                            OutlinedButton(onClick = { showUpiPreview = true }, modifier = Modifier.height(48.dp)) {
                                Icon(Icons.Filled.QrCode2, contentDescription = null)
                            }
                        }
                    }
                }
            }
        }
        item {
            Text("Isolated Transaction Ledger (${payments.size})", style = MaterialTheme.typography.titleMedium)
        }
        items(payments, key = { it.id }) { pay ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("${pay.orderNumber} • ${pay.method}", style = MaterialTheme.typography.titleSmall)
                        Text(pay.transactionId, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(formatCurrency(pay.amount), style = MaterialTheme.typography.titleSmall)
                        StatusPill(status = pay.status)
                    }
                }
            }
        }
    }

    if (showUpiPreview) {
        val uri = QrCodeGenerator.buildUpiPaymentUri(upiId, business.name, 100.0, "SAMPLE")
        val bmp = remember(uri) { QrCodeGenerator.renderQrBitmap(uri, 520, "₹") }
        AlertDialog(
            onDismissRequest = { showUpiPreview = false },
            title = { Text("Dynamic UPI QR Preview") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Box(Modifier.size(210.dp).clip(RoundedCornerShape(14.dp)).background(Color.White).padding(8.dp)) {
                        Image(bitmap = bmp.asImageBitmap(), contentDescription = "UPI QR", modifier = Modifier.fillMaxSize())
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(upiId, style = MaterialTheme.typography.labelMedium)
                    Text("Verify payments server-side via webhook.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { showUpiPreview = false }) { Text("Close") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffTab(
    staff: List<BusinessUser>,
    onAddStaff: (String, String, String, String) -> Unit,
    onRemoveStaff: (BusinessUser) -> Unit
) {
    var uid by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("KITCHEN") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Group, contentDescription = null, tint = BrandYellow)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Add Staff Member", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(uid, { uid = it }, label = { Text("Staff Firebase UID *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(email, { email = it }, label = { Text("Staff Google Email *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(name, { name = it }, label = { Text("Display Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(StaffRole.MANAGER, StaffRole.CASHIER, StaffRole.KITCHEN).forEach { r ->
                            FilterChip(selected = role == r.name, onClick = { role = r.name }, label = { Text(r.label) })
                        }
                    }
                    Button(
                        onClick = {
                            if (uid.isNotBlank() && email.contains("@")) {
                                onAddStaff(uid, email, name, role)
                                uid = ""; email = ""; name = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = BrandBlack),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Grant Role Access", fontWeight = FontWeight.Bold) }
                }
            }
        }
        items(staff, key = { it.id }) { member ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(member.displayName, style = MaterialTheme.typography.titleSmall)
                        Text("${member.email} • ${member.role}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onRemoveStaff(member) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Remove staff", tint = StatusDanger)
                    }
                }
            }
        }
    }
}

@Composable
private fun SubscriptionsTab(
    plans: List<SubscriptionPlan>,
    subscriptions: List<Subscription>,
    onRequestSubscription: (SubscriptionPlan, String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (subscriptions.isNotEmpty()) {
            item { Text("Your Subscription History", style = MaterialTheme.typography.titleMedium) }
            items(subscriptions, key = { it.id }) { sub ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(sub.planName, style = MaterialTheme.typography.titleSmall)
                            Text("${sub.billingCycle} • ${formatCurrency(sub.price)}", style = MaterialTheme.typography.labelSmall)
                        }
                        StatusPill(status = sub.status)
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = BrandYellow)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Available SaaS Plans", style = MaterialTheme.typography.titleLarge)
            }
        }
        if (plans.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        "No subscription plans published yet. Super Admin can create Basic, Standard, and Premium plans in the Super Admin Panel.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(plans, key = { it.id }) { plan ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(if (plan.tier == "STANDARD") 2.dp else 1.dp, if (plan.tier == "STANDARD") BrandYellow else MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(plan.name, style = MaterialTheme.typography.titleLarge)
                            StatusPill(status = plan.tier)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("${formatCurrency(plan.monthlyPrice)}/mo • ${formatCurrency(plan.yearlyPrice)}/yr", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Up to ${plan.maxProducts} items • ${plan.maxStaff} staff • ${plan.maxTables} tables",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        plan.features.forEach { feat ->
                            Text("• $feat", style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onRequestSubscription(plan, "MONTHLY") },
                                colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = BrandBlack),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) { Text("Monthly") }
                            OutlinedButton(
                                onClick = { onRequestSubscription(plan, "YEARLY") },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) { Text("Yearly") }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsTab(
    strings: AppStrings,
    business: Business,
    themeMode: AppThemeMode,
    isSuperAdmin: Boolean,
    onSetLanguage: (String) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSubmitSupport: (String, String) -> Unit,
    onOpenSuperAdmin: () -> Unit,
    onSignOut: () -> Unit
) {
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.language, style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !strings.isMarathi, onClick = { onSetLanguage("en") }, label = { Text("English") })
                        FilterChip(selected = strings.isMarathi, onClick = { onSetLanguage("mr") }, label = { Text("मराठी (Marathi)") })
                    }
                    Text(strings.theme, style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(selected = themeMode == mode, onClick = { onSetThemeMode(mode) }, label = { Text(mode.label) })
                        }
                    }
                }
            }
        }

        if (isSuperAdmin) {
            item {
                Button(
                    onClick = onOpenSuperAdmin,
                    colors = ButtonDefaults.buttonColors(containerColor = BrandBlack, contentColor = BrandYellow),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) {
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.superAdminPanel, fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = BrandYellow)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.support, style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(subject, { subject = it }, label = { Text("Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(message, { message = it }, label = { Text("How can we help ${business.name}?") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            if (subject.trim().length >= 3 && message.trim().length >= 5) {
                                onSubmitSupport(subject, message)
                                subject = ""; message = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = BrandBlack),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Send Support Request", fontWeight = FontWeight.Bold) }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("settings_sign_out_button")
            ) {
                Icon(Icons.Filled.Logout, contentDescription = null, tint = StatusDanger)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.signOut, color = StatusDanger)
            }
        }
    }
}
