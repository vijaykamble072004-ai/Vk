package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TableRestaurant
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.Business
import com.example.model.QrCodeRecord
import com.example.ui.components.EmptyOrdersState
import com.example.ui.components.StatusPill
import com.example.ui.theme.BrandBlack
import com.example.ui.theme.BrandYellow
import com.example.util.AppStrings
import com.example.util.QrCodeGenerator

@Composable
fun QrTablesScreen(
    strings: AppStrings,
    business: Business,
    qrCodes: List<QrCodeRecord>,
    onCreateTableQr: (label: String, seats: Long) -> Unit,
    onCreateShopQr: () -> Unit,
    onRegenerateToken: (QrCodeRecord) -> Unit,
    onOpenCustomerPreview: (tableId: String?, tableLabel: String) -> Unit
) {
    val context = LocalContext.current
    var showAddTableDialog by remember { mutableStateOf(false) }
    var tableLabel by remember { mutableStateOf("") }
    var seatsText by remember { mutableStateOf("4") }

    val initials = remember(business.name) {
        business.name.split(" ").filter { it.isNotBlank() }.take(2)
            .joinToString("") { it.first().toString() }.ifBlank { "NG" }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(strings.navQr, style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Unique secure URLs with business emblem overlay. No private DB credentials inside QR payloads.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { showAddTableDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = BrandBlack),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(50.dp).testTag("add_table_qr_button")
                ) {
                    Icon(Icons.Filled.TableRestaurant, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Table QR", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onCreateShopQr,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(50.dp).testTag("add_shop_qr_button")
                ) {
                    Icon(Icons.Filled.Storefront, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Shop QR")
                }
            }
        }

        if (qrCodes.isEmpty()) {
            item {
                EmptyOrdersState(
                    title = "No QR codes generated yet",
                    subtitle = "Create table-specific QR codes for restaurants or a general Shop QR for retail and grocery stores.",
                    actionLabel = "Generate Shop QR",
                    onAction = onCreateShopQr
                )
            }
        } else {
            items(qrCodes, key = { it.id }) { qr ->
                val bitmap = remember(qr.publicUrl, initials) {
                    QrCodeGenerator.renderQrBitmap(qr.publicUrl, sizePx = 560, badgeText = initials)
                }
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(qr.tableLabel, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "${qr.type} • Token ${qr.token.take(8)}…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(status = if (qr.active) "ACTIVE" else "SUSPENDED")
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Box(
                            modifier = Modifier
                                .size(220.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White)
                                .padding(10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = stringResource(R.string.cd_qr_code),
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = qr.publicUrl,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { QrCodeGenerator.shareQrPng(context, qr, business.name) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("PNG")
                            }
                            OutlinedButton(
                                onClick = { QrCodeGenerator.exportAndShareQrPdf(context, qr, business.name) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("PDF")
                            }
                            OutlinedButton(
                                onClick = { QrCodeGenerator.printQrPdf(context, qr, business.name) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Print")
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onOpenCustomerPreview(qr.tableId.ifBlank { null }, qr.tableLabel) },
                                colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = BrandBlack),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Simulate Scan", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { onRegenerateToken(qr) },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = strings.regenerate, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.regenerate)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showAddTableDialog) {
        AlertDialog(
            onDismissRequest = { showAddTableDialog = false },
            title = { Text("Create Table & QR Code") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = tableLabel,
                        onValueChange = { tableLabel = it },
                        label = { Text("Table Label (e.g., Table 01, Rooftop 3)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = seatsText,
                        onValueChange = { seatsText = it },
                        label = { Text("Seating Capacity") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (tableLabel.isNotBlank()) {
                            onCreateTableQr(tableLabel.trim(), (seatsText.toLongOrNull() ?: 4L).coerceIn(1, 50))
                            tableLabel = ""
                            showAddTableDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = BrandBlack)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Generate")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddTableDialog = false }) { Text("Cancel") }
            }
        )
    }
}
