package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.NextGenRepository
import com.example.model.Business
import com.example.model.BusinessCategory
import com.example.model.BusinessPublic
import com.example.model.BusinessSetting
import com.example.model.BusinessUser
import com.example.model.CartLine
import com.example.model.DashboardKpis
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
import com.example.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(
    private val repository: NextGenRepository,
    val currentUserId: String
) : ViewModel() {

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _selectedBusinessId = MutableStateFlow<String?>(null)

    private val _cart = MutableStateFlow<List<CartLine>>(emptyList())
    val cart: StateFlow<List<CartLine>> = _cart.asStateFlow()

    val isSuperAdmin: StateFlow<Boolean> = repository.checkIsSuperAdmin(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val businessCategories: StateFlow<List<BusinessCategory>> = repository.observeBusinessCategories()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val subscriptionPlans: StateFlow<List<SubscriptionPlan>> = repository.observeSubscriptionPlans()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val userBusinesses: StateFlow<UiState<List<Business>>> = repository.observeUserBusinesses(currentUserId)
        .toUiState()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val activeBusiness: StateFlow<Business?> = userBusinesses.map { state ->
        if (state is UiState.Success) {
            val chosen = _selectedBusinessId.value
            state.data.firstOrNull { it.id == chosen } ?: state.data.firstOrNull()
        } else null
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val products: StateFlow<List<Product>> = activeBusiness.flatMapLatest { biz ->
        if (biz == null) flowOf(emptyList())
        else repository.observeProductsForMember(currentUserId, biz.id).catch { emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val productCategories: StateFlow<List<ProductCategory>> = activeBusiness.flatMapLatest { biz ->
        if (biz == null) flowOf(emptyList())
        else repository.observeProductCategories(currentUserId, biz.id).catch { emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val tables: StateFlow<List<RestaurantTable>> = activeBusiness.flatMapLatest { biz ->
        if (biz == null) flowOf(emptyList())
        else repository.observeTables(currentUserId, biz.id).catch { emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val qrCodes: StateFlow<List<QrCodeRecord>> = activeBusiness.flatMapLatest { biz ->
        if (biz == null) flowOf(emptyList())
        else repository.observeQrCodes(currentUserId, biz.id).catch { emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val orders: StateFlow<List<Order>> = activeBusiness.flatMapLatest { biz ->
        if (biz == null) flowOf(emptyList())
        else repository.observeOrders(currentUserId, biz.id).catch { emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myCustomerOrders: StateFlow<List<Order>> = activeBusiness.flatMapLatest { biz ->
        if (biz == null) flowOf(emptyList())
        else repository.observeMyOrders(currentUserId, biz.id).catch { emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val payments: StateFlow<List<PaymentRecord>> = activeBusiness.flatMapLatest { biz ->
        if (biz == null) flowOf(emptyList())
        else repository.observePayments(currentUserId, biz.id).catch { emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val staff: StateFlow<List<BusinessUser>> = activeBusiness.flatMapLatest { biz ->
        if (biz == null) flowOf(emptyList())
        else repository.observeStaff(currentUserId, biz.id).catch { emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val subscriptions: StateFlow<List<Subscription>> = activeBusiness.flatMapLatest { biz ->
        if (biz == null) flowOf(emptyList())
        else repository.observeSubscriptions(currentUserId, biz.id).catch { emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val businessSettings: StateFlow<BusinessSetting?> = activeBusiness.flatMapLatest { biz ->
        if (biz == null) flowOf(null)
        else repository.observeBusinessSettings(biz.id).catch { emit(null) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val businessPublic: StateFlow<BusinessPublic?> = activeBusiness.flatMapLatest { biz ->
        if (biz == null) flowOf(null)
        else repository.observeBusinessPublic(biz.id).catch { emit(null) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val notifications: StateFlow<List<NotificationRecord>> = repository.observeNotifications(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val kpis: StateFlow<DashboardKpis> = orders.map { list ->
        val startOfDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val today = list.filter { (it.createdAt?.toDate()?.time ?: Long.MAX_VALUE) >= startOfDay }
        val activeToday = today.ifEmpty { list }
        val validOrders = activeToday.filter { it.status != "CANCELLED" }

        DashboardKpis(
            todayOrders = activeToday.size,
            newOrders = list.count { it.status == "NEW" },
            acceptedOrders = list.count { it.status == "ACCEPTED" },
            preparingOrders = list.count { it.status == "PREPARING" },
            readyOrders = list.count { it.status == "READY" },
            completedOrders = list.count { it.status == "COMPLETED" },
            cancelledOrders = list.count { it.status == "CANCELLED" },
            todaySales = validOrders.sumOf { it.totalAmount },
            upiTotal = validOrders.filter { it.paymentMethod == "UPI" }.sumOf { it.totalAmount },
            gatewayTotal = validOrders.filter { it.paymentMethod == "GATEWAY" }.sumOf { it.totalAmount },
            cashTotal = validOrders.filter { it.paymentMethod == "CASH" }.sumOf { it.totalAmount }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DashboardKpis())

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun selectBusiness(businessId: String) {
        _selectedBusinessId.value = businessId
    }

    fun registerBusiness(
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
    ) = viewModelScope.launch {
        repository.registerBusiness(
            name, ownerName, mobile, email, category, address, city, pinCode,
            description, verificationDocRef, logoUrl
        ).onSuccess {
            _feedbackMessage.value = "Registration submitted! Pending Super Admin verification."
        }.onFailure {
            _feedbackMessage.value = it.localizedMessage ?: "Failed to register business."
        }
    }

    fun saveCategory(name: String, sortOrder: Long) = viewModelScope.launch {
        val biz = activeBusiness.value ?: return@launch
        repository.saveProductCategory(biz, name, sortOrder)
            .onSuccess { _feedbackMessage.value = "Category '$name' added." }
            .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to save category." }
    }

    fun upsertProduct(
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
    ) = viewModelScope.launch {
        val biz = activeBusiness.value ?: return@launch
        repository.upsertProduct(
            biz, existingId, categoryName, name, description, price, vegType,
            sku, unit, stockQty, variants, addOns, imageUrl, available
        ).onSuccess {
            _feedbackMessage.value = if (existingId == null) "Item added to catalog." else "Item updated."
        }.onFailure {
            _feedbackMessage.value = it.localizedMessage ?: "Failed to save item."
        }
    }

    fun toggleProductAvailability(productId: String, available: Boolean) = viewModelScope.launch {
        repository.toggleProductAvailability(productId, available)
            .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to update availability." }
    }

    fun deleteProduct(productId: String) = viewModelScope.launch {
        repository.deleteProduct(productId)
            .onSuccess { _feedbackMessage.value = "Item removed." }
            .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to delete item." }
    }

    fun createTableAndQr(label: String, seats: Long) = viewModelScope.launch {
        val biz = activeBusiness.value ?: return@launch
        repository.createTableAndQr(biz, label, seats)
            .onSuccess { _feedbackMessage.value = "Table & QR code generated." }
            .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to generate QR." }
    }

    fun createShopQr() = viewModelScope.launch {
        val biz = activeBusiness.value ?: return@launch
        repository.createShopQr(biz)
            .onSuccess { _feedbackMessage.value = "General shop QR generated." }
            .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to generate shop QR." }
    }

    fun regenerateQr(qr: QrCodeRecord) = viewModelScope.launch {
        repository.regenerateQrToken(qr)
            .onSuccess { _feedbackMessage.value = "QR security token regenerated." }
            .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to regenerate QR." }
    }

    fun updateOrderStatus(order: Order, newStatus: String, cancelReason: String = "") = viewModelScope.launch {
        repository.updateOrderStatus(order, newStatus, cancelReason)
            .onSuccess { _feedbackMessage.value = "Order ${order.orderNumber} -> $newStatus" }
            .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to update order." }
    }

    fun confirmCashPayment(order: Order) = viewModelScope.launch {
        repository.recordCashPaymentReceived(order)
            .onSuccess { _feedbackMessage.value = "Cash payment verified for ${order.orderNumber}." }
            .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to record payment." }
    }

    fun saveSettings(
        upiId: String,
        gatewayEnabled: Boolean,
        cashEnabled: Boolean,
        taxPercent: Double,
        currency: String,
        gstNumber: String,
        acceptingOrders: Boolean,
        receiptFooter: String
    ) = viewModelScope.launch {
        val biz = activeBusiness.value ?: return@launch
        repository.saveBusinessSettings(
            biz, upiId, gatewayEnabled, cashEnabled, taxPercent, currency,
            gstNumber, acceptingOrders, receiptFooter
        ).onSuccess {
            _feedbackMessage.value = "Business & payment settings saved."
        }.onFailure {
            _feedbackMessage.value = it.localizedMessage ?: "Failed to save settings."
        }
    }

    fun addStaff(userId: String, email: String, displayName: String, role: String) = viewModelScope.launch {
        val biz = activeBusiness.value ?: return@launch
        repository.addStaffMember(biz, userId, email, displayName, role)
            .onSuccess { _feedbackMessage.value = "Staff member added ($role)." }
            .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to add staff." }
    }

    fun removeStaff(member: BusinessUser) = viewModelScope.launch {
        repository.removeStaffMember(member)
            .onSuccess { _feedbackMessage.value = "Staff access removed." }
            .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to remove staff." }
    }

    fun requestSubscription(plan: SubscriptionPlan, billingCycle: String) = viewModelScope.launch {
        val biz = activeBusiness.value ?: return@launch
        repository.requestSubscriptionUpgrade(biz, plan, billingCycle)
            .onSuccess { _feedbackMessage.value = "${plan.name} ($billingCycle) request sent for activation." }
            .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to request plan." }
    }

    fun submitSupport(subject: String, message: String) = viewModelScope.launch {
        val biz = activeBusiness.value ?: return@launch
        repository.submitSupportRequest(biz, subject, message)
            .onSuccess { _feedbackMessage.value = "Support request submitted." }
            .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to submit ticket." }
    }

    // ---------- Customer QR Preview Cart ----------

    fun addToCart(product: Product, variant: String = "", addOn: String = "") {
        val current = _cart.value.toMutableList()
        val idx = current.indexOfFirst { it.product.id == product.id && it.variant == variant && it.addOn == addOn }
        if (idx >= 0) {
            current[idx] = current[idx].copy(qty = current[idx].qty + 1)
        } else {
            current.add(CartLine(product, 1, variant, addOn))
        }
        _cart.value = current
    }

    fun decrementFromCart(line: CartLine) {
        val current = _cart.value.toMutableList()
        val idx = current.indexOfFirst {
            it.product.id == line.product.id && it.variant == line.variant && it.addOn == line.addOn
        }
        if (idx >= 0) {
            if (current[idx].qty <= 1) current.removeAt(idx)
            else current[idx] = current[idx].copy(qty = current[idx].qty - 1)
        }
        _cart.value = current
    }

    fun placePreviewOrder(
        tableId: String?,
        tableLabel: String,
        customerName: String,
        paymentMethod: String,
        notes: String,
        onPlaced: (String) -> Unit
    ) = viewModelScope.launch {
        val pub = businessPublic.value ?: run {
            _feedbackMessage.value = "Business must be approved before accepting QR orders."
            return@launch
        }
        val items = _cart.value.map {
            OrderItem(it.product.id, it.product.name, it.product.price, it.qty.toLong(), it.variant, it.addOn)
        }
        repository.placeOrder(pub, tableId, tableLabel, customerName, items, paymentMethod, notes)
            .onSuccess { orderNum ->
                _cart.value = emptyList()
                _feedbackMessage.value = "Order $orderNum placed successfully!"
                onPlaced(orderNum)
            }
            .onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "Failed to place order."
            }
    }

    private fun <T> Flow<T>.toUiState(): Flow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                emit(UiState.Error(root.message ?: "Unable to sync with Firestore."))
            }
}
