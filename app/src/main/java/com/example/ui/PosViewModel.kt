package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.Accounting
import com.example.core.AppLanguage
import com.example.core.DiscountType
import com.example.core.ExportUtils
import com.example.core.PermissionPolicy
import com.example.core.PosPermission
import com.example.core.RoleActor
import com.example.core.TaxMode
import com.example.core.UserRole
import com.example.data.AuditLogEntity
import com.example.data.AuthAttemptEntity
import com.example.data.AuthResult
import com.example.data.BackupRecordEntity
import com.example.data.BusinessSettingsEntity
import com.example.data.CashSessionEntity
import com.example.data.CategoryEntity
import com.example.data.ExpenseEntity
import com.example.data.LedgerTransactionEntity
import com.example.data.LiveCashSummary
import com.example.data.PartyEntity
import com.example.data.PaymentAllocation
import com.example.data.PosRepository
import com.example.data.ProductEntity
import com.example.data.PurchaseDraftLine
import com.example.data.PurchaseEntity
import com.example.data.SaleDetailBundle
import com.example.data.SaleDraftLine
import com.example.data.SaleEntity
import com.example.data.SaleItemEntity
import com.example.data.SalePaymentEntity
import com.example.data.SessionEntity
import com.example.data.StockMovementEntity
import com.example.data.UnitEntity
import com.example.data.UserEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MainTab { HOME, SALES, PRODUCTS, LEDGER, MORE }

enum class AuthScreenMode { LOGIN, CREATE_ACCOUNT }

enum class MoreRoute {
    MENU,
    PURCHASES,
    EXPENSES,
    DAY_CLOSING,
    REPORTS,
    USERS,
    SECURITY,
    SETTINGS,
    BACKUP,
    PRINTER,
    AUDIT_LOG
}

data class CartItemState(
    val product: ProductEntity,
    val unitCode: String,
    val qtyMilli: Long,
    val unitPricePaisa: Long,
    val discountType: DiscountType = DiscountType.FIXED,
    val discountValue: Long = 0L
) {
    val lineGrossPaisa: Long get() = Accounting.calculateLineGrossPaisa(qtyMilli, unitPricePaisa)
    val lineDiscountPaisa: Long get() = Accounting.calculateDiscountPaisa(lineGrossPaisa, discountType, discountValue)
    val lineNetPaisa: Long get() = (lineGrossPaisa - lineDiscountPaisa).coerceAtLeast(0L)
}

class PosViewModel(application: Application) : AndroidViewModel(application) {
    val repo = PosRepository(application.applicationContext)

    val settings: StateFlow<BusinessSettingsEntity?> = repo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val users: StateFlow<List<UserEntity>> = repo.usersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val categories: StateFlow<List<CategoryEntity>> = repo.categoriesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val units: StateFlow<List<UnitEntity>> = repo.unitsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val products: StateFlow<List<ProductEntity>> = repo.productsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val parties: StateFlow<List<PartyEntity>> = repo.partiesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val sales: StateFlow<List<SaleEntity>> = repo.salesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allSaleItems: StateFlow<List<SaleItemEntity>> = repo.allSaleItemsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allSalePayments: StateFlow<List<SalePaymentEntity>> = repo.allSalePaymentsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val purchases: StateFlow<List<PurchaseEntity>> = repo.purchasesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val stockMovements: StateFlow<List<StockMovementEntity>> = repo.stockMovementsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val ledgerTransactions: StateFlow<List<LedgerTransactionEntity>> = repo.ledgerFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val expenses: StateFlow<List<ExpenseEntity>> = repo.expensesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val cashSessions: StateFlow<List<CashSessionEntity>> = repo.cashSessionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val auditLogs: StateFlow<List<AuditLogEntity>> = repo.auditLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val backupRecords: StateFlow<List<BackupRecordEntity>> = repo.backupRecordsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val sessions: StateFlow<List<SessionEntity>> = repo.sessionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val authAttempts: StateFlow<List<AuthAttemptEntity>> = repo.authAttemptsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Initialization & Session
    private val _initialized = MutableStateFlow(false)
    val initialized: StateFlow<Boolean> = _initialized.asStateFlow()

    private val _currentUser = MutableStateFlow<UserEntity?>(null)
    val currentUser: StateFlow<UserEntity?> = _currentUser.asStateFlow()

    private val _currentSession = MutableStateFlow<SessionEntity?>(null)
    val currentSession: StateFlow<SessionEntity?> = _currentSession.asStateFlow()

    private val _authScreenMode = MutableStateFlow(AuthScreenMode.LOGIN)
    val authScreenMode: StateFlow<AuthScreenMode> = _authScreenMode.asStateFlow()

    private val _showAuthCreateFromSession = MutableStateFlow(false)
    val showAuthCreateFromSession: StateFlow<Boolean> = _showAuthCreateFromSession.asStateFlow()

    private val _pendingRecoveryKey = MutableStateFlow<String?>(null)
    val pendingRecoveryKey: StateFlow<String?> = _pendingRecoveryKey.asStateFlow()

    // Navigation state
    private val _currentTab = MutableStateFlow(MainTab.HOME)
    val currentTab: StateFlow<MainTab> = _currentTab.asStateFlow()

    private val _moreRoute = MutableStateFlow(MoreRoute.MENU)
    val moreRoute: StateFlow<MoreRoute> = _moreRoute.asStateFlow()

    // Cart state
    private val _cartItems = MutableStateFlow<List<CartItemState>>(emptyList())
    val cartItems: StateFlow<List<CartItemState>> = _cartItems.asStateFlow()

    private val _selectedCustomerId = MutableStateFlow<String?>(null)
    val selectedCustomerId: StateFlow<String?> = _selectedCustomerId.asStateFlow()

    private val _wholesaleMode = MutableStateFlow(false)
    val wholesaleMode: StateFlow<Boolean> = _wholesaleMode.asStateFlow()

    private val _billDiscountType = MutableStateFlow(DiscountType.FIXED)
    val billDiscountType: StateFlow<DiscountType> = _billDiscountType.asStateFlow()

    private val _billDiscountValue = MutableStateFlow(0L)
    val billDiscountValue: StateFlow<Long> = _billDiscountValue.asStateFlow()

    private val _resumedHeldSaleId = MutableStateFlow<String?>(null)

    private val _completedInvoice = MutableStateFlow<SaleDetailBundle?>(null)
    val completedInvoice: StateFlow<SaleDetailBundle?> = _completedInvoice.asStateFlow()

    private val _liveCashSummary = MutableStateFlow<LiveCashSummary?>(null)
    val liveCashSummary: StateFlow<LiveCashSummary?> = _liveCashSummary.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val _lastInteractionUtc = MutableStateFlow(System.currentTimeMillis())

    private val _backgroundedAtUtc = MutableStateFlow<Long?>(null)

    init {
        viewModelScope.launch {
            var restoredChecked = false
            settings.collect { currentSettings ->
                if (!restoredChecked && currentSettings != null) {
                    restoredChecked = true
                    val hasOwner = repo.ownerAccountExists()
                    if (!hasOwner && !currentSettings.setupCompleted) {
                        _authScreenMode.value = AuthScreenMode.CREATE_ACCOUNT
                    } else {
                        val restored = runCatching { repo.restoreActiveSession() }.getOrNull()
                        if (restored != null) {
                            _currentUser.value = restored.first
                            _currentSession.value = restored.second
                            _lastInteractionUtc.value = System.currentTimeMillis()
                        } else {
                            _authScreenMode.value = AuthScreenMode.LOGIN
                        }
                    }
                    _initialized.value = true
                } else if (!restoredChecked) {
                    // First null emission from Eagerly StateFlow before DB emits; check owner count directly
                    val hasOwner = runCatching { repo.ownerAccountExists() }.getOrDefault(false)
                    if (!hasOwner) {
                        _authScreenMode.value = AuthScreenMode.CREATE_ACCOUNT
                    } else {
                        val restored = runCatching { repo.restoreActiveSession() }.getOrNull()
                        if (restored != null) {
                            _currentUser.value = restored.first
                            _currentSession.value = restored.second
                        }
                    }
                    restoredChecked = true
                    _initialized.value = true
                }
            }
        }
    }

    fun onAppBackgrounded() {
        _backgroundedAtUtc.value = System.currentTimeMillis()
    }

    fun onAppResumed() {
        val bg = _backgroundedAtUtc.value ?: return
        _backgroundedAtUtc.value = null
        val user = _currentUser.value ?: return
        val session = _currentSession.value
        val now = System.currentTimeMillis()
        val lockMin = settings.value?.autoLockMinutes ?: 15
        val sessionExpired = session != null && session.expiresAtUtc <= now
        val idleExpired = lockMin > 0 && (now - bg) >= lockMin * 60_000L
        if ((sessionExpired || idleExpired) && user.active) {
            lockSession()
        }
    }

    fun emitMessage(msg: String) {
        _messages.tryEmit(msg)
    }

    fun recordUserInteraction() {
        _lastInteractionUtc.value = System.currentTimeMillis()
    }

    fun checkAutoLock() {
        val user = _currentUser.value ?: return
        val lockMin = settings.value?.autoLockMinutes ?: 15
        if (lockMin <= 0) return
        val elapsed = System.currentTimeMillis() - _lastInteractionUtc.value
        if (elapsed >= lockMin * 60_000L && user.active) {
            lockSession()
        }
    }

    fun actor(): RoleActor? = _currentUser.value?.let { with(repo) { it.toActor() } }

    fun can(permission: PosPermission): Boolean {
        val a = actor() ?: return false
        return PermissionPolicy.hasPermission(a, permission)
    }

    fun currentLanguage(): AppLanguage = AppLanguage.fromCode(settings.value?.languageCode ?: "bn")

    fun setTab(tab: MainTab) {
        _currentTab.value = tab
        if (tab != MainTab.MORE) _moreRoute.value = MoreRoute.MENU
    }

    fun openMoreRoute(route: MoreRoute) {
        _currentTab.value = MainTab.MORE
        _moreRoute.value = route
        if (route == MoreRoute.DAY_CLOSING) refreshLiveCashSummary()
    }

    fun backFromMoreSubRoute() {
        _moreRoute.value = MoreRoute.MENU
    }

    // -------------------------------------------------------------------------
    // Setup & Auth
    // -------------------------------------------------------------------------

    fun completeSetup(
        shopName: String,
        ownerName: String,
        phone: String,
        address: String,
        username: String,
        password: String,
        pin: String,
        languageCode: String,
        loadStarterCatalog: Boolean,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val (owner, recoveryKey) = repo.completeOwnerSetup(
                    shopName, ownerName, phone, address, username, password, pin, languageCode, loadStarterCatalog
                )
                _currentUser.value = owner
                _pendingRecoveryKey.value = recoveryKey
                _lastInteractionUtc.value = System.currentTimeMillis()
            } catch (e: Exception) {
                onError(e.message ?: "Setup failed")
            }
        }
    }

    fun dismissRecoveryKey() {
        _pendingRecoveryKey.value = null
    }

    fun openCreateAccountScreen(fromSignedInSession: Boolean = false) {
        if (fromSignedInSession) {
            _showAuthCreateFromSession.value = true
        } else {
            _authScreenMode.value = AuthScreenMode.CREATE_ACCOUNT
        }
    }

    fun openLoginScreen() {
        _showAuthCreateFromSession.value = false
        _authScreenMode.value = AuthScreenMode.LOGIN
    }

    fun closeCreateAccountFromSession() {
        _showAuthCreateFromSession.value = false
    }

    fun createAccount(
        email: String,
        role: UserRole,
        password: String,
        shopName: String,
        onSuccess: (UserEntity) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val res = repo.createAccount(
                    email = email,
                    role = role,
                    password = password,
                    shopName = shopName,
                    actor = actor(),
                    languageCode = currentLanguage().code
                )
                if (_showAuthCreateFromSession.value) {
                    // Created from an existing Owner session: stay signed in or close modal
                    _showAuthCreateFromSession.value = false
                    emitMessage("${res.user.role} account created")
                } else {
                    _currentUser.value = res.user
                    _currentSession.value = res.session
                    _currentTab.value = MainTab.HOME
                    _moreRoute.value = MoreRoute.MENU
                    _lastInteractionUtc.value = System.currentTimeMillis()
                }
                if (res.recoveryKey != null) {
                    _pendingRecoveryKey.value = res.recoveryKey
                }
                onSuccess(res.user)
            } catch (e: Exception) {
                onError(e.message ?: "Could not create account")
            }
        }
    }

    fun loginWithRoleAndPassword(
        role: UserRole,
        password: String,
        selectedUserId: String? = null,
        onResult: (AuthResult) -> Unit
    ) {
        viewModelScope.launch {
            val res = repo.loginWithRoleAndPassword(role, password, selectedUserId)
            if (res is AuthResult.Success) {
                _currentUser.value = res.user
                _currentSession.value = res.session
                _currentTab.value = MainTab.HOME
                _moreRoute.value = MoreRoute.MENU
                _lastInteractionUtc.value = System.currentTimeMillis()
            }
            onResult(res)
        }
    }

    fun updateMyPin(newPin: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            try {
                val updated = repo.updateUserPin(user.id, newPin)
                _currentUser.value = updated
                onSuccess()
            } catch (e: Exception) {
                onError(e.message ?: "Failed to update PIN")
            }
        }
    }

    fun loginWithPin(username: String, pin: String, onResult: (AuthResult) -> Unit) {
        viewModelScope.launch {
            val res = repo.loginWithPin(username, pin)
            if (res is AuthResult.Success) {
                _currentUser.value = res.user
                _currentSession.value = res.session
                _currentTab.value = MainTab.HOME
                _moreRoute.value = MoreRoute.MENU
                _lastInteractionUtc.value = System.currentTimeMillis()
            }
            onResult(res)
        }
    }

    fun loginWithPassword(username: String, password: String, onResult: (AuthResult) -> Unit) {
        viewModelScope.launch {
            val res = repo.loginWithPassword(username, password)
            if (res is AuthResult.Success) {
                _currentUser.value = res.user
                _currentSession.value = res.session
                _currentTab.value = MainTab.HOME
                _moreRoute.value = MoreRoute.MENU
                _lastInteractionUtc.value = System.currentTimeMillis()
            }
            onResult(res)
        }
    }

    fun resetOwnerWithRecoveryKey(
        recoveryKey: String,
        newPassword: String,
        newPin: String,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val nextKey = repo.resetOwnerWithRecoveryKey(recoveryKey, newPassword, newPin)
                onSuccess(nextKey)
            } catch (e: Exception) {
                onError(e.message ?: "Recovery failed")
            }
        }
    }

    fun lockSession() {
        val sid = _currentSession.value?.id
        val user = _currentUser.value
        _currentUser.value = null
        _currentSession.value = null
        _showAuthCreateFromSession.value = false
        _authScreenMode.value = AuthScreenMode.LOGIN
        viewModelScope.launch {
            repo.logoutSession(sid, user?.id, user?.name)
        }
    }

    fun logout() = lockSession()

    fun switchAccount() = lockSession()

    fun toggleLanguageQuick() {
        val next = if (currentLanguage() == AppLanguage.BN) "en" else "bn"
        viewModelScope.launch { repo.updateLanguageQuick(next) }
    }

    // -------------------------------------------------------------------------
    // Cart & Billing
    // -------------------------------------------------------------------------

    fun addProductToCart(product: ProductEntity, unitCode: String) {
        val price = if (_wholesaleMode.value && product.wholesalePricePaisa > 0L) {
            product.wholesalePricePaisa
        } else {
            product.retailPricePaisa
        }
        val list = _cartItems.value.toMutableList()
        val idx = list.indexOfFirst { it.product.id == product.id }
        if (idx >= 0) {
            val cur = list[idx]
            list[idx] = cur.copy(qtyMilli = cur.qtyMilli + 1000L)
        } else {
            list.add(CartItemState(product = product, unitCode = unitCode, qtyMilli = 1000L, unitPricePaisa = price))
        }
        _cartItems.value = list
    }

    fun addByBarcode(barcode: String, onNotFound: () -> Unit) {
        viewModelScope.launch {
            val product = repo.findProductByBarcode(barcode)
            if (product != null) {
                val unitCode = units.value.firstOrNull { it.id == product.unitId }?.code ?: "pcs"
                addProductToCart(product, unitCode)
            } else {
                onNotFound()
            }
        }
    }

    fun updateCartItemQty(productId: String, qtyMilli: Long) {
        if (qtyMilli <= 0L) {
            _cartItems.value = _cartItems.value.filterNot { it.product.id == productId }
        } else {
            _cartItems.value = _cartItems.value.map {
                if (it.product.id == productId) it.copy(qtyMilli = qtyMilli) else it
            }
        }
    }

    fun updateCartItemDiscount(productId: String, type: DiscountType, value: Long) {
        _cartItems.value = _cartItems.value.map {
            if (it.product.id == productId) it.copy(discountType = type, discountValue = value) else it
        }
    }

    fun updateCartItemPrice(productId: String, unitPricePaisa: Long) {
        if (unitPricePaisa <= 0L) return
        _cartItems.value = _cartItems.value.map {
            if (it.product.id == productId) it.copy(unitPricePaisa = unitPricePaisa) else it
        }
    }

    fun setWholesaleMode(enabled: Boolean) {
        _wholesaleMode.value = enabled
        _cartItems.value = _cartItems.value.map { item ->
            val p = item.product
            val targetPrice = if (enabled && p.wholesalePricePaisa > 0L) p.wholesalePricePaisa else p.retailPricePaisa
            item.copy(unitPricePaisa = targetPrice)
        }
    }

    fun setSelectedCustomer(customerId: String?) {
        _selectedCustomerId.value = customerId
    }

    fun setBillDiscount(type: DiscountType, value: Long) {
        _billDiscountType.value = type
        _billDiscountValue.value = value
    }

    fun clearCart() {
        _cartItems.value = emptyList()
        _selectedCustomerId.value = null
        _billDiscountType.value = DiscountType.FIXED
        _billDiscountValue.value = 0L
        _resumedHeldSaleId.value = null
    }

    fun currentBillTotals(): Accounting.BillTotals {
        val s = settings.value ?: BusinessSettingsEntity()
        val items = _cartItems.value
        val mode = if (s.taxMode == "INCLUSIVE") TaxMode.INCLUSIVE else TaxMode.EXCLUSIVE
        return Accounting.calculateBillTotals(
            lineGrosses = items.map { it.lineGrossPaisa },
            lineDiscounts = items.map { it.lineDiscountPaisa },
            billDiscountType = _billDiscountType.value,
            billDiscountValue = _billDiscountValue.value,
            taxEnabled = s.taxEnabled,
            taxRateBps = s.taxRateBps,
            taxMode = mode,
            roundToWholeTaka = s.roundToWholeTaka
        )
    }

    fun checkoutSale(
        payments: List<PaymentAllocation>,
        notes: String,
        approverPin: String? = null,
        onRequireApproval: () -> Unit,
        onSuccess: (SaleDetailBundle) -> Unit,
        onError: (String) -> Unit
    ) {
        val act = actor() ?: return
        viewModelScope.launch {
            try {
                var approverId: String? = null
                if (!approverPin.isNullOrBlank()) {
                    val approver = repo.verifyApproverPin(approverPin)
                        ?: throw IllegalArgumentException("Invalid approver PIN")
                    approverId = approver.id
                }
                val draftLines = _cartItems.value.map {
                    SaleDraftLine(
                        productId = it.product.id,
                        productName = it.product.name,
                        unitCode = it.unitCode,
                        qtyMilli = it.qtyMilli,
                        unitPricePaisa = it.unitPricePaisa,
                        discountType = it.discountType,
                        discountValue = it.discountValue
                    )
                }
                val bundle = repo.completeSale(
                    actor = act,
                    lines = draftLines,
                    customerId = _selectedCustomerId.value,
                    billDiscountType = _billDiscountType.value,
                    billDiscountValue = _billDiscountValue.value,
                    payments = payments,
                    notes = notes,
                    approverId = approverId,
                    resumedHeldSaleId = _resumedHeldSaleId.value
                )
                clearCart()
                _completedInvoice.value = bundle
                onSuccess(bundle)
            } catch (e: com.example.core.PermissionDeniedException) {
                onRequireApproval()
            } catch (e: Exception) {
                onError(e.message ?: "Checkout failed")
            }
        }
    }

    fun holdCurrentCart(notes: String = "") {
        val act = actor() ?: return
        viewModelScope.launch {
            try {
                val draftLines = _cartItems.value.map {
                    SaleDraftLine(
                        productId = it.product.id,
                        productName = it.product.name,
                        unitCode = it.unitCode,
                        qtyMilli = it.qtyMilli,
                        unitPricePaisa = it.unitPricePaisa,
                        discountType = it.discountType,
                        discountValue = it.discountValue
                    )
                }
                repo.holdSale(act, draftLines, _selectedCustomerId.value, notes)
                clearCart()
                emitMessage("Bill held")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Could not hold bill")
            }
        }
    }

    fun resumeHeldSale(saleId: String) {
        viewModelScope.launch {
            val bundle = repo.getSaleBundle(saleId) ?: return@launch
            val prodMap = products.value.associateBy { it.id }
            val items = bundle.items.mapNotNull { si ->
                val prod = prodMap[si.productId] ?: return@mapNotNull null
                CartItemState(
                    product = prod,
                    unitCode = si.unitCodeSnapshot,
                    qtyMilli = si.qtyMilli,
                    unitPricePaisa = si.unitPricePaisa,
                    discountType = if (si.discountType == "PERCENT") DiscountType.PERCENT else DiscountType.FIXED,
                    discountValue = si.discountValue
                )
            }
            _cartItems.value = items
            _selectedCustomerId.value = bundle.sale.customerId
            _resumedHeldSaleId.value = saleId
            _currentTab.value = MainTab.SALES
        }
    }

    fun deleteHeldSale(saleId: String) {
        viewModelScope.launch { repo.deleteHeldSale(saleId) }
    }

    fun openSaleInvoice(saleId: String) {
        viewModelScope.launch {
            _completedInvoice.value = repo.getSaleBundle(saleId)
        }
    }

    fun dismissCompletedInvoice() {
        _completedInvoice.value = null
    }

    fun voidSale(saleId: String, reason: String, approverPin: String? = null, onDone: () -> Unit, onError: (String) -> Unit) {
        val act = actor() ?: return
        viewModelScope.launch {
            try {
                val approverId = if (!approverPin.isNullOrBlank()) {
                    repo.verifyApproverPin(approverPin)?.id ?: error("Invalid approver PIN")
                } else null
                repo.voidSale(act, saleId, reason, approverId)
                _completedInvoice.value = repo.getSaleBundle(saleId)
                emitMessage("Sale voided")
                onDone()
            } catch (e: Exception) {
                onError(e.message ?: "Void failed")
            }
        }
    }

    fun returnSaleItems(
        saleId: String,
        returnQtyByItemId: Map<String, Long>,
        reason: String,
        approverPin: String? = null,
        onDone: () -> Unit,
        onError: (String) -> Unit
    ) {
        val act = actor() ?: return
        viewModelScope.launch {
            try {
                val approverId = if (!approverPin.isNullOrBlank()) {
                    repo.verifyApproverPin(approverPin)?.id ?: error("Invalid approver PIN")
                } else null
                repo.returnSaleItems(act, saleId, returnQtyByItemId, reason, approverId)
                _completedInvoice.value = repo.getSaleBundle(saleId)
                emitMessage("Return recorded")
                onDone()
            } catch (e: Exception) {
                onError(e.message ?: "Return failed")
            }
        }
    }

    // -------------------------------------------------------------------------
    // Products, Categories, Units, Stock, CSV Import
    // -------------------------------------------------------------------------

    fun saveProduct(
        existingId: String?,
        name: String,
        sku: String,
        barcode: String,
        secondaryBarcode: String,
        categoryId: String?,
        unitId: String,
        costPaisa: Long,
        retailPricePaisa: Long,
        wholesalePricePaisa: Long,
        minStockMilli: Long,
        openingStockMilli: Long,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val act = actor() ?: return
        viewModelScope.launch {
            try {
                repo.saveProduct(
                    act, existingId, name, sku, barcode, secondaryBarcode,
                    categoryId, unitId, costPaisa, retailPricePaisa, wholesalePricePaisa,
                    minStockMilli, openingStockMilli
                )
                onSuccess()
            } catch (e: Exception) {
                onError(e.message ?: "Could not save product")
            }
        }
    }

    fun toggleProductArchived(product: ProductEntity) {
        val act = actor() ?: return
        viewModelScope.launch {
            try {
                repo.toggleProductArchived(act, product)
            } catch (e: Exception) {
                emitMessage(e.message ?: "Action denied")
            }
        }
    }

    fun saveCategory(nameBn: String, nameEn: String) {
        val act = actor() ?: return
        viewModelScope.launch {
            try {
                repo.saveCategory(act, nameBn, nameEn)
                emitMessage("Category saved")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Failed")
            }
        }
    }

    fun saveUnit(code: String, nameBn: String, nameEn: String, baseFactorMilli: Long) {
        val act = actor() ?: return
        viewModelScope.launch {
            try {
                repo.saveUnit(act, code, nameBn, nameEn, baseFactorMilli)
                emitMessage("Unit saved")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Failed")
            }
        }
    }

    fun adjustStock(
        productId: String,
        type: String,
        qtyMilli: Long,
        isAbsolute: Boolean,
        note: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val act = actor() ?: return
        viewModelScope.launch {
            try {
                repo.adjustStock(act, productId, type, qtyMilli, isAbsolute, note)
                onSuccess()
            } catch (e: Exception) {
                onError(e.message ?: "Stock adjustment failed")
            }
        }
    }

    fun observeStockMovements(productId: String): Flow<List<StockMovementEntity>> =
        repo.observeStockMovementsForProduct(productId)

    suspend fun parseCsvPreview(csvText: String): List<ExportUtils.CsvImportRow> {
        val existingBarcodes = repo.getAllBarcodes()
        return withContext(Dispatchers.Default) {
            ExportUtils.parseCsvProducts(csvText, existingBarcodes)
        }
    }

    fun importCsvRows(rows: List<ExportUtils.CsvImportRow>, onDone: (Int) -> Unit, onError: (String) -> Unit) {
        val act = actor() ?: return
        viewModelScope.launch {
            try {
                val count = repo.importProductsAtomically(act, rows)
                onDone(count)
            } catch (e: Exception) {
                onError(e.message ?: "CSV import failed")
            }
        }
    }

    // -------------------------------------------------------------------------
    // Ledger & Purchases & Expenses & Day Closing
    // -------------------------------------------------------------------------

    fun observeLedger(partyId: String): Flow<List<LedgerTransactionEntity>> =
        repo.observeLedgerForParty(partyId)

    fun saveParty(
        existingId: String?,
        type: String,
        name: String,
        phone: String,
        address: String,
        openingBalancePaisa: Long,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val act = actor() ?: return
        viewModelScope.launch {
            try {
                repo.saveParty(act, existingId, type, name, phone, address, openingBalancePaisa)
                onSuccess()
            } catch (e: Exception) {
                onError(e.message ?: "Failed")
            }
        }
    }

    fun recordPartyPayment(
        partyId: String,
        amountPaisa: Long,
        method: String,
        note: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val act = actor() ?: return
        viewModelScope.launch {
            try {
                repo.recordPartyPayment(act, partyId, amountPaisa, method, note)
                onSuccess()
            } catch (e: Exception) {
                onError(e.message ?: "Failed")
            }
        }
    }

    fun createPurchase(
        supplierId: String?,
        lines: List<PurchaseDraftLine>,
        paidPaisa: Long,
        method: String,
        notes: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val act = actor() ?: return
        viewModelScope.launch {
            try {
                repo.createPurchase(act, supplierId, lines, paidPaisa, method, notes)
                onSuccess()
            } catch (e: Exception) {
                onError(e.message ?: "Purchase failed")
            }
        }
    }

    fun saveExpense(
        existingId: String?,
        category: String,
        title: String,
        amountPaisa: Long,
        method: String,
        note: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val act = actor() ?: return
        viewModelScope.launch {
            try {
                repo.saveExpense(act, existingId, category, title, amountPaisa, method, note)
                onSuccess()
            } catch (e: Exception) {
                onError(e.message ?: "Failed")
            }
        }
    }

    fun refreshLiveCashSummary() {
        viewModelScope.launch {
            val open = cashSessions.value.firstOrNull { it.status == "OPEN" }
            _liveCashSummary.value = open?.let { repo.calculateLiveCashSummary(it) }
        }
    }

    fun openCashSession(openingCashPaisa: Long, notes: String, onError: (String) -> Unit) {
        val act = actor() ?: return
        viewModelScope.launch {
            try {
                repo.openCashSession(act, openingCashPaisa, notes)
                refreshLiveCashSummary()
                emitMessage("Cash session opened")
            } catch (e: Exception) {
                onError(e.message ?: "Failed")
            }
        }
    }

    fun closeCashSession(session: CashSessionEntity, countedCashPaisa: Long, notes: String, onDone: () -> Unit, onError: (String) -> Unit) {
        val act = actor() ?: return
        viewModelScope.launch {
            try {
                repo.closeCashSession(act, session, countedCashPaisa, notes)
                _liveCashSummary.value = null
                onDone()
            } catch (e: Exception) {
                onError(e.message ?: "Failed")
            }
        }
    }

    // -------------------------------------------------------------------------
    // Users, Settings, Encrypted Backup
    // -------------------------------------------------------------------------

    fun saveUser(
        existingId: String?,
        name: String,
        username: String,
        role: UserRole,
        password: String?,
        pin: String?,
        maxDiscountBps: Int,
        canSeeCostProfit: Boolean,
        active: Boolean,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val act = actor() ?: return
        viewModelScope.launch {
            try {
                repo.saveUser(act, existingId, name, username, role, password, pin, maxDiscountBps, canSeeCostProfit, active)
                onSuccess()
            } catch (e: Exception) {
                onError(e.message ?: "Failed")
            }
        }
    }

    fun updateSettings(updated: BusinessSettingsEntity, onSuccess: () -> Unit = {}) {
        val act = actor() ?: return
        viewModelScope.launch {
            try {
                repo.updateSettings(act, updated)
                onSuccess()
            } catch (e: Exception) {
                emitMessage(e.message ?: "Permission denied")
            }
        }
    }

    fun createAndWriteBackup(
        context: Context,
        targetUri: Uri,
        fileName: String,
        password: String,
        onDone: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                if (!can(PosPermission.MANAGE_USERS_SETTINGS_BACKUP)) {
                    throw SecurityException("Owner permission required")
                }
                val result = repo.backupManager.createEncryptedSnapshot(password)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(targetUri)?.use { out ->
                        out.write(result.encryptedBytes)
                    } ?: error("Could not open selected destination")
                }
                repo.recordBackupMetadata(fileName, result.sizeBytes, result.sha256, externalSaved = true)
                onDone("Backup saved (${result.recordCount} records, ${result.sizeBytes / 1024 + 1} KB)")
            } catch (e: Exception) {
                onError(e.message ?: "Backup failed")
            }
        }
    }

    fun restoreFromUri(
        context: Context,
        sourceUri: Uri,
        password: String,
        onDone: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val act = actor() ?: return
        viewModelScope.launch {
            try {
                if (!can(PosPermission.MANAGE_USERS_SETTINGS_BACKUP)) {
                    throw SecurityException("Owner permission required")
                }
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                        ?: error("Could not read selected file")
                }
                val summary = repo.backupManager.restoreFromEncryptedSnapshot(bytes, password, act.userId, act.name)
                onDone("Restored ${summary.productCount} products, ${summary.saleCount} sales, ${summary.partyCount} parties")
            } catch (e: Exception) {
                onError(e.message ?: "Restore failed")
            }
        }
    }
}
