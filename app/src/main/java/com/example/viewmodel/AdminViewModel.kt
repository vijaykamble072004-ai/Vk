package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminRepository
import com.example.model.AuditLog
import com.example.model.Business
import com.example.model.BusinessCategory
import com.example.model.Order
import com.example.model.PaymentRecord
import com.example.model.PlatformSetting
import com.example.model.Subscription
import com.example.model.SubscriptionPlan
import com.example.model.SupportRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

data class AdminOverviewStats(
    val totalBusinesses: Int = 0,
    val activeBusinesses: Int = 0,
    val pendingApprovals: Int = 0,
    val rejectedBusinesses: Int = 0,
    val suspendedBusinesses: Int = 0,
    val totalOrders: Int = 0,
    val totalRevenue: Double = 0.0,
    val activeSubscriptions: Int = 0,
    val expiringSubscriptions: Int = 0
)

class AdminViewModel(
    private val adminRepository: AdminRepository
) : ViewModel() {

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    val businesses: StateFlow<List<Business>> = adminRepository.observeAllBusinesses()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val orders: StateFlow<List<Order>> = adminRepository.observeAllOrders()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val payments: StateFlow<List<PaymentRecord>> = adminRepository.observeAllPayments()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val subscriptions: StateFlow<List<Subscription>> = adminRepository.observeAllSubscriptions()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val plans: StateFlow<List<SubscriptionPlan>> = adminRepository.observeAllPlans()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val categories: StateFlow<List<BusinessCategory>> = adminRepository.observeAllCategories()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val platformSettings: StateFlow<PlatformSetting?> = adminRepository.observePlatformSettings()
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val supportRequests: StateFlow<List<SupportRequest>> = adminRepository.observeSupportRequests()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val auditLogs: StateFlow<List<AuditLog>> = adminRepository.observeAuditLogs()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val overviewStats: StateFlow<AdminOverviewStats> = combine(
        businesses, orders, subscriptions
    ) { bizList, orderList, subList ->
        val now = System.currentTimeMillis()
        val weekAhead = now + TimeUnit.DAYS.toMillis(7)
        AdminOverviewStats(
            totalBusinesses = bizList.size,
            activeBusinesses = bizList.count { it.status == "APPROVED" && it.active },
            pendingApprovals = bizList.count { it.status == "PENDING" || it.status == "UNDER_REVIEW" },
            rejectedBusinesses = bizList.count { it.status == "REJECTED" },
            suspendedBusinesses = bizList.count { it.status == "SUSPENDED" },
            totalOrders = orderList.size,
            totalRevenue = orderList.filter { it.status != "CANCELLED" }.sumOf { it.totalAmount },
            activeSubscriptions = subList.count { it.status == "ACTIVE" },
            expiringSubscriptions = subList.count { sub ->
                val endMs = sub.endsAt?.toDate()?.time ?: return@count false
                sub.status == "ACTIVE" && endMs in now..weekAhead
            }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AdminOverviewStats())

    fun clearFeedback() {
        _feedback.value = null
    }

    fun approveBusiness(business: Business) = viewModelScope.launch {
        adminRepository.approveBusiness(business)
            .onSuccess { code -> _feedback.value = "Approved ${business.name} ($code)." }
            .onFailure { _feedback.value = it.localizedMessage ?: "Approval failed." }
    }

    fun updateBusinessStatus(business: Business, status: String, active: Boolean, reason: String) =
        viewModelScope.launch {
            adminRepository.updateBusinessStatus(business, status, active, reason)
                .onSuccess { _feedback.value = "${business.name} marked $status." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Status update failed." }
        }

    fun upsertPlan(
        existingId: String?,
        name: String,
        tier: String,
        monthlyPrice: Double,
        yearlyPrice: Double,
        validityDays: Long,
        trialDays: Long,
        maxProducts: Long,
        maxStaff: Long,
        maxTables: Long,
        features: List<String>,
        active: Boolean
    ) = viewModelScope.launch {
        adminRepository.upsertSubscriptionPlan(
            existingId, name, tier, monthlyPrice, yearlyPrice, validityDays, trialDays,
            maxProducts, maxStaff, maxTables, features, active
        ).onSuccess {
            _feedback.value = "Subscription plan saved."
        }.onFailure {
            _feedback.value = it.localizedMessage ?: "Failed to save plan."
        }
    }

    fun setSubscriptionStatus(sub: Subscription, status: String) = viewModelScope.launch {
        adminRepository.activateOrExpireSubscription(sub, status)
            .onSuccess { _feedback.value = "Subscription updated to $status." }
            .onFailure { _feedback.value = it.localizedMessage ?: "Failed to update subscription." }
    }

    fun addCategory(name: String, nameMr: String, code: String, sortOrder: Long) = viewModelScope.launch {
        adminRepository.saveBusinessCategory(name, nameMr, code, sortOrder)
            .onSuccess { _feedback.value = "Business category added." }
            .onFailure { _feedback.value = it.localizedMessage ?: "Failed to add category." }
    }

    fun savePlatformSettings(
        platformName: String,
        supportEmail: String,
        supportPhone: String,
        renewalReminderDays: Long,
        defaultTrialDays: Long,
        pushNotificationsEnabled: Boolean
    ) = viewModelScope.launch {
        adminRepository.savePlatformSettings(
            platformName, supportEmail, supportPhone, renewalReminderDays,
            defaultTrialDays, pushNotificationsEnabled
        ).onSuccess {
            _feedback.value = "Platform settings saved."
        }.onFailure {
            _feedback.value = it.localizedMessage ?: "Failed to save platform settings."
        }
    }

    fun replySupport(req: SupportRequest, status: String, reply: String) = viewModelScope.launch {
        adminRepository.replySupportRequest(req, status, reply)
            .onSuccess { _feedback.value = "Ticket updated." }
            .onFailure { _feedback.value = it.localizedMessage ?: "Failed to reply." }
    }
}
