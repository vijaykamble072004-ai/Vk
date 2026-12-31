package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.Product
import com.example.model.ProductCategory
import com.example.model.VegType
import com.example.model.formatCurrency
import com.example.ui.components.EmptyOrdersState
import com.example.ui.components.VegDotIndicator
import com.example.ui.theme.BrandBlack
import com.example.ui.theme.BrandYellow
import com.example.ui.theme.StatusDanger
import com.example.util.AppStrings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CatalogScreen(
    strings: AppStrings,
    businessCategory: String,
    products: List<Product>,
    categories: List<ProductCategory>,
    onAddCategory: (name: String, sortOrder: Long) -> Unit,
    onSaveProduct: (
        existingId: String?,
        categoryName: String,
        name: String,
        description: String,
        price: Double,
        vegType: String,
        sku: String,
        unit: String,
        stockQty: Long,
        variants: List<String>,
        addOns: List<String>,
        imageUrl: String,
        available: Boolean
    ) -> Unit,
    onToggleAvailability: (String, Boolean) -> Unit,
    onDeleteProduct: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var showProductDialog by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var newCategoryName by remember { mutableStateOf("") }

    val allCategoryNames = remember(categories, products) {
        (categories.map { it.name } + products.map { it.categoryName })
            .filter { it.isNotBlank() }
            .distinct()
    }

    val filtered = remember(products, searchQuery, selectedCategory) {
        products.filter { p ->
            val q = searchQuery.trim().lowercase()
            val matchQuery = q.isEmpty() ||
                p.name.lowercase().contains(q) ||
                p.sku.lowercase().contains(q) ||
                p.categoryName.lowercase().contains(q)
            val matchCat = selectedCategory == "ALL" || p.categoryName == selectedCategory
            matchQuery && matchCat
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(strings.navCatalog, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${products.size} items • $businessCategory",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = { showCategoryDialog = true },
                    modifier = Modifier.height(48.dp).testTag("add_category_button")
                ) {
                    Icon(Icons.Filled.Category, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Category")
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.searchProducts) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("catalog_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedCategory == "ALL",
                        onClick = { selectedCategory = "ALL" },
                        label = { Text("All (${products.size})") }
                    )
                }
                items(allCategoryNames) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                EmptyOrdersState(
                    title = "Your catalog is empty",
                    subtitle = "Add food items, beverages, bakery goods, or retail products with variants, SKU, and pricing.",
                    actionLabel = strings.addProduct,
                    onAction = {
                        editingProduct = null
                        showProductDialog = true
                    }
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { product ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        VegDotIndicator(product.vegType)
                                        if (product.vegType != "GENERAL") Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(product.name, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "${product.categoryName} • ${product.unit}" +
                                                    if (product.sku.isNotBlank()) " • SKU: ${product.sku}" else "",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        formatCurrency(product.price),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                if (product.description.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        product.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                if (product.variants.isNotEmpty() || product.addOns.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        buildString {
                                            if (product.variants.isNotEmpty()) append("Variants: ${product.variants.joinToString(", ")}")
                                            if (product.variants.isNotEmpty() && product.addOns.isNotEmpty()) append(" • ")
                                            if (product.addOns.isNotEmpty()) append("Add-ons: ${product.addOns.joinToString(", ")}")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Switch(
                                            checked = product.available,
                                            onCheckedChange = { onToggleAvailability(product.id, it) }
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            if (product.available) "In Stock (${product.stockQty})" else "Unavailable",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    Row {
                                        IconButton(onClick = {
                                            editingProduct = product
                                            showProductDialog = true
                                        }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit ${product.name}")
                                        }
                                        IconButton(onClick = { onDeleteProduct(product.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete ${product.name}", tint = StatusDanger)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingProduct = null
                showProductDialog = true
            },
            containerColor = BrandYellow,
            contentColor = BrandBlack,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_product_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = strings.addProduct)
        }
    }

    if (showCategoryDialog) {
        AlertDialog(
            onDismissRequest = { showCategoryDialog = false },
            title = { Text("Add Product Category") },
            text = {
                OutlinedTextField(
                    value = newCategoryName,
                    onValueChange = { newCategoryName = it },
                    label = { Text("Category Name (e.g., Starters, Dairy)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newCategoryName.isNotBlank()) {
                            onAddCategory(newCategoryName.trim(), categories.size.toLong())
                            newCategoryName = ""
                            showCategoryDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = BrandBlack)
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showCategoryDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showProductDialog) {
        ProductEditorDialog(
            existing = editingProduct,
            categories = allCategoryNames.ifEmpty { listOf("Popular", "Main Course", "Beverages", "Groceries") },
            onDismiss = { showProductDialog = false },
            onSave = { cat, name, desc, price, veg, sku, unit, stock, variants, addOns, available ->
                onSaveProduct(
                    editingProduct?.id, cat, name, desc, price, veg, sku, unit,
                    stock, variants, addOns, editingProduct?.imageUrl.orEmpty(), available
                )
                showProductDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductEditorDialog(
    existing: Product?,
    categories: List<String>,
    onDismiss: () -> Unit,
    onSave: (
        categoryName: String,
        name: String,
        description: String,
        price: Double,
        vegType: String,
        sku: String,
        unit: String,
        stockQty: Long,
        variants: List<String>,
        addOns: List<String>,
        available: Boolean
    ) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var category by remember { mutableStateOf(existing?.categoryName ?: categories.first()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var priceText by remember { mutableStateOf(existing?.price?.toString().orEmpty()) }
    var vegType by remember { mutableStateOf(existing?.vegType ?: "VEG") }
    var sku by remember { mutableStateOf(existing?.sku.orEmpty()) }
    var unit by remember { mutableStateOf(existing?.unit ?: "plate") }
    var stockText by remember { mutableStateOf((existing?.stockQty ?: 50L).toString()) }
    var variantsText by remember { mutableStateOf(existing?.variants?.joinToString(", ").orEmpty()) }
    var addOnsText by remember { mutableStateOf(existing?.addOns?.joinToString(", ").orEmpty()) }
    var available by remember { mutableStateOf(existing?.available ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Menu / Product Item" else "Edit Item") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(name, { name = it }, label = { Text("Item Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(category, { category = it }, label = { Text("Category *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        priceText, { priceText = it }, label = { Text("Price *") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(unit, { unit = it }, label = { Text("Unit") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(sku, { sku = it }, label = { Text("SKU / Code") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(
                        stockText, { stockText = it }, label = { Text("Stock Qty") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Classification", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VegType.entries.forEach { vt ->
                        FilterChip(
                            selected = vegType == vt.name,
                            onClick = { vegType = vt.name },
                            label = { Text(vt.label) }
                        )
                    }
                }
                OutlinedTextField(description, { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(variantsText, { variantsText = it }, label = { Text("Variants / Sizes (comma separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(addOnsText, { addOnsText = it }, label = { Text("Add-ons (comma separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = available, onCheckedChange = { available = it })
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Available for ordering")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val price = priceText.toDoubleOrNull() ?: 0.0
                    val stock = stockText.toLongOrNull() ?: 0L
                    onSave(
                        category, name, description, price, vegType, sku, unit, stock,
                        variantsText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                        addOnsText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                        available
                    )
                },
                enabled = name.isNotBlank() && (priceText.toDoubleOrNull() ?: -1.0) >= 0.0,
                colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = BrandBlack)
            ) { Text("Save Item", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
