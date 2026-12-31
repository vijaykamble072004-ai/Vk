package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AdminRepository
import com.example.data.NextGenRepository
import com.example.data.authStateFlow
import com.example.data.signOut
import com.example.model.AppThemeMode
import com.example.model.UiState
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BusinessOnboardingScreen
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.CustomerPreviewScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.QrTablesScreen
import com.example.ui.screens.SuperAdminScreen
import com.example.ui.theme.BrandYellow
import com.example.ui.theme.NextGenSmartQrTheme
import com.example.util.PreferencesManager
import com.example.util.stringsFor
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.AppViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private data class NavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NextGenAppRoot()
        }
    }
}

@Composable
private fun NextGenAppRoot(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { PreferencesManager(context.applicationContext) }
    val langCode by prefs.languageFlow.collectAsStateWithLifecycle(initialValue = "en")
    val themeMode by prefs.themeModeFlow.collectAsStateWithLifecycle(initialValue = AppThemeMode.SYSTEM)
    val kitchenMode by prefs.kitchenModeFlow.collectAsStateWithLifecycle(initialValue = false)

    val isDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val strings = remember(langCode) { stringsFor(langCode) }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    NextGenSmartQrTheme(darkTheme = isDark) {
        val user = currentUser
        if (user == null) {
            AuthScreen(
                strings = strings,
                isDark = isDark,
                onToggleLanguage = {
                    scope.launch { prefs.setLanguage(if (langCode == "mr") "en" else "mr") }
                },
                onToggleTheme = {
                    scope.launch { prefs.setThemeMode(if (isDark) AppThemeMode.LIGHT else AppThemeMode.DARK) }
                },
                onAuthSuccess = {}
            )
        } else {
            key(user.uid) {
                AuthenticatedWorkspace(
                    uid = user.uid,
                    userEmail = user.email.orEmpty(),
                    userName = user.displayName.orEmpty(),
                    strings = strings,
                    themeMode = themeMode,
                    kitchenMode = kitchenMode,
                    onSetLanguage = { code -> scope.launch { prefs.setLanguage(code) } },
                    onSetThemeMode = { mode -> scope.launch { prefs.setThemeMode(mode) } },
                    onToggleKitchenMode = { enabled -> scope.launch { prefs.setKitchenMode(enabled) } }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedWorkspace(
    uid: String,
    userEmail: String,
    userName: String,
    strings: com.example.util.AppStrings,
    themeMode: AppThemeMode,
    kitchenMode: Boolean,
    onSetLanguage: (String) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onToggleKitchenMode: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val appViewModel: AppViewModel = viewModel(
        key = "app_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                AppViewModel(NextGenRepository(db), uid)
            }
        }
    )

    val adminViewModel: AdminViewModel = viewModel(
        key = "admin_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                AdminViewModel(AdminRepository(db))
            }
        }
    )

    val userBusinessesState by appViewModel.userBusinesses.collectAsStateWithLifecycle()
    val activeBusiness by appViewModel.activeBusiness.collectAsStateWithLifecycle()
    val isSuperAdmin by appViewModel.isSuperAdmin.collectAsStateWithLifecycle()
    val categories by appViewModel.businessCategories.collectAsStateWithLifecycle()
    val plans by appViewModel.subscriptionPlans.collectAsStateWithLifecycle()
    val products by appViewModel.products.collectAsStateWithLifecycle()
    val productCategories by appViewModel.productCategories.collectAsStateWithLifecycle()
    val qrCodes by appViewModel.qrCodes.collectAsStateWithLifecycle()
    val orders by appViewModel.orders.collectAsStateWithLifecycle()
    val myCustomerOrders by appViewModel.myCustomerOrders.collectAsStateWithLifecycle()
    val payments by appViewModel.payments.collectAsStateWithLifecycle()
    val staff by appViewModel.staff.collectAsStateWithLifecycle()
    val subscriptions by appViewModel.subscriptions.collectAsStateWithLifecycle()
    val settings by appViewModel.businessSettings.collectAsStateWithLifecycle()
    val businessPublic by appViewModel.businessPublic.collectAsStateWithLifecycle()
    val kpis by appViewModel.kpis.collectAsStateWithLifecycle()
    val cart by appViewModel.cart.collectAsStateWithLifecycle()
    val feedback by appViewModel.feedbackMessage.collectAsStateWithLifecycle()

    val adminFeedback by adminViewModel.feedback.collectAsStateWithLifecycle()
    val adminStats by adminViewModel.overviewStats.collectAsStateWithLifecycle()
    val adminBusinesses by adminViewModel.businesses.collectAsStateWithLifecycle()
    val adminSubscriptions by adminViewModel.subscriptions.collectAsStateWithLifecycle()
    val adminPlans by adminViewModel.plans.collectAsStateWithLifecycle()
    val adminCategories by adminViewModel.categories.collectAsStateWithLifecycle()
    val adminSettings by adminViewModel.platformSettings.collectAsStateWithLifecycle()
    val adminSupport by adminViewModel.supportRequests.collectAsStateWithLifecycle()
    val adminLogs by adminViewModel.auditLogs.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showSuperAdmin by remember { mutableStateOf(false) }
    var previewContext by remember { mutableStateOf<Pair<String?, String>?>(null) }

    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            appViewModel.clearFeedback()
        }
    }
    LaunchedEffect(adminFeedback) {
        adminFeedback?.let {
            snackbarHostState.showSnackbar(it)
            adminViewModel.clearFeedback()
        }
    }

    val doSignOut = {
        signOut(credentialManager, scope)
    }

    if (showSuperAdmin && isSuperAdmin) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing
        ) { inner ->
            Box(Modifier.padding(inner)) {
                SuperAdminScreen(
                    stats = adminStats,
                    businesses = adminBusinesses,
                    subscriptions = adminSubscriptions,
                    plans = adminPlans,
                    categories = adminCategories,
                    platformSettings = adminSettings,
                    supportRequests = adminSupport,
                    auditLogs = adminLogs,
                    onBack = { showSuperAdmin = false },
                    onApproveBusiness = adminViewModel::approveBusiness,
                    onUpdateBusinessStatus = adminViewModel::updateBusinessStatus,
                    onUpsertPlan = adminViewModel::upsertPlan,
                    onSetSubscriptionStatus = adminViewModel::setSubscriptionStatus,
                    onAddCategory = adminViewModel::addCategory,
                    onSavePlatformSettings = adminViewModel::savePlatformSettings,
                    onReplySupport = adminViewModel::replySupport
                )
            }
        }
        return
    }

    previewContext?.let { (tableId, tableLabel) ->
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing
        ) { inner ->
            Box(Modifier.padding(inner)) {
                CustomerPreviewScreen(
                    strings = strings,
                    businessPublic = businessPublic,
                    tableId = tableId,
                    tableLabel = tableLabel,
                    products = products,
                    cart = cart,
                    myOrders = myCustomerOrders,
                    onBack = { previewContext = null },
                    onAddToCart = { appViewModel.addToCart(it) },
                    onDecrementCart = { appViewModel.decrementFromCart(it) },
                    onPlaceOrder = { custName, method, notes, onDone ->
                        appViewModel.placePreviewOrder(tableId, tableLabel, custName, method, notes, onDone)
                    }
                )
            }
        }
        return
    }

    val businessList = (userBusinessesState as? UiState.Success)?.data.orEmpty()
    val currentBiz = activeBusiness

    if (userBusinessesState is UiState.Loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = BrandYellow)
        }
        return
    }

    if (currentBiz == null) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing
        ) { inner ->
            Box(Modifier.padding(inner)) {
                BusinessOnboardingScreen(
                    strings = strings,
                    userEmail = userEmail,
                    userName = userName,
                    categories = categories,
                    existingBusinesses = businessList,
                    isSuperAdmin = isSuperAdmin,
                    onOpenSuperAdmin = { showSuperAdmin = true },
                    onSignOut = doSignOut,
                    onSubmitRegistration = appViewModel::registerBusiness
                )
            }
        }
        return
    }

    val navTabs = listOf(
        NavTab(strings.navDashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
        NavTab(strings.navOrders, Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_orders"),
        NavTab(strings.navCatalog, Icons.Filled.MenuBook, Icons.Outlined.MenuBook, "nav_catalog"),
        NavTab(strings.navQr, Icons.Filled.QrCode2, Icons.Outlined.QrCode2, "nav_qr"),
        NavTab(strings.navMore, Icons.Filled.MoreHoriz, Icons.Outlined.MoreHoriz, "nav_more")
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        navTabs.forEachIndexed { idx, tab ->
                            NavigationBarItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = {
                                    Icon(
                                        if (selectedTab == idx) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { inner ->
            Row(modifier = Modifier.fillMaxSize().padding(inner)) {
                if (useRail) {
                    NavigationRail {
                        navTabs.forEachIndexed { idx, tab ->
                            NavigationRailItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = {
                                    Icon(
                                        if (selectedTab == idx) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        0 -> DashboardScreen(
                            strings = strings,
                            business = currentBiz,
                            kpis = kpis,
                            recentOrders = orders,
                            activeSubscription = subscriptions.firstOrNull { it.status == "ACTIVE" },
                            isSuperAdmin = isSuperAdmin,
                            onOpenOrders = { selectedTab = 1 },
                            onOpenCatalog = { selectedTab = 2 },
                            onOpenQr = { selectedTab = 3 },
                            onOpenKitchenMode = {
                                onToggleKitchenMode(true)
                                selectedTab = 1
                            },
                            onOpenCustomerPreview = { previewContext = null to "Counter Preview" },
                            onOpenSuperAdmin = { showSuperAdmin = true }
                        )
                        1 -> OrdersScreen(
                            strings = strings,
                            businessName = currentBiz.name,
                            orders = orders,
                            kitchenMode = kitchenMode,
                            onToggleKitchenMode = onToggleKitchenMode,
                            onUpdateStatus = appViewModel::updateOrderStatus,
                            onConfirmCashPayment = appViewModel::confirmCashPayment,
                            onOpenCustomerPreview = { previewContext = null to "Counter Preview" }
                        )
                        2 -> CatalogScreen(
                            strings = strings,
                            businessCategory = currentBiz.category,
                            products = products,
                            categories = productCategories,
                            onAddCategory = appViewModel::saveCategory,
                            onSaveProduct = appViewModel::upsertProduct,
                            onToggleAvailability = appViewModel::toggleProductAvailability,
                            onDeleteProduct = appViewModel::deleteProduct
                        )
                        3 -> QrTablesScreen(
                            strings = strings,
                            business = currentBiz,
                            qrCodes = qrCodes,
                            onCreateTableQr = appViewModel::createTableAndQr,
                            onCreateShopQr = appViewModel::createShopQr,
                            onRegenerateToken = appViewModel::regenerateQr,
                            onOpenCustomerPreview = { tId, tLabel -> previewContext = tId to tLabel }
                        )
                        4 -> MoreScreen(
                            strings = strings,
                            business = currentBiz,
                            orders = orders,
                            payments = payments,
                            staff = staff,
                            plans = plans,
                            subscriptions = subscriptions,
                            settings = settings,
                            themeMode = themeMode,
                            isSuperAdmin = isSuperAdmin,
                            onSetLanguage = onSetLanguage,
                            onSetThemeMode = onSetThemeMode,
                            onSaveSettings = appViewModel::saveSettings,
                            onAddStaff = appViewModel::addStaff,
                            onRemoveStaff = appViewModel::removeStaff,
                            onRequestSubscription = appViewModel::requestSubscription,
                            onSubmitSupport = appViewModel::submitSupport,
                            onOpenSuperAdmin = { showSuperAdmin = true },
                            onSignOut = doSignOut
                        )
                    }
                }
            }
        }
    }
}
