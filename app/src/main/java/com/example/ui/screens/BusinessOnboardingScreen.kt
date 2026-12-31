package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.Business
import com.example.model.BusinessCategory
import com.example.ui.components.BrandMarkBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.BrandBlack
import com.example.ui.theme.BrandYellow
import com.example.ui.theme.StatusWarning
import com.example.util.AppStrings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BusinessOnboardingScreen(
    strings: AppStrings,
    userEmail: String,
    userName: String,
    categories: List<BusinessCategory>,
    existingBusinesses: List<Business>,
    isSuperAdmin: Boolean,
    onOpenSuperAdmin: () -> Unit,
    onSignOut: () -> Unit,
    onSubmitRegistration: (
        name: String,
        ownerName: String,
        mobile: String,
        email: String,
        category: String,
        address: String,
        city: String,
        pinCode: String,
        description: String,
        verificationDocRef: String,
        logoUrl: String
    ) -> Unit
) {
    val defaultCats = listOf("Restaurant", "Hotel", "Cafe", "Bakery", "Grocery", "Retail Shop")
    val availableCats = categories.map { it.name }.ifEmpty { defaultCats }

    var name by remember { mutableStateOf("") }
    var ownerName by remember { mutableStateOf(userName) }
    var mobile by remember { mutableStateOf("") }
    var email by remember { mutableStateOf(userEmail) }
    var selectedCategory by remember { mutableStateOf(availableCats.first()) }
    var address by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var pinCode by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var verificationDocRef by remember { mutableStateOf("") }
    var pickedLogoUri by remember { mutableStateOf("") }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pickedLogoUri = uri.toString()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandMarkBadge(sizeDp = 44)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(strings.registerBusiness, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        userEmail.ifBlank { "Verified Account" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            OutlinedButton(onClick = onSignOut, modifier = Modifier.height(48.dp)) {
                Text(strings.signOut)
            }
        }

        if (isSuperAdmin) {
            Card(
                onClick = onOpenSuperAdmin,
                colors = CardDefaults.cardColors(containerColor = BrandBlack),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_open_super_admin")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = strings.superAdminPanel, tint = BrandYellow)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            strings.superAdminPanel,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = BrandYellow
                        )
                        Text(
                            "Approve businesses, configure plans & monitor platform operations.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BrandYellow.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }

        existingBusinesses.forEach { biz ->
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(biz.name, style = MaterialTheme.typography.titleMedium)
                        StatusPill(status = biz.status)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "${biz.category} • ${biz.city}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (biz.status == "APPROVED") Icons.Filled.CheckCircle else Icons.Filled.HourglassTop,
                            contentDescription = null,
                            tint = StatusWarning,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = biz.statusReason.ifBlank { "PENDING → UNDER REVIEW → APPROVED / REJECTED" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Storefront, contentDescription = null, tint = BrandYellow)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Business Details", style = MaterialTheme.typography.titleLarge)
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Business Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("reg_business_name")
                )
                OutlinedTextField(
                    value = ownerName,
                    onValueChange = { ownerName = it },
                    label = { Text("Owner Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("reg_owner_name")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = mobile,
                        onValueChange = { mobile = it },
                        label = { Text("Mobile *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.weight(1f).testTag("reg_mobile")
                    )
                    OutlinedTextField(
                        value = pinCode,
                        onValueChange = { pinCode = it },
                        label = { Text("PIN Code *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.75f).testTag("reg_pin")
                    )
                }
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email Address *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth().testTag("reg_email")
                )

                Text("Business Category *", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableCats.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Street Address *") },
                    modifier = Modifier.fillMaxWidth().testTag("reg_address")
                )
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    label = { Text("City *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("reg_city")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Business Description") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("reg_description")
                )
                OutlinedTextField(
                    value = verificationDocRef,
                    onValueChange = { verificationDocRef = it },
                    label = { Text("FSSAI / GST / Shop Act Ref (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (pickedLogoUri.isBlank()) "Select Business Logo" else "Change Logo")
                    }
                    if (pickedLogoUri.isNotBlank()) {
                        AsyncImage(
                            model = pickedLogoUri,
                            contentDescription = "Selected business logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))
                        )
                    }
                }

                Button(
                    onClick = {
                        onSubmitRegistration(
                            name, ownerName, mobile, email, selectedCategory,
                            address, city, pinCode, description, verificationDocRef, ""
                        )
                    },
                    enabled = name.trim().length >= 2 && ownerName.trim().length >= 2 &&
                        mobile.trim().length >= 7 && address.trim().length >= 4 && city.trim().length >= 2 &&
                        pinCode.trim().length >= 4,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandYellow,
                        contentColor = BrandBlack
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("submit_business_registration")
                ) {
                    Text("Submit for Verification", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}
