package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class BusinessStatus(val label: String) {
    PENDING("Pending"),
    UNDER_REVIEW("Under Review"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    SUSPENDED("Suspended");

    companion object {
        fun fromRaw(raw: String?): BusinessStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class OrderStatus(val label: String, val labelMr: String) {
    NEW("New", "नवीन"),
    ACCEPTED("Accepted", "स्वीकारले"),
    PREPARING("Preparing", "तयार होत आहे"),
    READY("Ready", "तयार"),
    COMPLETED("Completed", "पूर्ण"),
    CANCELLED("Cancelled", "रद्द");

    companion object {
        fun fromRaw(raw: String?): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: NEW
    }
}

enum class PaymentMethod(val label: String) {
    UPI("UPI"),
    GATEWAY("Gateway"),
    CASH("Cash");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class PaymentStatus(val label: String) {
    UNPAID("Unpaid"),
    PENDING("Pending"),
    VERIFIED("Verified"),
    FAILED("Failed");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class StaffRole(val label: String) {
    OWNER("Owner"),
    MANAGER("Manager"),
    CASHIER("Cashier"),
    KITCHEN("Kitchen");

    companion object {
        fun fromRaw(raw: String?): StaffRole =
            entries.firstOrNull { it.name == raw } ?: KITCHEN
    }
}

enum class VegType(val label: String) {
    VEG("Veg"),
    NON_VEG("Non-Veg"),
    EGG("Egg"),
    GENERAL("General");

    companion object {
        fun fromRaw(raw: String?): VegType =
            entries.firstOrNull { it.name == raw } ?: GENERAL
    }
}

enum class PlanTier(val label: String) {
    TRIAL("Trial"),
    BASIC("Basic"),
    STANDARD("Standard"),
    PREMIUM("Premium");

    companion object {
        fun fromRaw(raw: String?): PlanTier =
            entries.firstOrNull { it.name == raw } ?: TRIAL
    }
}

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

@Keep
@IgnoreExtraProperties
data class BusinessCategory(
    @DocumentId val id: String = "",
    val name: String = "",
    val nameMr: String = "",
    val code: String = "",
    val active: Boolean = true,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SubscriptionPlan(
    @DocumentId val id: String = "",
    val name: String = "",
    val tier: String = "BASIC",
    val monthlyPrice: Double = 0.0,
    val yearlyPrice: Double = 0.0,
    val validityDays: Long = 30L,
    val trialDays: Long = 7L,
    val maxProducts: Long = 50L,
    val maxStaff: Long = 3L,
    val maxTables: Long = 10L,
    val features: List<String> = emptyList(),
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlatformSetting(
    @DocumentId val id: String = "",
    val platformName: String = "NEXTGEN SMART QR",
    val logoUrl: String = "",
    val supportEmail: String = "support@nextgensmartqr.com",
    val supportPhone: String = "+91 98000 00000",
    val renewalReminderDays: Long = 7L,
    val pushNotificationsEnabled: Boolean = true,
    val defaultTrialDays: Long = 14L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Business(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val businessCode: String = "",
    val name: String = "",
    val ownerName: String = "",
    val mobile: String = "",
    val email: String = "",
    val category: String = "",
    val address: String = "",
    val city: String = "",
    val pinCode: String = "",
    val description: String = "",
    val logoUrl: String = "",
    val verificationDocRef: String = "",
    val status: String = "PENDING",
    val statusReason: String = "",
    val active: Boolean = false,
    val planTier: String = "TRIAL",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BusinessPublic(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val businessCode: String = "",
    val name: String = "",
    val category: String = "",
    val description: String = "",
    val city: String = "",
    val logoUrl: String = "",
    val upiId: String = "",
    val taxPercent: Double = 5.0,
    val currency: String = "INR",
    val acceptingOrders: Boolean = true,
    val active: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BusinessUser(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = "KITCHEN",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Subscription(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val planId: String = "",
    val planName: String = "",
    val tier: String = "TRIAL",
    val billingCycle: String = "TRIAL",
    val status: String = "ACTIVE",
    val price: Double = 0.0,
    val paymentRef: String = "",
    val startsAt: Timestamp? = null,
    val endsAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProductCategory(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val sortOrder: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val categoryId: String = "",
    val categoryName: String = "",
    val name: String = "",
    val description: String = "",
    val price: Double = 0.0,
    val vegType: String = "GENERAL",
    val sku: String = "",
    val unit: String = "piece",
    val stockQty: Long = 100L,
    val variants: List<String> = emptyList(),
    val addOns: List<String> = emptyList(),
    val imageUrl: String = "",
    val available: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RestaurantTable(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val label: String = "",
    val seats: Long = 4L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QrCodeRecord(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val tableId: String = "",
    val tableLabel: String = "",
    val type: String = "TABLE",
    val token: String = "",
    val publicUrl: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrderItem(
    val productId: String = "",
    val name: String = "",
    val price: Double = 0.0,
    val qty: Long = 1L,
    val variant: String = "",
    val addOn: String = ""
)

@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val placedByUid: String = "",
    val orderNumber: String = "",
    val clientOrderKey: String = "",
    val tableId: String = "",
    val tableLabel: String = "",
    val customerName: String = "",
    val items: List<Map<String, Any>> = emptyList(),
    val subtotal: Double = 0.0,
    val taxAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paymentMethod: String = "UPI",
    val paymentStatus: String = "PENDING",
    val status: String = "NEW",
    val notes: String = "",
    val cancelReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val orderId: String = "",
    val orderNumber: String = "",
    val amount: Double = 0.0,
    val method: String = "UPI",
    val status: String = "PENDING",
    val transactionId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationRecord(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val orderId: String = "",
    val recipientUid: String = "",
    val title: String = "",
    val body: String = "",
    val orderStatus: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BusinessSetting(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val upiId: String = "",
    val gatewayEnabled: Boolean = false,
    val cashEnabled: Boolean = true,
    val taxPercent: Double = 5.0,
    val currency: String = "INR",
    val gstNumber: String = "",
    val acceptingOrders: Boolean = true,
    val receiptFooter: String = "Thank you for visiting!",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportRequest(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val subject: String = "",
    val message: String = "",
    val status: String = "OPEN",
    val adminReply: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val businessId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class CartLine(
    val product: Product,
    val qty: Int = 1,
    val variant: String = "",
    val addOn: String = ""
)

data class DashboardKpis(
    val todayOrders: Int = 0,
    val newOrders: Int = 0,
    val acceptedOrders: Int = 0,
    val preparingOrders: Int = 0,
    val readyOrders: Int = 0,
    val completedOrders: Int = 0,
    val cancelledOrders: Int = 0,
    val todaySales: Double = 0.0,
    val upiTotal: Double = 0.0,
    val gatewayTotal: Double = 0.0,
    val cashTotal: Double = 0.0
)

fun parseOrderItems(rawItems: List<Map<String, Any>>): List<OrderItem> =
    rawItems.map { map ->
        OrderItem(
            productId = map["productId"] as? String ?: "",
            name = map["name"] as? String ?: "Item",
            price = (map["price"] as? Number)?.toDouble() ?: 0.0,
            qty = (map["qty"] as? Number)?.toLong() ?: 1L,
            variant = map["variant"] as? String ?: "",
            addOn = map["addOn"] as? String ?: ""
        )
    }

fun formatCurrency(amount: Double, currency: String = "INR"): String {
    val symbol = when (currency.uppercase()) {
        "USD" -> "$"
        "EUR" -> "€"
        "GBP" -> "£"
        else -> "₹"
    }
    return if (amount % 1.0 == 0.0) {
        "$symbol${amount.toLong()}"
    } else {
        "$symbol${String.format(java.util.Locale.US, "%.2f", amount)}"
    }
}
