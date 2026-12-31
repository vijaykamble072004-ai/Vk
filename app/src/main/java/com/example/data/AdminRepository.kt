package com.example.data

import com.example.model.AuditLog
import com.example.model.Business
import com.example.model.BusinessCategory
import com.example.model.Order
import com.example.model.PaymentRecord
import com.example.model.PlatformSetting
import com.example.model.Subscription
import com.example.model.SubscriptionPlan
import com.example.model.SupportRequest
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.concurrent.TimeUnit

class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    private fun adminUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Admin must be signed in.")

    private fun adminEmail(): String = auth.currentUser?.email.orEmpty()

    fun observeAllBusinesses(): Flow<List<Business>> =
        db.collection("businesses").snapshots()
            .map { snap ->
                snap.toObjects(Business::class.java, estimate)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }

    fun observeAllOrders(): Flow<List<Order>> =
        db.collection("orders").snapshots()
            .map { snap ->
                snap.toObjects(Order::class.java, estimate)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }

    fun observeAllPayments(): Flow<List<PaymentRecord>> =
        db.collection("payments").snapshots()
            .map { snap -> snap.toObjects(PaymentRecord::class.java, estimate) }

    fun observeAllSubscriptions(): Flow<List<Subscription>> =
        db.collection("subscriptions").snapshots()
            .map { snap ->
                snap.toObjects(Subscription::class.java, estimate)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }

    fun observeAllPlans(): Flow<List<SubscriptionPlan>> =
        db.collection("subscription_plans").snapshots()
            .map { snap ->
                snap.toObjects(SubscriptionPlan::class.java, estimate)
                    .sortedBy { it.monthlyPrice }
            }

    fun observeAllCategories(): Flow<List<BusinessCategory>> =
        db.collection("business_categories").snapshots()
            .map { snap ->
                snap.toObjects(BusinessCategory::class.java, estimate)
                    .sortedBy { it.sortOrder }
            }

    fun observePlatformSettings(): Flow<PlatformSetting?> =
        db.collection("platform_settings").document("global")
            .snapshots()
            .map { snap -> snap.toObject(PlatformSetting::class.java, estimate) }

    fun observeSupportRequests(): Flow<List<SupportRequest>> =
        db.collection("support_requests").snapshots()
            .map { snap ->
                snap.toObjects(SupportRequest::class.java, estimate)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }

    fun observeAuditLogs(): Flow<List<AuditLog>> =
        db.collection("audit_logs").snapshots()
            .map { snap ->
                snap.toObjects(AuditLog::class.java, estimate)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    .take(100)
            }

    suspend fun approveBusiness(business: Business): Result<String> = safeRun(OperationType.UPDATE, "businesses/${business.id}") {
        val code = business.businessCode.ifBlank { "NGQ-${(100000..999999).random()}" }
        val now = Date()
        val trialEnd = Date(now.time + TimeUnit.DAYS.toMillis(14))

        val batch = db.batch()
        batch.update(
            db.collection("businesses").document(business.id),
            mapOf(
                "status" to "APPROVED",
                "active" to true,
                "businessCode" to code,
                "statusReason" to "Approved by Super Admin",
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            db.collection("businesses_public").document(business.id),
            mapOf(
                "businessId" to business.id,
                "ownerId" to business.ownerId,
                "businessCode" to code,
                "name" to business.name,
                "category" to business.category,
                "description" to business.description,
                "city" to business.city,
                "taxPercent" to 5.0,
                "currency" to "INR",
                "acceptingOrders" to true,
                "active" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            db.collection("subscriptions").document(),
            mapOf(
                "businessId" to business.id,
                "ownerId" to business.ownerId,
                "memberUids" to business.memberUids,
                "planId" to "trial_14",
                "planName" to "14-Day Free Trial",
                "tier" to "TRIAL",
                "billingCycle" to "TRIAL",
                "status" to "ACTIVE",
                "price" to 0.0,
                "startsAt" to Timestamp(now),
                "endsAt" to Timestamp(trialEnd),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        log("BUSINESS_APPROVED", "business", business.id, business.id, "Assigned $code & 14-day trial")
        code
    }

    suspend fun updateBusinessStatus(
        business: Business,
        newStatus: String,
        active: Boolean,
        reason: String
    ): Result<Unit> = safeRun(OperationType.UPDATE, "businesses/${business.id}") {
        db.collection("businesses").document(business.id).update(
            mapOf(
                "status" to newStatus,
                "active" to active,
                "statusReason" to reason.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        val pubRef = db.collection("businesses_public").document(business.id)
        if (pubRef.get().await().exists()) {
            pubRef.update(
                mapOf(
                    "active" to active,
                    "acceptingOrders" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        log("BUSINESS_$newStatus", "business", business.id, business.id, reason.ifBlank { "Status updated to $newStatus" })
    }

    suspend fun upsertSubscriptionPlan(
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
    ): Result<Unit> = safeRun(OperationType.WRITE, "subscription_plans") {
        val cleanFeatures = features.map { it.trim() }.filter { it.isNotEmpty() }.take(25)
        if (existingId.isNullOrBlank()) {
            val ref = db.collection("subscription_plans").document()
            ref.set(
                mapOf(
                    "name" to name.trim().take(80),
                    "tier" to tier,
                    "monthlyPrice" to monthlyPrice.coerceAtLeast(0.0),
                    "yearlyPrice" to yearlyPrice.coerceAtLeast(0.0),
                    "validityDays" to validityDays.coerceIn(1, 3650),
                    "trialDays" to trialDays.coerceIn(0, 365),
                    "maxProducts" to maxProducts.coerceIn(1, 100000),
                    "maxStaff" to maxStaff.coerceIn(1, 5000),
                    "maxTables" to maxTables.coerceIn(1, 5000),
                    "features" to cleanFeatures,
                    "active" to active,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            log("PLAN_CREATED", "subscription_plan", ref.id, null, "Created plan $name")
        } else {
            db.collection("subscription_plans").document(existingId).update(
                mapOf(
                    "name" to name.trim().take(80),
                    "tier" to tier,
                    "monthlyPrice" to monthlyPrice.coerceAtLeast(0.0),
                    "yearlyPrice" to yearlyPrice.coerceAtLeast(0.0),
                    "validityDays" to validityDays.coerceIn(1, 3650),
                    "trialDays" to trialDays.coerceIn(0, 365),
                    "maxProducts" to maxProducts.coerceIn(1, 100000),
                    "maxStaff" to maxStaff.coerceIn(1, 5000),
                    "maxTables" to maxTables.coerceIn(1, 5000),
                    "features" to cleanFeatures,
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            log("PLAN_UPDATED", "subscription_plan", existingId, null, "Updated plan $name")
        }
    }

    suspend fun activateOrExpireSubscription(sub: Subscription, status: String): Result<Unit> =
        safeRun(OperationType.UPDATE, "subscriptions/${sub.id}") {
            val now = Date()
            val days = if (sub.billingCycle == "YEARLY") 365L else 30L
            val ends = Date(now.time + TimeUnit.DAYS.toMillis(days))
            val batch = db.batch()
            batch.update(
                db.collection("subscriptions").document(sub.id),
                mapOf(
                    "status" to status,
                    "startsAt" to Timestamp(now),
                    "endsAt" to if (status == "ACTIVE") Timestamp(ends) else Timestamp(now),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (status == "ACTIVE") {
                batch.update(
                    db.collection("businesses").document(sub.businessId),
                    mapOf("planTier" to sub.tier, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().await()
            log("SUBSCRIPTION_$status", "subscription", sub.id, sub.businessId, "${sub.planName} -> $status")
        }

    suspend fun saveBusinessCategory(name: String, nameMr: String, code: String, sortOrder: Long): Result<Unit> =
        safeRun(OperationType.CREATE, "business_categories") {
            val ref = db.collection("business_categories").document()
            ref.set(
                mapOf(
                    "name" to name.trim().take(80),
                    "nameMr" to nameMr.trim().take(100),
                    "code" to code.trim().uppercase().take(40),
                    "active" to true,
                    "sortOrder" to sortOrder.coerceIn(0, 1000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            log("CATEGORY_CREATED", "business_category", ref.id, null, "Created category $name")
        }

    suspend fun savePlatformSettings(
        platformName: String,
        supportEmail: String,
        supportPhone: String,
        renewalReminderDays: Long,
        defaultTrialDays: Long,
        pushNotificationsEnabled: Boolean
    ): Result<Unit> = safeRun(OperationType.WRITE, "platform_settings/global") {
        val ref = db.collection("platform_settings").document("global")
        val exists = ref.get().await().exists()
        val payload = mapOf(
            "platformName" to platformName.trim().ifBlank { "NEXTGEN SMART QR" }.take(100),
            "supportEmail" to supportEmail.trim().take(200),
            "supportPhone" to supportPhone.trim().take(30),
            "renewalReminderDays" to renewalReminderDays.coerceIn(1, 90),
            "defaultTrialDays" to defaultTrialDays.coerceIn(0, 90),
            "pushNotificationsEnabled" to pushNotificationsEnabled,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (exists) ref.update(payload).await() else ref.set(payload).await()
        log("PLATFORM_SETTINGS_UPDATED", "platform_settings", "global", null, "Updated platform settings")
    }

    suspend fun replySupportRequest(req: SupportRequest, status: String, reply: String): Result<Unit> =
        safeRun(OperationType.UPDATE, "support_requests/${req.id}") {
            db.collection("support_requests").document(req.id).update(
                mapOf(
                    "status" to status,
                    "adminReply" to reply.trim().take(1000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    private suspend fun log(
        action: String,
        targetType: String,
        targetId: String,
        businessId: String?,
        details: String
    ) {
        try {
            db.collection("audit_logs").document().set(
                mapOf(
                    "actorUid" to adminUid(),
                    "actorEmail" to adminEmail(),
                    "action" to action,
                    "targetType" to targetType,
                    "targetId" to targetId,
                    "businessId" to businessId,
                    "details" to details.take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
            ).await()
        } catch (_: Exception) {
        }
    }

    private suspend inline fun <T> safeRun(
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
