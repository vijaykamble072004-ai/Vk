package com.example.data

import com.example.model.Business
import com.example.model.BusinessCategory
import com.example.model.BusinessPublic
import com.example.model.BusinessSetting
import com.example.model.BusinessUser
import com.example.model.NotificationRecord
import com.example.model.Order
import com.example.model.OrderItem
import com.example.model.PaymentRecord
import com.example.model.Product
import com.example.model.ProductCategory
import com.example.model.QrCodeRecord
import com.example.model.RestaurantTable
import com.example.model.Subscription
import com.example.model.SubscriptionPlan
import com.example.util.OperationType
import com.example.util.QrCodeGenerator
import com.example.util.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class NextGenRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Please sign in with Google first.")

    private fun requireEmail(): String =
        auth.currentUser?.email.orEmpty()

    private fun <T> Flow<T>.logAndRethrow(op: OperationType, path: String, expectedUid: String): Flow<T> =
        catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val toLog = fsError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // ---------- Global Catalog Metadata ----------

    fun observeBusinessCategories(): Flow<List<BusinessCategory>> =
        db.collection("business_categories")
            .snapshots()
            .map { snap ->
                snap.toObjects(BusinessCategory::class.java, estimate)
                    .filter { it.active }
                    .sortedBy { it.sortOrder }
            }

    fun observeSubscriptionPlans(): Flow<List<SubscriptionPlan>> =
        db.collection("subscription_plans")
            .snapshots()
            .map { snap ->
                snap.toObjects(SubscriptionPlan::class.java, estimate)
                    .filter { it.active }
                    .sortedBy { it.monthlyPrice }
            }

    fun checkIsSuperAdmin(uid: String): Flow<Boolean> =
        db.collection("platform_admins").document(uid)
            .snapshots()
            .map { snap ->
                val user = auth.currentUser
                val bootstrapped = user?.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) &&
                    user?.isEmailVerified == true
                bootstrapped || (snap.exists() && snap.getBoolean("active") == true)
            }
            .catch { emit(
                auth.currentUser?.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) &&
                    auth.currentUser?.isEmailVerified == true
            ) }

    // ---------- Tenant Business Records ----------

    fun observeUserBusinesses(uid: String): Flow<List<Business>> =
        db.collection("businesses")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Business::class.java, estimate)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logAndRethrow(OperationType.LIST, "businesses", uid)

    fun observeBusinessPublic(businessId: String): Flow<BusinessPublic?> =
        db.collection("businesses_public").document(businessId)
            .snapshots()
            .map { snap -> snap.toObject(BusinessPublic::class.java, estimate) }

    fun observeProductsForMember(uid: String, businessId: String): Flow<List<Product>> =
        db.collection("products")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Product::class.java, estimate)
                    .filter { it.businessId == businessId }
                    .sortedBy { it.name.lowercase() }
            }
            .logAndRethrow(OperationType.LIST, "products", uid)

    fun observePublicProducts(businessId: String): Flow<List<Product>> =
        db.collection("products")
            .whereEqualTo("businessId", businessId)
            .whereEqualTo("available", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(Product::class.java, estimate)
                    .sortedBy { it.name.lowercase() }
            }

    fun observeProductCategories(uid: String, businessId: String): Flow<List<ProductCategory>> =
        db.collection("product_categories")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ProductCategory::class.java, estimate)
                    .filter { it.businessId == businessId }
                    .sortedBy { it.sortOrder }
            }
            .logAndRethrow(OperationType.LIST, "product_categories", uid)

    fun observeTables(uid: String, businessId: String): Flow<List<RestaurantTable>> =
        db.collection("tables")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(RestaurantTable::class.java, estimate)
                    .filter { it.businessId == businessId }
                    .sortedBy { it.label }
            }
            .logAndRethrow(OperationType.LIST, "tables", uid)

    fun observeQrCodes(uid: String, businessId: String): Flow<List<QrCodeRecord>> =
        db.collection("qr_codes")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(QrCodeRecord::class.java, estimate)
                    .filter { it.businessId == businessId }
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logAndRethrow(OperationType.LIST, "qr_codes", uid)

    fun observeOrders(uid: String, businessId: String): Flow<List<Order>> =
        db.collection("orders")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Order::class.java, estimate)
                    .filter { it.businessId == businessId }
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logAndRethrow(OperationType.LIST, "orders", uid)

    fun observeMyOrders(uid: String, businessId: String): Flow<List<Order>> =
        db.collection("orders")
            .whereEqualTo("placedByUid", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Order::class.java, estimate)
                    .filter { it.businessId == businessId }
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logAndRethrow(OperationType.LIST, "orders", uid)

    fun observePayments(uid: String, businessId: String): Flow<List<PaymentRecord>> =
        db.collection("payments")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(PaymentRecord::class.java, estimate)
                    .filter { it.businessId == businessId }
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logAndRethrow(OperationType.LIST, "payments", uid)

    fun observeStaff(uid: String, businessId: String): Flow<List<BusinessUser>> =
        db.collection("business_users")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(BusinessUser::class.java, estimate)
                    .filter { it.businessId == businessId }
                    .sortedBy { it.role }
            }
            .logAndRethrow(OperationType.LIST, "business_users", uid)

    fun observeSubscriptions(uid: String, businessId: String): Flow<List<Subscription>> =
        db.collection("subscriptions")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Subscription::class.java, estimate)
                    .filter { it.businessId == businessId }
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logAndRethrow(OperationType.LIST, "subscriptions", uid)

    fun observeBusinessSettings(businessId: String): Flow<BusinessSetting?> =
        db.collection("business_settings").document(businessId)
            .snapshots()
            .map { snap -> snap.toObject(BusinessSetting::class.java, estimate) }

    fun observeNotifications(uid: String): Flow<List<NotificationRecord>> =
        db.collection("notifications")
            .whereEqualTo("recipientUid", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(NotificationRecord::class.java, estimate)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logAndRethrow(OperationType.LIST, "notifications", uid)

    // ---------- Registration Mutation ----------

    suspend fun registerBusiness(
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
    ): Result<String> = runSafeMutation(OperationType.CREATE, "businesses") {
        val uid = requireUserId()
        require(name.trim().length in 2..120) { "Business name must be 2-120 characters." }
        require(ownerName.trim().length in 2..100) { "Owner name must be 2-100 characters." }
        require(mobile.trim().length in 7..20) { "Enter a valid mobile number." }
        require(address.trim().length >= 4) { "Enter complete business address." }
        require(pinCode.trim().length in 4..12) { "Enter a valid PIN code." }

        val docRef = db.collection("businesses").document()
        val payload = mapOf(
            "ownerId" to uid,
            "memberUids" to listOf(uid),
            "businessCode" to "",
            "name" to name.trim().take(120),
            "ownerName" to ownerName.trim().take(100),
            "mobile" to mobile.trim().take(20),
            "email" to email.trim().ifBlank { requireEmail() }.take(200),
            "category" to category.trim().ifBlank { "Restaurant" }.take(60),
            "address" to address.trim().take(300),
            "city" to city.trim().take(80),
            "pinCode" to pinCode.trim().take(12),
            "description" to description.trim().take(600),
            "logoUrl" to logoUrl.trim().take(500).ifBlank { null },
            "verificationDocRef" to verificationDocRef.trim().take(300).ifBlank { null },
            "status" to "PENDING",
            "active" to false,
            "planTier" to "TRIAL",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        docRef.set(payload).await()
        writeAuditLog(
            actorUid = uid,
            action = "BUSINESS_REGISTERED",
            targetType = "business",
            targetId = docRef.id,
            businessId = docRef.id,
            details = "Submitted registration for ${name.trim()}"
        )
        docRef.id
    }

    // ---------- Product & Category Mutations ----------

    suspend fun saveProductCategory(
        business: Business,
        name: String,
        sortOrder: Long
    ): Result<Unit> = runSafeMutation(OperationType.CREATE, "product_categories") {
        require(name.trim().isNotEmpty()) { "Category name cannot be empty." }
        val docRef = db.collection("product_categories").document()
        val payload = mapOf(
            "businessId" to business.id,
            "ownerId" to business.ownerId,
            "memberUids" to business.memberUids.ifEmpty { listOf(requireUserId()) },
            "name" to name.trim().take(80),
            "sortOrder" to sortOrder.coerceIn(0, 1000),
            "active" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()
    }

    suspend fun upsertProduct(
        business: Business,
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
    ): Result<Unit> = runSafeMutation(
        if (existingId == null) OperationType.CREATE else OperationType.UPDATE,
        "products/${existingId ?: "new"}"
    ) {
        require(name.trim().isNotEmpty()) { "Product name is required." }
        require(price >= 0.0) { "Price cannot be negative." }
        val safeVariants = variants.map { it.trim() }.filter { it.isNotEmpty() }.take(20)
        val safeAddOns = addOns.map { it.trim() }.filter { it.isNotEmpty() }.take(20)

        if (existingId.isNullOrBlank()) {
            val docRef = db.collection("products").document()
            val payload = mapOf(
                "businessId" to business.id,
                "ownerId" to business.ownerId,
                "memberUids" to business.memberUids.ifEmpty { listOf(requireUserId()) },
                "categoryName" to categoryName.trim().ifBlank { "General" }.take(80),
                "name" to name.trim().take(120),
                "description" to description.trim().take(500),
                "price" to price,
                "vegType" to vegType,
                "sku" to sku.trim().take(60).ifBlank { null },
                "unit" to unit.trim().ifBlank { "piece" }.take(30),
                "stockQty" to stockQty.coerceIn(0, 1000000),
                "variants" to safeVariants,
                "addOns" to safeAddOns,
                "imageUrl" to imageUrl.trim().take(500).ifBlank { null },
                "available" to available,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
        } else {
            val payload = mapOf(
                "categoryName" to categoryName.trim().ifBlank { "General" }.take(80),
                "name" to name.trim().take(120),
                "description" to description.trim().take(500),
                "price" to price,
                "vegType" to vegType,
                "sku" to sku.trim().take(60),
                "unit" to unit.trim().ifBlank { "piece" }.take(30),
                "stockQty" to stockQty.coerceIn(0, 1000000),
                "variants" to safeVariants,
                "addOns" to safeAddOns,
                "imageUrl" to imageUrl.trim().take(500),
                "available" to available,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("products").document(existingId).update(payload).await()
        }
    }

    suspend fun toggleProductAvailability(productId: String, available: Boolean): Result<Unit> =
        runSafeMutation(OperationType.UPDATE, "products/$productId") {
            db.collection("products").document(productId)
                .update(mapOf("available" to available, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
        }

    suspend fun deleteProduct(productId: String): Result<Unit> =
        runSafeMutation(OperationType.DELETE, "products/$productId") {
            db.collection("products").document(productId).delete().await()
        }

    // ---------- Table & QR Mutations ----------

    suspend fun createTableAndQr(business: Business, label: String, seats: Long): Result<Unit> =
        runSafeMutation(OperationType.CREATE, "tables") {
            val cleanLabel = label.trim().take(40)
            require(cleanLabel.isNotEmpty()) { "Table label is required." }
            val members = business.memberUids.ifEmpty { listOf(requireUserId()) }
            val tableRef = db.collection("tables").document()
            val qrRef = db.collection("qr_codes").document()
            val token = QrCodeGenerator.generateSecureToken()
            val url = QrCodeGenerator.buildPublicQrUrl(business.id, tableRef.id, token)

            val batch = db.batch()
            batch.set(
                tableRef,
                mapOf(
                    "businessId" to business.id,
                    "ownerId" to business.ownerId,
                    "memberUids" to members,
                    "label" to cleanLabel,
                    "seats" to seats.coerceIn(1, 50),
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                qrRef,
                mapOf(
                    "businessId" to business.id,
                    "ownerId" to business.ownerId,
                    "memberUids" to members,
                    "tableId" to tableRef.id,
                    "tableLabel" to cleanLabel,
                    "type" to "TABLE",
                    "token" to token,
                    "publicUrl" to url,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
        }

    suspend fun createShopQr(business: Business): Result<Unit> =
        runSafeMutation(OperationType.CREATE, "qr_codes") {
            val members = business.memberUids.ifEmpty { listOf(requireUserId()) }
            val qrRef = db.collection("qr_codes").document()
            val token = QrCodeGenerator.generateSecureToken()
            val url = QrCodeGenerator.buildPublicQrUrl(business.id, null, token)
            qrRef.set(
                mapOf(
                    "businessId" to business.id,
                    "ownerId" to business.ownerId,
                    "memberUids" to members,
                    "tableLabel" to "General Shop QR",
                    "type" to "SHOP",
                    "token" to token,
                    "publicUrl" to url,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun regenerateQrToken(qr: QrCodeRecord): Result<Unit> =
        runSafeMutation(OperationType.UPDATE, "qr_codes/${qr.id}") {
            val token = QrCodeGenerator.generateSecureToken()
            val newUrl = QrCodeGenerator.buildPublicQrUrl(qr.businessId, qr.tableId.ifBlank { null }, token)
            db.collection("qr_codes").document(qr.id).update(
                mapOf(
                    "token" to token,
                    "publicUrl" to newUrl,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    // ---------- Orders & Notifications ----------

    suspend fun placeOrder(
        businessPublic: BusinessPublic,
        tableId: String?,
        tableLabel: String,
        customerName: String,
        items: List<OrderItem>,
        paymentMethod: String,
        notes: String,
        clientOrderKey: String = UUID.randomUUID().toString().replace("-", "").take(20)
    ): Result<String> = runSafeMutation(OperationType.CREATE, "orders") {
        val uid = requireUserId()
        require(items.isNotEmpty()) { "Cart cannot be empty." }
        val subtotal = items.sumOf { it.price * it.qty }
        val taxAmount = subtotal * (businessPublic.taxPercent / 100.0)
        val total = subtotal + taxAmount
        val orderNum = "NGQ-${(1000..9999).random()}"
        val docRef = db.collection("orders").document()

        val serializedItems = items.map { item ->
            mapOf(
                "productId" to item.productId,
                "name" to item.name,
                "price" to item.price,
                "qty" to item.qty,
                "variant" to item.variant,
                "addOn" to item.addOn
            )
        }

        val payload = mapOf(
            "businessId" to businessPublic.businessId,
            "ownerId" to businessPublic.ownerId,
            "memberUids" to listOf(businessPublic.ownerId),
            "placedByUid" to uid,
            "orderNumber" to orderNum,
            "clientOrderKey" to clientOrderKey,
            "tableId" to tableId?.takeIf { it.isNotBlank() },
            "tableLabel" to tableLabel.ifBlank { "Shop Counter" }.take(60),
            "customerName" to customerName.trim().take(100).ifBlank { null },
            "items" to serializedItems,
            "subtotal" to subtotal,
            "taxAmount" to taxAmount,
            "totalAmount" to total,
            "paymentMethod" to paymentMethod,
            "paymentStatus" to if (paymentMethod == "CASH") "UNPAID" else "PENDING",
            "status" to "NEW",
            "notes" to notes.trim().take(500).ifBlank { null },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        docRef.set(payload).await()
        orderNum
    }

    suspend fun updateOrderStatus(
        order: Order,
        newStatus: String,
        cancelReason: String = ""
    ): Result<Unit> = runSafeMutation(OperationType.UPDATE, "orders/${order.id}") {
        val updates = mutableMapOf<String, Any>(
            "status" to newStatus,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (newStatus == "CANCELLED" && cancelReason.isNotBlank()) {
            updates["cancelReason"] = cancelReason.trim().take(300)
        }
        db.collection("orders").document(order.id).update(updates).await()

        val message = when (newStatus) {
            "ACCEPTED" -> "Your order ${order.orderNumber} has been accepted."
            "PREPARING" -> "Your order ${order.orderNumber} is now being prepared."
            "READY" -> "Your order ${order.orderNumber} is ready!"
            "COMPLETED" -> "Your order ${order.orderNumber} has been completed. Thank you for visiting!"
            "CANCELLED" -> "Your order ${order.orderNumber} was cancelled. ${cancelReason.trim()}".trim()
            else -> "Your order ${order.orderNumber} was updated to $newStatus."
        }
        db.collection("notifications").document().set(
            mapOf(
                "businessId" to order.businessId,
                "ownerId" to order.ownerId,
                "memberUids" to order.memberUids,
                "orderId" to order.id,
                "recipientUid" to order.placedByUid,
                "title" to "Order ${order.orderNumber}",
                "body" to message,
                "orderStatus" to newStatus,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun recordCashPaymentReceived(order: Order): Result<Unit> =
        runSafeMutation(OperationType.CREATE, "payments") {
            val payRef = db.collection("payments").document()
            val txnId = "CASH-${System.currentTimeMillis()}"
            val batch = db.batch()
            batch.set(
                payRef,
                mapOf(
                    "businessId" to order.businessId,
                    "ownerId" to order.ownerId,
                    "memberUids" to order.memberUids,
                    "orderId" to order.id,
                    "orderNumber" to order.orderNumber,
                    "amount" to order.totalAmount,
                    "method" to "CASH",
                    "status" to "VERIFIED",
                    "transactionId" to txnId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("orders").document(order.id),
                mapOf("paymentStatus" to "VERIFIED", "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
        }

    // ---------- Settings, Staff, Subscription & Support ----------

    suspend fun saveBusinessSettings(
        business: Business,
        upiId: String,
        gatewayEnabled: Boolean,
        cashEnabled: Boolean,
        taxPercent: Double,
        currency: String,
        gstNumber: String,
        acceptingOrders: Boolean,
        receiptFooter: String
    ): Result<Unit> = runSafeMutation(OperationType.WRITE, "business_settings/${business.id}") {
        val docRef = db.collection("business_settings").document(business.id)
        val exists = docRef.get().await().exists()
        val payload = mapOf(
            "businessId" to business.id,
            "ownerId" to business.ownerId,
            "memberUids" to business.memberUids.ifEmpty { listOf(requireUserId()) },
            "upiId" to upiId.trim().take(120),
            "gatewayEnabled" to gatewayEnabled,
            "cashEnabled" to cashEnabled,
            "taxPercent" to taxPercent.coerceIn(0.0, 50.0),
            "currency" to currency.trim().ifBlank { "INR" }.take(10),
            "gstNumber" to gstNumber.trim().take(30).ifBlank { null },
            "acceptingOrders" to acceptingOrders,
            "receiptFooter" to receiptFooter.trim().take(200).ifBlank { null },
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        if (exists) {
            docRef.update(
                payload.filterKeys { it != "businessId" && it != "ownerId" }
            ).await()
        } else {
            docRef.set(payload).await()
        }
        // Sync safe public fields to businesses_public if already approved
        val pubRef = db.collection("businesses_public").document(business.id)
        if (pubRef.get().await().exists()) {
            pubRef.update(
                mapOf(
                    "upiId" to upiId.trim().take(120),
                    "taxPercent" to taxPercent.coerceIn(0.0, 50.0),
                    "currency" to currency.trim().ifBlank { "INR" }.take(10),
                    "acceptingOrders" to acceptingOrders,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun addStaffMember(
        business: Business,
        staffUserId: String,
        email: String,
        displayName: String,
        role: String
    ): Result<Unit> = runSafeMutation(OperationType.CREATE, "business_users") {
        val cleanUid = staffUserId.trim()
        require(cleanUid.isNotEmpty()) { "Staff User ID is required." }
        require(email.contains("@")) { "Enter a valid staff email address." }
        val docRef = db.collection("business_users").document()
        val updatedMembers = (business.memberUids + cleanUid).distinct()
        val batch = db.batch()
        batch.set(
            docRef,
            mapOf(
                "businessId" to business.id,
                "ownerId" to business.ownerId,
                "memberUids" to updatedMembers,
                "userId" to cleanUid,
                "email" to email.trim().take(200),
                "displayName" to displayName.trim().ifBlank { email.substringBefore("@") }.take(100),
                "role" to role,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            db.collection("businesses").document(business.id),
            mapOf("memberUids" to updatedMembers, "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.commit().await()
    }

    suspend fun removeStaffMember(member: BusinessUser): Result<Unit> =
        runSafeMutation(OperationType.DELETE, "business_users/${member.id}") {
            db.collection("business_users").document(member.id).delete().await()
        }

    suspend fun requestSubscriptionUpgrade(
        business: Business,
        plan: SubscriptionPlan,
        billingCycle: String
    ): Result<Unit> = runSafeMutation(OperationType.CREATE, "subscriptions") {
        val price = if (billingCycle == "YEARLY") plan.yearlyPrice else plan.monthlyPrice
        db.collection("subscriptions").document().set(
            mapOf(
                "businessId" to business.id,
                "ownerId" to business.ownerId,
                "memberUids" to business.memberUids,
                "planId" to plan.id,
                "planName" to plan.name,
                "tier" to plan.tier,
                "billingCycle" to billingCycle,
                "status" to "PENDING_PAYMENT",
                "price" to price,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun submitSupportRequest(
        business: Business,
        subject: String,
        message: String
    ): Result<Unit> = runSafeMutation(OperationType.CREATE, "support_requests") {
        require(subject.trim().length >= 3) { "Subject must be at least 3 characters." }
        require(message.trim().length >= 5) { "Message must be at least 5 characters." }
        db.collection("support_requests").document().set(
            mapOf(
                "businessId" to business.id,
                "ownerId" to business.ownerId,
                "memberUids" to business.memberUids,
                "subject" to subject.trim().take(120),
                "message" to message.trim().take(1000),
                "status" to "OPEN",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun writeAuditLog(
        actorUid: String,
        action: String,
        targetType: String,
        targetId: String,
        businessId: String?,
        details: String
    ) {
        try {
            db.collection("audit_logs").document().set(
                mapOf(
                    "actorUid" to actorUid,
                    "actorEmail" to requireEmail(),
                    "action" to action.take(80),
                    "targetType" to targetType.take(60),
                    "targetId" to targetId.take(128),
                    "businessId" to businessId,
                    "details" to details.take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
            ).await()
        } catch (_: Exception) {
            // Audit failure must never crash the user's primary flow
        }
    }

    private suspend inline fun <T> runSafeMutation(
        op: OperationType,
        path: String,
        crossinline block: suspend () -> T
    ): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, op, path)
        Result.failure(e)
    }
}
