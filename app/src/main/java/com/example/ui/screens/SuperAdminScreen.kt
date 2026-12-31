package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.AuditLog
import com.example.model.Business
import com.example.model.BusinessCategory
import com.example.model.PlatformSetting
import com.example.model.Subscription
import com.example.model.SubscriptionPlan
import com.example.model.SupportRequest
import com.example.model.formatCurrency
import com.example.ui.components.KpiCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.BrandBlack
import com.example.ui.theme.BrandYellow
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.viewmodel.AdminOverviewStats

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SuperAdminScreen(
    stats: AdminOverviewStats,
    businesses: List<Business>,
    subscriptions: List<Subscription>,
    plans: List<SubscriptionPlan>,
    categories: List<BusinessCategory>,
    platformSettings: PlatformSetting?,
    supportRequests: List<SupportRequest>,
    auditLogs: List<AuditLog>,
    onBack: () -> Unit,
    onApproveBusiness: (Business) -> Unit,
    onUpdateBusinessStatus: (Business, String, Boolean, String) -> Unit,
    onUpsertPlan: (String?, String, String, Double, Double, Long, Long, Long, Long, Long, List<String>, Boolean) -> Unit,
    onSetSubscriptionStatus: (Subscription, String) -> Unit,
    onAddCategory: (String, String, String, Long) -> Unit,
    onSavePlatformSettings: (String, String, String, Long, Long, Boolean) -> Unit,
    onReplySupport: (SupportRequest, String, String) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Overview", "Businesses", "Plans", "Settings & Logs")

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = BrandBlack, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("SUPER ADMIN PANEL", style = MaterialTheme.typography.titleLarge, color = BrandYellow)
                    Text("NextGen Smart QR Platform Control", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f))
                }
            }
        }

        ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
            tabs.forEachIndexed { i, title ->
                Tab(selected = selectedTab == i, onClick = { selectedTab = i }, text = { Text(title) })
            }
        }

        when (selectedTab) {
            0 -> AdminOverviewTab(stats)
            1 -> AdminBusinessesTab(businesses, onApproveBusiness, onUpdateBusinessStatus)
            2 -> AdminPlansTab(plans, subscriptions, onUpsertPlan, onSetSubscriptionStatus)
            3 -> AdminSettingsAndLogsTab(categories, platformSettings, supportRequests, auditLogs, onAddCategory, onSavePlatformSettings, onReplySupport)
        }
    }
}

@Composable
private fun AdminOverviewTab(stats: AdminOverviewStats) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Total Businesses", stats.totalBusinesses.toString(), Icons.Filled.Business, StatusInfo, modifier = Modifier.weight(1f))
                KpiCard("Active Businesses", stats.activeBusinesses.toString(), Icons.Filled.CheckCircle, StatusSuccess, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Pending Approvals", stats.pendingApprovals.toString(), Icons.Filled.HourglassTop, StatusWarning, modifier = Modifier.weight(1f))
                KpiCard("Rejected / Suspended", "${stats.rejectedBusinesses} / ${stats.suspendedBusinesses}", Icons.Filled.Block, StatusDanger, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Total Orders", stats.totalOrders.toString(), Icons.Filled.ReceiptLong, BrandYellow, modifier = Modifier.weight(1f))
                KpiCard("Platform Revenue", formatCurrency(stats.totalRevenue), Icons.Filled.Payments, StatusSuccess, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Active Subs", stats.activeSubscriptions.toString(), Icons.Filled.WorkspacePremium, StatusInfo, modifier = Modifier.weight(1f))
                KpiCard("Expiring (7d)", stats.expiringSubscriptions.toString(), Icons.Filled.HourglassTop, StatusWarning, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun AdminBusinessesTab(
    businesses: List<Business>,
    onApprove: (Business) -> Unit,
    onUpdateStatus: (Business, String, Boolean, String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var reasonTarget by remember { mutableStateOf<Pair<Business, String>?>(null) }
    var reasonText by remember { mutableStateOf("") }

    val filtered = remember(businesses, query, statusFilter) {
        businesses.filter { b ->
            val q = query.trim().lowercase()
            val matchQ = q.isEmpty() || b.name.lowercase().contains(q) || b.businessCode.lowercase().contains(q) || b.city.lowercase().contains(q)
            val matchS = statusFilter == "ALL" || b.status == statusFilter
            matchQ && matchS
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search business name, ID, or city") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        )
        LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ALL", "PENDING", "APPROVED", "SUSPENDED").forEach { s ->
                        FilterChip(selected = statusFilter == s, onClick = { statusFilter = s }, label = { Text(s) })
                    }
                }
            }
            items(filtered, key = { it.id }) { biz ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(biz.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${biz.category} • ${biz.city} • ${biz.businessCode.ifBlank { "No ID yet" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(status = biz.status)
                        }
                        Text("Owner: ${biz.ownerName} • ${biz.mobile} • ${biz.email}", style = MaterialTheme.typography.bodySmall)
                        if (biz.verificationDocRef.isNotBlank()) {
                            Text("Verification Ref: ${biz.verificationDocRef}", style = MaterialTheme.typography.labelSmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            if (biz.status != "APPROVED") {
                                Button(
                                    onClick = { onApprove(biz) },
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = BrandBlack),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Approve", fontWeight = FontWeight.Bold) }
                            } else {
                                OutlinedButton(
                                    onClick = { reasonTarget = biz to "SUSPENDED"; reasonText = "" },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Suspend", color = StatusDanger) }
                            }
                            if (biz.status == "PENDING" || biz.status == "UNDER_REVIEW") {
                                OutlinedButton(
                                    onClick = { reasonTarget = biz to "REJECTED"; reasonText = "" },
                                    modifier = Modifier.height(48.dp)
                                ) { Text("Reject", color = StatusDanger) }
                            }
                        }
                    }
                }
            }
        }
    }

    reasonTarget?.let { (biz, targetStatus) ->
        AlertDialog(
            onDismissRequest = { reasonTarget = null },
            title = { Text("$targetStatus ${biz.name}?") },
            text = {
                OutlinedTextField(reasonText, { reasonText = it }, label = { Text("Reason *") }, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateStatus(biz, targetStatus, false, reasonText.ifBlank { "Action taken by Super Admin" })
                        reasonTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDanger)
                ) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { reasonTarget = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminPlansTab(
    plans: List<SubscriptionPlan>,
    subscriptions: List<Subscription>,
    onUpsertPlan: (String?, String, String, Double, Double, Long, Long, Long, Long, Long, List<String>, Boolean) -> Unit,
    onSetSubscriptionStatus: (Subscription, String) -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Button(
                onClick = { showCreate = true },
                colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = BrandBlack),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Create Subscription Plan", fontWeight = FontWeight.Bold)
            }
        }
        items(plans, key = { it.id }) { p ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(p.name, style = MaterialTheme.typography.titleMedium)
                        StatusPill(status = p.tier)
                    }
                    Text("${formatCurrency(p.monthlyPrice)}/mo • ${formatCurrency(p.yearlyPrice)}/yr • ${p.validityDays}d validity", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item { Text("Tenant Subscriptions (${subscriptions.size})", style = MaterialTheme.typography.titleMedium) }
        items(subscriptions, key = { it.id }) { sub ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${sub.planName} (${sub.billingCycle})", style = MaterialTheme.typography.titleSmall)
                        StatusPill(status = sub.status)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSetSubscriptionStatus(sub, "ACTIVE") },
                            colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = BrandBlack),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Activate") }
                        OutlinedButton(
                            onClick = { onSetSubscriptionStatus(sub, "EXPIRED") },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Expire") }
                    }
                }
            }
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("Standard Plan") }
        var tier by remember { mutableStateOf("STANDARD") }
        var monthly by remember { mutableStateOf("499") }
        var yearly by remember { mutableStateOf("4999") }
        var features by remember { mutableStateOf("QR Ordering, Advanced Reports, Staff Accounts, Custom Branding") }

        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("New Subscription Plan") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Plan Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("BASIC", "STANDARD", "PREMIUM").forEach { t ->
                            FilterChip(selected = tier == t, onClick = { tier = t }, label = { Text(t) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(monthly, { monthly = it }, label = { Text("Monthly ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(yearly, { yearly = it }, label = { Text("Yearly ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(features, { features = it }, label = { Text("Features (comma separated)") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpsertPlan(
                            null, name, tier,
                            monthly.toDoubleOrNull() ?: 0.0,
                            yearly.toDoubleOrNull() ?: 0.0,
                            30L, 14L, 250L, 10L, 40L,
                            features.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                            true
                        )
                        showCreate = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = BrandBlack)
                ) { Text("Create Plan") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun AdminSettingsAndLogsTab(
    categories: List<BusinessCategory>,
    platformSettings: PlatformSetting?,
    supportRequests: List<SupportRequest>,
    auditLogs: List<AuditLog>,
    onAddCategory: (String, String, String, Long) -> Unit,
    onSavePlatformSettings: (String, String, String, Long, Long, Boolean) -> Unit,
    onReplySupport: (SupportRequest, String, String) -> Unit
) {
    var platformName by remember(platformSettings) { mutableStateOf(platformSettings?.platformName ?: "NEXTGEN SMART QR") }
    var supportEmail by remember(platformSettings) { mutableStateOf(platformSettings?.supportEmail ?: "support@nextgensmartqr.com") }
    var supportPhone by remember(platformSettings) { mutableStateOf(platformSettings?.supportPhone ?: "+91 98000 00000") }
    var reminderDays by remember(platformSettings) { mutableStateOf((platformSettings?.renewalReminderDays ?: 7L).toString()) }
    var pushEnabled by remember(platformSettings) { mutableStateOf(platformSettings?.pushNotificationsEnabled ?: true) }
    var catName by remember { mutableStateOf("") }
    var catNameMr by remember { mutableStateOf("") }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Platform Settings", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(platformName, { platformName = it }, label = { Text("Platform Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(supportEmail, { supportEmail = it }, label = { Text("Support Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(supportPhone, { supportPhone = it }, label = { Text("Support Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(reminderDays, { reminderDays = it }, label = { Text("Renewal Reminder (days before expiry)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Push Notifications Enabled")
                        Switch(checked = pushEnabled, onCheckedChange = { pushEnabled = it })
                    }
                    Button(
                        onClick = {
                            onSavePlatformSettings(platformName, supportEmail, supportPhone, reminderDays.toLongOrNull() ?: 7L, 14L, pushEnabled)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = BrandBlack),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Save Platform Settings", fontWeight = FontWeight.Bold) }
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Business Categories (${categories.size})", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(catName, { catName = it }, label = { Text("Name (EN)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(catNameMr, { catNameMr = it }, label = { Text("मराठी") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedButton(
                        onClick = {
                            if (catName.isNotBlank()) {
                                onAddCategory(catName, catNameMr, catName.uppercase().replace(" ", "_"), categories.size.toLong())
                                catName = ""; catNameMr = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Add Category") }
                }
            }
        }
        item { Text("Support Requests (${supportRequests.size})", style = MaterialTheme.typography.titleMedium) }
        items(supportRequests, key = { it.id }) { req ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(req.subject, style = MaterialTheme.typography.titleSmall)
                        StatusPill(status = req.status)
                    }
                    Text(req.message, style = MaterialTheme.typography.bodySmall)
                    if (req.status != "RESOLVED") {
                        TextButton(onClick = { onReplySupport(req, "RESOLVED", "Resolved by Super Admin.") }) {
                            Text("Mark Resolved")
                        }
                    }
                }
            }
        }
        item { Text("Audit Logs (${auditLogs.size})", style = MaterialTheme.typography.titleMedium) }
        items(auditLogs.take(25), key = { it.id }) { log ->
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(log.action, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Text("${log.details} • ${log.actorEmail}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
