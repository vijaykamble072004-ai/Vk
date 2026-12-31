package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.BusinessPublic
import com.example.model.CartLine
import com.example.model.Order
import com.example.model.Product
import com.example.model.formatCurrency
import com.example.ui.components.StatusPill
import com.example.ui.components.VegDotIndicator
import com.example.ui.theme.BrandBlack
import com.example.ui.theme.BrandYellow
import com.example.util.AppStrings
import com.example.util.QrCodeGenerator

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomerPreviewScreen(
    strings: AppStrings,
    businessPublic: BusinessPublic?,
    tableId: String?,
    tableLabel: String,
    products: List<Product>,
    cart: List<CartLine>,
    myOrders: List<Order>,
    onBack: () -> Unit,
    onAddToCart: (Product) -> Unit,
    onDecrementCart: (CartLine) -> Unit,
    onPlaceOrder: (customerName: String, paymentMethod: String, notes: String, onDone: (String) -> Unit) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedCat by remember { mutableStateOf("ALL") }
    var showCheckoutDialog by remember { mutableStateOf(false) }
    var showUpiQr by remember { mutableStateOf<String?>(null) }
    var customerName by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf("UPI") }

    val availableProducts = remember(products) { products.filter { it.available } }
    val cats = remember(availableProducts) { availableProducts.map { it.categoryName }.distinct() }
    val filtered = remember(availableProducts, selectedCat) {
        if (selectedCat == "ALL") availableProducts else availableProducts.filter { it.categoryName == selectedCat }
    }

    val taxPercent = businessPublic?.taxPercent ?: 5.0
    val subtotal = cart.sumOf { it.product.price * it.qty }
    val taxAmount = subtotal * (taxPercent / 100.0)
    val total = subtotal + taxAmount
    val totalItems = cart.sumOf { it.qty }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(color = BrandBlack, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("preview_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            businessPublic?.name ?: "Customer QR Menu (Approval Required)",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            "$tableLabel • Live QR Ordering Preview",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandYellow
                        )
                    }
                }
            }

            if (businessPublic == null) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Public Menu Not Active Yet", style = MaterialTheme.typography.titleLarge)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "This business must be APPROVED by Super Admin before public QR ordering activates.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                return@Column
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(selected = selectedCat == "ALL", onClick = { selectedCat = "ALL" }, label = { Text("All") })
                }
                items(cats) { c ->
                    FilterChip(selected = selectedCat == c, onClick = { selectedCat = c }, label = { Text(c) })
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (myOrders.isNotEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                            border = BorderStroke(1.dp, BrandYellow)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Live Order Tracking", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                myOrders.take(2).forEach { o ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("${o.orderNumber} • ${formatCurrency(o.totalAmount)}", style = MaterialTheme.typography.bodySmall)
                                        StatusPill(status = o.status)
                                    }
                                }
                            }
                        }
                    }
                }

                items(filtered, key = { it.id }) { product ->
                    val cartLine = cart.firstOrNull { it.product.id == product.id }
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    VegDotIndicator(product.vegType)
                                    if (product.vegType != "GENERAL") Spacer(modifier = Modifier.width(6.dp))
                                    Text(product.name, style = MaterialTheme.typography.titleMedium)
                                }
                                if (product.description.isNotBlank()) {
                                    Text(product.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(formatCurrency(product.price), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            if (cartLine == null) {
                                Button(
                                    onClick = { onAddToCart(product) },
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = BrandBlack),
                                    modifier = Modifier.height(48.dp)
                                ) { Text("Add", fontWeight = FontWeight.Bold) }
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { onDecrementCart(cartLine) }) {
                                        Icon(Icons.Filled.Remove, contentDescription = "Decrease quantity")
                                    }
                                    Text("${cartLine.qty}", style = MaterialTheme.typography.titleMedium)
                                    IconButton(onClick = { onAddToCart(product) }) {
                                        Icon(Icons.Filled.Add, contentDescription = "Increase quantity")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (totalItems > 0) {
            Surface(
                onClick = { showCheckoutDialog = true },
                color = BrandYellow,
                shape = RoundedCornerShape(18.dp),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(16.dp)
                    .height(60.dp)
                    .testTag("preview_view_cart_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.ShoppingCart, contentDescription = null, tint = BrandBlack)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("$totalItems items", style = MaterialTheme.typography.titleMedium, color = BrandBlack, fontWeight = FontWeight.Bold)
                    }
                    Text("${formatCurrency(total)} • ${strings.checkout} →", style = MaterialTheme.typography.titleMedium, color = BrandBlack, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showCheckoutDialog && businessPublic != null) {
        AlertDialog(
            onDismissRequest = { showCheckoutDialog = false },
            title = { Text("Confirm QR Order") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    cart.forEach {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${it.qty}× ${it.product.name}", style = MaterialTheme.typography.bodySmall)
                            Text(formatCurrency(it.product.price * it.qty), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Subtotal", style = MaterialTheme.typography.bodySmall)
                        Text(formatCurrency(subtotal), style = MaterialTheme.typography.labelSmall)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Tax (${taxPercent}%)", style = MaterialTheme.typography.bodySmall)
                        Text(formatCurrency(taxAmount), style = MaterialTheme.typography.labelSmall)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Final Payable", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(formatCurrency(total), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(customerName, { customerName = it }, label = { Text("Your Name (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(notes, { notes = it }, label = { Text("Special Instructions") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("UPI", "CASH").forEach { m ->
                            FilterChip(selected = paymentMethod == m, onClick = { paymentMethod = m }, label = { Text(m) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val method = paymentMethod
                        val payable = total
                        onPlaceOrder(customerName, method, notes) { orderNum ->
                            showCheckoutDialog = false
                            if (method == "UPI" && businessPublic.upiId.isNotBlank()) {
                                showUpiQr = QrCodeGenerator.buildUpiPaymentUri(businessPublic.upiId, businessPublic.name, payable, orderNum)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = BrandBlack)
                ) { Text(strings.placeOrder, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showCheckoutDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    showUpiQr?.let { upiUri ->
        val bmp = remember(upiUri) { QrCodeGenerator.renderQrBitmap(upiUri, 520, "₹") }
        AlertDialog(
            onDismissRequest = { showUpiQr = null },
            title = { Text("Scan to Pay via UPI") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Box(Modifier.size(210.dp).clip(RoundedCornerShape(14.dp)).background(Color.White).padding(8.dp)) {
                        Image(bitmap = bmp.asImageBitmap(), contentDescription = "UPI Payment QR", modifier = Modifier.fillMaxSize())
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Payment remains PENDING until verified by backend webhook.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { showUpiQr = null }) { Text("Done") } }
        )
    }
}
