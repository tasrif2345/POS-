package com.example.data

import android.content.Context
import androidx.room.withTransaction
import com.example.core.Accounting
import com.example.core.DiscountType
import com.example.core.ExportUtils
import com.example.core.PermissionPolicy
import com.example.core.PosPermission
import com.example.core.RoleActor
import com.example.core.Security
import com.example.core.TaxMode
import com.example.core.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.UUID

sealed class AuthResult {
    data class Success(
        val user: UserEntity,
        val session: SessionEntity? = null,
        val rawSessionToken: String? = null
    ) : AuthResult()
    data class DisambiguationRequired(val candidates: List<UserEntity>) : AuthResult()
    data class LockedOut(val remainingSeconds: Long) : AuthResult()
    data class Failed(val message: String, val attemptsLeft: Int) : AuthResult()
}

data class RegistrationResult(
    val user: UserEntity,
    val recoveryKey: String?,
    val session: SessionEntity,
    val rawSessionToken: String
)

data class SaleDraftLine(
    val productId: String,
    val productName: String,
    val unitCode: String,
    val qtyMilli: Long,
    val unitPricePaisa: Long,
    val discountType: DiscountType = DiscountType.FIXED,
    val discountValue: Long = 0L
)

data class PaymentAllocation(
    val method: String,
    val amountPaisa: Long,
    val reference: String = ""
)

data class PurchaseDraftLine(
    val productId: String,
    val qtyMilli: Long,
    val unitCostPaisa: Long
)

data class SaleDetailBundle(
    val sale: SaleEntity,
    val items: List<SaleItemEntity>,
    val payments: List<SalePaymentEntity>
)

data class LiveCashSummary(
    val session: CashSessionEntity,
    val cashSalesPaisa: Long,
    val cashCollectionsPaisa: Long,
    val cashExpensesPaisa: Long,
    val cashSupplierPaymentsPaisa: Long,
    val expectedCashPaisa: Long
)

class PosRepository(
    context: Context,
    private val db: PosDatabase = PosDatabase.getInstance(context)
) {
    private val dao = db.posDao()
    val backupManager = BackupManager(context.applicationContext, db, dao)

    val settingsFlow: Flow<BusinessSettingsEntity?> = dao.observeSettings()
    val usersFlow: Flow<List<UserEntity>> = dao.observeUsers()
    val categoriesFlow: Flow<List<CategoryEntity>> = dao.observeActiveCategories()
    val unitsFlow: Flow<List<UnitEntity>> = dao.observeActiveUnits()
    val productsFlow: Flow<List<ProductEntity>> = dao.observeAllProducts()
    val partiesFlow: Flow<List<PartyEntity>> = dao.observeActiveParties()
    val salesFlow: Flow<List<SaleEntity>> = dao.observeSales()
    val allSaleItemsFlow: Flow<List<SaleItemEntity>> = dao.observeAllSaleItems()
    val allSalePaymentsFlow: Flow<List<SalePaymentEntity>> = dao.observeAllSalePayments()
    val purchasesFlow: Flow<List<PurchaseEntity>> = dao.observePurchases()
    val stockMovementsFlow: Flow<List<StockMovementEntity>> = dao.observeRecentStockMovements()
    val ledgerFlow: Flow<List<LedgerTransactionEntity>> = dao.observeAllLedgerTransactions()
    val expensesFlow: Flow<List<ExpenseEntity>> = dao.observeExpenses()
    val cashSessionsFlow: Flow<List<CashSessionEntity>> = dao.observeCashSessions()
    val auditLogsFlow: Flow<List<AuditLogEntity>> = dao.observeAuditLogs()
    val backupRecordsFlow: Flow<List<BackupRecordEntity>> = dao.observeBackupRecords()
    val sessionsFlow: Flow<List<SessionEntity>> = dao.observeSessions()
    val authAttemptsFlow: Flow<List<AuthAttemptEntity>> = dao.observeAuthAttempts()

    private val sessionTtlMs = 12L * 60L * 60L * 1000L // 12 hours
    private val appContext = context.applicationContext

    fun observeLedgerForParty(partyId: String): Flow<List<LedgerTransactionEntity>> =
        dao.observeLedgerForParty(partyId)

    fun observeStockMovementsForProduct(productId: String): Flow<List<StockMovementEntity>> =
        dao.observeStockMovementsForProduct(productId)

    fun UserEntity.toActor(): RoleActor = RoleActor(
        userId = id,
        name = name,
        role = UserRole.valueOf(role),
        maxDiscountBps = maxDiscountBps,
        canSeeCostProfit = canSeeCostProfit
    )

    // -------------------------------------------------------------------------
    // Setup & Authentication
    // -------------------------------------------------------------------------

    suspend fun completeOwnerSetup(
        shopName: String,
        ownerName: String,
        phone: String,
        address: String,
        username: String,
        password: String,
        pin: String,
        languageCode: String,
        loadStarterCatalog: Boolean
    ): Pair<UserEntity, String> = withContext(Dispatchers.IO) {
        require(shopName.isNotBlank()) { "Shop name is required" }
        require(ownerName.isNotBlank()) { "Owner name is required" }
        require(username.isNotBlank()) { "Username is required" }
        require(password.length >= 4) { "Password must be at least 4 characters" }
        val cleanPin = Accounting.normalizeDigits(pin)
        require(cleanPin.length in 4..6 && cleanPin.all { it.isDigit() }) { "PIN must be 4-6 digits" }

        val recoveryKey = Security.generateRecoveryKey()
        val pwHash = Security.hashSecret(password)
        val pinHash = Security.hashSecret(cleanPin)
        val recHash = Security.hashSecret(Security.normalizeRecoveryKey(recoveryKey))

        val owner = UserEntity(
            id = UUID.randomUUID().toString(),
            name = ownerName.trim(),
            username = username.trim().lowercase(),
            role = UserRole.OWNER.name,
            passwordHash = pwHash.hashBase64,
            passwordSalt = pwHash.saltBase64,
            pinHash = pinHash.hashBase64,
            pinSalt = pinHash.saltBase64,
            recoveryKeyHash = recHash.hashBase64,
            recoveryKeySalt = recHash.saltBase64,
            maxDiscountBps = 10000,
            canSeeCostProfit = true
        )

        val settings = BusinessSettingsEntity(
            id = "default",
            shopName = shopName.trim(),
            ownerName = ownerName.trim(),
            phone = phone.trim(),
            address = address.trim(),
            languageCode = languageCode,
            receiptFooter = if (languageCode == "en") "Thank you for shopping with us!" else "ধন্যবাদ! আবার আসবেন।",
            setupCompleted = true,
            updatedAtUtc = System.currentTimeMillis()
        )

        db.withTransaction {
            dao.upsertSettings(settings)
            dao.upsertUser(owner)
            seedDefaultUnitsAndCategories()
            if (loadStarterCatalog) {
                seedOptionalGroceryCatalog(owner.id)
            }
            dao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    action = "OWNER_SETUP_COMPLETED",
                    actorUserId = owner.id,
                    actorNameSnapshot = owner.name,
                    entityType = "USER",
                    entityId = owner.id,
                    summary = "Shop '$shopName' initialized offline"
                )
            )
        }
        owner to recoveryKey
    }

    /**
     * Complete offline Create Account flow matching the 4 required fields:
     * 1. Email Address (unique, normalized lowercase)
     * 2. User Role (OWNER / MANAGER / CASHIER — OWNER strictly restricted to initial setup or authorized Owner)
     * 3. Password (hashed with Argon2id)
     * 4. Shop Name
     */
    suspend fun createAccount(
        email: String,
        role: UserRole,
        password: String,
        shopName: String,
        actor: RoleActor? = null,
        languageCode: String = "bn"
    ): RegistrationResult = withContext(Dispatchers.IO) {
        val cleanEmail = Security.normalizeEmail(email)
        require(Security.isValidEmail(cleanEmail)) { "Please enter a valid email address" }
        require(password.length >= 6) { "Password must be at least 6 characters" }
        val cleanShop = shopName.trim()
        require(cleanShop.isNotBlank()) { "Shop name is required" }

        val ownerCount = dao.countActiveOwners()
        val ownerAlreadyExists = ownerCount > 0
        PermissionPolicy.requireCanAssignRole(role, actor, ownerAlreadyExists)

        val existingByEmail = dao.getUserByEmail(cleanEmail)
        require(existingByEmail == null) { "An account with this email already exists" }

        val derivedName = cleanEmail.substringBefore('@')
            .replace('.', ' ')
            .replace('_', ' ')
            .split(' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
            .ifBlank { role.name.lowercase().replaceFirstChar { it.uppercase() } }

        // Ensure unique username derived from email local part
        var candidateUsername = cleanEmail.substringBefore('@').lowercase().replace(Regex("[^a-z0-9._-]"), "")
        if (candidateUsername.isBlank()) candidateUsername = role.name.lowercase()
        var uniqueUsername = candidateUsername
        var suffix = 1
        while (dao.getUserByUsername(uniqueUsername) != null) {
            uniqueUsername = "${candidateUsername}_$suffix"
            suffix++
        }

        val now = System.currentTimeMillis()
        val isInitialOwnerSetup = !ownerAlreadyExists && role == UserRole.OWNER
        val recoveryKey = if (isInitialOwnerSetup) Security.generateRecoveryKey() else null
        val pwHash = Security.hashSecret(password)
        val recHash = recoveryKey?.let { Security.hashSecret(Security.normalizeRecoveryKey(it)) }

        val newUser = UserEntity(
            id = UUID.randomUUID().toString(),
            name = derivedName,
            username = uniqueUsername,
            email = cleanEmail,
            shopName = cleanShop,
            role = role.name,
            passwordHash = pwHash.hashBase64,
            passwordSalt = pwHash.saltBase64,
            pinHash = "",
            pinSalt = "",
            recoveryKeyHash = recHash?.hashBase64,
            recoveryKeySalt = recHash?.saltBase64,
            maxDiscountBps = when (role) {
                UserRole.OWNER -> 10000
                UserRole.MANAGER -> 2500
                UserRole.CASHIER -> 500
            },
            canSeeCostProfit = role == UserRole.OWNER,
            active = true,
            lastLoginAtUtc = now,
            createdAtUtc = now,
            updatedAtUtc = now
        )

        val rawToken = Security.generateSessionToken()
        val session = SessionEntity(
            id = UUID.randomUUID().toString(),
            userId = newUser.id,
            role = newUser.role,
            tokenHash = Security.sha256Hex(rawToken),
            issuedAtUtc = now,
            expiresAtUtc = now + sessionTtlMs,
            active = true
        )

        db.withTransaction {
            val currentSettings = dao.getSettings()
            if (currentSettings == null || !currentSettings.setupCompleted) {
                dao.upsertSettings(
                    BusinessSettingsEntity(
                        id = "default",
                        shopName = cleanShop,
                        ownerName = if (role == UserRole.OWNER) derivedName else currentSettings?.ownerName.orEmpty(),
                        languageCode = languageCode,
                        receiptFooter = if (languageCode == "en") "Thank you for shopping with us!" else "ধন্যবাদ! আবার আসবেন।",
                        setupCompleted = true,
                        updatedAtUtc = now
                    )
                )
                seedDefaultUnitsAndCategories()
            } else if (role == UserRole.OWNER) {
                dao.upsertSettings(currentSettings.copy(shopName = cleanShop, updatedAtUtc = now))
            }

            dao.upsertUser(newUser)
            dao.revokeAllActiveSessions(now)
            dao.upsertSession(session)
            dao.insertAuthAttempt(
                AuthAttemptEntity(
                    id = UUID.randomUUID().toString(),
                    userId = newUser.id,
                    roleAttempted = role.name,
                    emailAttempted = cleanEmail,
                    method = "REGISTER",
                    success = true,
                    reason = if (isInitialOwnerSetup) "Initial Owner setup" else "Offline account created",
                    createdAtUtc = now
                )
            )
            dao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    action = if (isInitialOwnerSetup) "OWNER_SETUP_COMPLETED" else "ACCOUNT_CREATED",
                    actorUserId = actor?.userId ?: newUser.id,
                    actorNameSnapshot = actor?.name ?: newUser.name,
                    entityType = "USER",
                    entityId = newUser.id,
                    summary = "Registered ${role.name} account ($cleanEmail) for shop '$cleanShop'"
                )
            )
        }

        persistSealedSession(session, rawToken)
        RegistrationResult(newUser, recoveryKey, session, rawToken)
    }

    suspend fun ownerAccountExists(): Boolean = withContext(Dispatchers.IO) {
        dao.countActiveOwners() > 0
    }

    private suspend fun seedDefaultUnitsAndCategories() {
        val units = listOf(
            UnitEntity(id = "unit-pcs", code = "pcs", nameBn = "পিস", nameEn = "Piece", baseFactorMilli = 1000L),
            UnitEntity(id = "unit-kg", code = "kg", nameBn = "কেজি", nameEn = "Kilogram", baseFactorMilli = 1000L),
            UnitEntity(id = "unit-gm", code = "gm", nameBn = "গ্রাম", nameEn = "Gram", baseFactorMilli = 1L),
            UnitEntity(id = "unit-ltr", code = "ltr", nameBn = "লিটার", nameEn = "Litre", baseFactorMilli = 1000L),
            UnitEntity(id = "unit-box", code = "box", nameBn = "বক্স", nameEn = "Box", baseFactorMilli = 1000L),
            UnitEntity(id = "unit-dzn", code = "dzn", nameBn = "ডজন", nameEn = "Dozen", baseFactorMilli = 12000L)
        )
        dao.insertUnits(units)
        val categories = listOf(
            CategoryEntity(id = "cat-general", nameBn = "সাধারণ পণ্য", nameEn = "General"),
            CategoryEntity(id = "cat-grocery", nameBn = "মুদি ও খাদ্য", nameEn = "Grocery"),
            CategoryEntity(id = "cat-beverages", nameBn = "পানীয়", nameEn = "Beverages"),
            CategoryEntity(id = "cat-stationery", nameBn = "স্টেশনারি", nameEn = "Stationery"),
            CategoryEntity(id = "cat-hardware", nameBn = "হার্ডওয়্যার", nameEn = "Hardware")
        )
        dao.insertCategories(categories)
    }

    private suspend fun seedOptionalGroceryCatalog(ownerId: String) {
        val now = System.currentTimeMillis()
        val starters = listOf(
            ProductEntity(
                id = UUID.randomUUID().toString(), name = "মিনিকেট চাল (৫ কেজি)", sku = "RICE-5KG",
                categoryId = "cat-grocery", barcode = "8941100001015", unitId = "unit-pcs",
                costPaisa = 35500L, retailPricePaisa = 39500L, wholesalePricePaisa = 38000L,
                stockQtyMilli = 24000L, minStockMilli = 5000L, createdAtUtc = now, updatedAtUtc = now
            ),
            ProductEntity(
                id = UUID.randomUUID().toString(), name = "সয়াবিন তেল (১ লিটার)", sku = "OIL-1L",
                categoryId = "cat-grocery", barcode = "8941100001022", unitId = "unit-ltr",
                costPaisa = 16200L, retailPricePaisa = 17500L, wholesalePricePaisa = 17000L,
                stockQtyMilli = 36000L, minStockMilli = 8000L, createdAtUtc = now, updatedAtUtc = now
            ),
            ProductEntity(
                id = UUID.randomUUID().toString(), name = "লাল চিনি", sku = "SUGAR-1KG",
                categoryId = "cat-grocery", barcode = "8941100001039", unitId = "unit-kg",
                costPaisa = 12200L, retailPricePaisa = 13500L, wholesalePricePaisa = 13000L,
                stockQtyMilli = 18000L, minStockMilli = 6000L, createdAtUtc = now, updatedAtUtc = now
            ),
            ProductEntity(
                id = UUID.randomUUID().toString(), name = "মসুর ডাল (দেশি)", sku = "DAL-1KG",
                categoryId = "cat-grocery", barcode = "8941100001046", unitId = "unit-kg",
                costPaisa = 13000L, retailPricePaisa = 14800L, wholesalePricePaisa = 14200L,
                stockQtyMilli = 4000L, minStockMilli = 5000L, createdAtUtc = now, updatedAtUtc = now
            ),
            ProductEntity(
                id = UUID.randomUUID().toString(), name = "মিনারেল ওয়াটার (৫০০ মি.লি.)", sku = "WTR-500",
                categoryId = "cat-beverages", barcode = "8941100002012", unitId = "unit-pcs",
                costPaisa = 1400L, retailPricePaisa = 2000L, wholesalePricePaisa = 1700L,
                stockQtyMilli = 60000L, minStockMilli = 12000L, createdAtUtc = now, updatedAtUtc = now
            ),
            ProductEntity(
                id = UUID.randomUUID().toString(), name = "বলপেন (কালো)", sku = "PEN-BLK",
                categoryId = "cat-stationery", barcode = "8941100003019", unitId = "unit-pcs",
                costPaisa = 400L, retailPricePaisa = 600L, wholesalePricePaisa = 500L,
                stockQtyMilli = 120000L, minStockMilli = 20000L, createdAtUtc = now, updatedAtUtc = now
            )
        )
        dao.insertProducts(starters)
        starters.forEach { p ->
            dao.insertStockMovement(
                StockMovementEntity(
                    id = UUID.randomUUID().toString(),
                    productId = p.id,
                    productNameSnapshot = p.name,
                    type = "OPENING",
                    deltaQtyMilli = p.stockQtyMilli,
                    balanceAfterMilli = p.stockQtyMilli,
                    unitCostPaisa = p.costPaisa,
                    note = "Starter catalog opening stock",
                    actorUserId = ownerId,
                    createdAtUtc = now
                )
            )
        }
    }

    /**
     * Authenticates a user using ONLY Role + Password (matching the Loos POS Login UI).
     * Never silently authenticates the wrong user: if multiple accounts share the same
     * role and password, returns [AuthResult.DisambiguationRequired].
     */
    suspend fun loginWithRoleAndPassword(
        role: UserRole,
        password: String,
        selectedUserId: String? = null
    ): AuthResult = withContext(Dispatchers.IO) {
        if (password.isEmpty()) return@withContext AuthResult.Failed("Password is required", 0)
        val now = System.currentTimeMillis()
        val roleUsers = dao.getUsersByRole(role.name)
        val candidates = if (selectedUserId != null) {
            roleUsers.filter { it.id == selectedUserId }
        } else {
            roleUsers
        }

        if (candidates.isEmpty()) {
            dao.insertAuthAttempt(
                AuthAttemptEntity(
                    id = UUID.randomUUID().toString(),
                    roleAttempted = role.name,
                    method = "PASSWORD",
                    success = false,
                    reason = "No account registered for role",
                    createdAtUtc = now
                )
            )
            return@withContext AuthResult.Failed("No account registered for role ${role.name}", 0)
        }

        val activeCandidates = candidates.filter { it.active }
        if (activeCandidates.isEmpty()) {
            dao.insertAuthAttempt(
                AuthAttemptEntity(
                    id = UUID.randomUUID().toString(),
                    userId = candidates.first().id,
                    roleAttempted = role.name,
                    method = "PASSWORD",
                    success = false,
                    reason = "Account disabled",
                    createdAtUtc = now
                )
            )
            return@withContext AuthResult.Failed("Account is disabled", 0)
        }

        val unlocked = activeCandidates.filter { it.lockedUntilUtc <= now }
        if (unlocked.isEmpty()) {
            val soonest = activeCandidates.minOf { it.lockedUntilUtc }
            val remSec = ((soonest - now) / 1000L) + 1L
            return@withContext AuthResult.LockedOut(remSec)
        }

        val matches = unlocked.filter { user ->
            Security.verifySecret(password, user.passwordHash, user.passwordSalt)
        }

        if (matches.size == 1) {
            return@withContext finalizeAuthenticatedLogin(matches.first(), password, method = "PASSWORD")
        }

        if (matches.size > 1) {
            return@withContext AuthResult.DisambiguationRequired(matches)
        }

        // No matching password: increment failed attempts & enforce lockout
        val maxAttempts = 5
        var minAttemptsLeft = maxAttempts
        var triggeredLockout = false
        db.withTransaction {
            unlocked.forEach { user ->
                val nextAttempts = user.failedAttempts + 1
                val lockedUntil = if (nextAttempts >= maxAttempts) now + 30_000L else 0L
                if (lockedUntil > 0L) {
                    triggeredLockout = true
                    minAttemptsLeft = 0
                } else {
                    minAttemptsLeft = minAttemptsLeft.coerceAtMost(maxAttempts - nextAttempts)
                }
                dao.upsertUser(
                    user.copy(
                        failedAttempts = if (lockedUntil > 0L) 0 else nextAttempts,
                        lockedUntilUtc = lockedUntil,
                        updatedAtUtc = now
                    )
                )
                dao.insertAuthAttempt(
                    AuthAttemptEntity(
                        id = UUID.randomUUID().toString(),
                        userId = user.id,
                        roleAttempted = role.name,
                        emailAttempted = user.email.orEmpty(),
                        method = "PASSWORD",
                        success = false,
                        reason = if (lockedUntil > 0L) "Locked out" else "Incorrect password",
                        createdAtUtc = now
                    )
                )
            }
            dao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    action = "LOGIN_FAILED",
                    actorUserId = unlocked.first().id,
                    actorNameSnapshot = unlocked.first().name,
                    entityType = "USER",
                    entityId = role.name,
                    summary = "Failed ${role.name} password login"
                )
            )
        }
        return@withContext if (triggeredLockout) {
            AuthResult.LockedOut(30L)
        } else {
            AuthResult.Failed("Incorrect password", minAttemptsLeft)
        }
    }

    private suspend fun finalizeAuthenticatedLogin(
        user: UserEntity,
        rawPasswordForUpgrade: String?,
        method: String
    ): AuthResult.Success {
        val now = System.currentTimeMillis()
        val upgradedPw = if (rawPasswordForUpgrade != null && !Security.isArgon2idHash(user.passwordHash)) {
            Security.hashSecret(rawPasswordForUpgrade)
        } else null

        val updatedUser = user.copy(
            passwordHash = upgradedPw?.hashBase64 ?: user.passwordHash,
            passwordSalt = upgradedPw?.saltBase64 ?: user.passwordSalt,
            failedAttempts = 0,
            lockedUntilUtc = 0L,
            lastLoginAtUtc = now,
            updatedAtUtc = now
        )

        val rawToken = Security.generateSessionToken()
        val session = SessionEntity(
            id = UUID.randomUUID().toString(),
            userId = updatedUser.id,
            role = updatedUser.role,
            tokenHash = Security.sha256Hex(rawToken),
            issuedAtUtc = now,
            expiresAtUtc = now + sessionTtlMs,
            active = true
        )

        db.withTransaction {
            dao.upsertUser(updatedUser)
            dao.revokeAllActiveSessions(now)
            dao.upsertSession(session)
            dao.insertAuthAttempt(
                AuthAttemptEntity(
                    id = UUID.randomUUID().toString(),
                    userId = updatedUser.id,
                    roleAttempted = updatedUser.role,
                    emailAttempted = updatedUser.email.orEmpty(),
                    method = method,
                    success = true,
                    reason = if (upgradedPw != null) "Authenticated (upgraded to Argon2id)" else "Authenticated",
                    createdAtUtc = now
                )
            )
            dao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    action = "LOGIN_SUCCESS",
                    actorUserId = updatedUser.id,
                    actorNameSnapshot = updatedUser.name,
                    entityType = "SESSION",
                    entityId = session.id,
                    summary = "${updatedUser.role} signed in via $method"
                )
            )
        }

        persistSealedSession(session, rawToken)
        return AuthResult.Success(updatedUser, session, rawToken)
    }

    private fun persistSealedSession(session: SessionEntity, rawToken: String) {
        val json = org.json.JSONObject().apply {
            put("sessionId", session.id)
            put("userId", session.userId)
            put("role", session.role)
            put("token", rawToken)
            put("expiresAtUtc", session.expiresAtUtc)
        }.toString()
        runCatching { Security.saveEncryptedSession(appContext, json) }
    }

    suspend fun restoreActiveSession(): Pair<UserEntity, SessionEntity>? = withContext(Dispatchers.IO) {
        val sealedJson = runCatching { Security.readEncryptedSession(appContext) }.getOrNull() ?: return@withContext null
        val obj = runCatching { org.json.JSONObject(sealedJson) }.getOrNull() ?: return@withContext null
        val token = obj.optString("token", "")
        if (token.isBlank()) return@withContext null
        val tokenHash = Security.sha256Hex(token)
        val session = dao.getActiveSessionByTokenHash(tokenHash) ?: return@withContext null
        val now = System.currentTimeMillis()
        if (!session.active || session.expiresAtUtc <= now) {
            dao.revokeSessionById(session.id, now)
            Security.clearEncryptedSession(appContext)
            return@withContext null
        }
        val user = dao.getUserById(session.userId) ?: return@withContext null
        if (!user.active) {
            dao.revokeSessionById(session.id, now)
            Security.clearEncryptedSession(appContext)
            return@withContext null
        }
        user to session
    }

    suspend fun logoutSession(sessionId: String?, actorUserId: String?, actorName: String?) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            if (sessionId != null) {
                dao.revokeSessionById(sessionId, now)
            } else {
                dao.revokeAllActiveSessions(now)
            }
            if (actorUserId != null) {
                dao.insertAuditLog(
                    AuditLogEntity(
                        id = UUID.randomUUID().toString(),
                        action = "LOGOUT",
                        actorUserId = actorUserId,
                        actorNameSnapshot = actorName.orEmpty(),
                        entityType = "SESSION",
                        entityId = sessionId.orEmpty(),
                        summary = "User signed out and session invalidated"
                    )
                )
            }
        }
        runCatching { Security.clearEncryptedSession(appContext) }
    }

    suspend fun updateUserPin(userId: String, newPin: String): UserEntity = withContext(Dispatchers.IO) {
        val clean = Accounting.normalizeDigits(newPin)
        require(clean.length in 4..6 && clean.all { it.isDigit() }) { "PIN must be 4-6 digits" }
        val user = dao.getUserById(userId) ?: error("User not found")
        val pinHash = Security.hashSecret(clean)
        val updated = user.copy(
            pinHash = pinHash.hashBase64,
            pinSalt = pinHash.saltBase64,
            updatedAtUtc = System.currentTimeMillis()
        )
        dao.upsertUser(updated)
        updated
    }

    suspend fun loginWithPin(username: String, rawPin: String): AuthResult = withContext(Dispatchers.IO) {
        val user = dao.getUserByUsername(username.trim().lowercase())
            ?: return@withContext AuthResult.Failed("Account not found", 0)
        verifyUserCredential(user, Accounting.normalizeDigits(rawPin), isPin = true)
    }

    suspend fun loginWithPassword(username: String, password: String): AuthResult = withContext(Dispatchers.IO) {
        val user = dao.getUserByUsername(username.trim().lowercase())
            ?: return@withContext AuthResult.Failed("Account not found", 0)
        verifyUserCredential(user, password, isPin = false)
    }

    private suspend fun verifyUserCredential(user: UserEntity, secret: String, isPin: Boolean): AuthResult {
        if (!user.active) return AuthResult.Failed("Account disabled", 0)
        val now = System.currentTimeMillis()
        if (user.lockedUntilUtc > now) {
            return AuthResult.LockedOut(((user.lockedUntilUtc - now) / 1000L) + 1L)
        }
        val valid = if (isPin) {
            user.pinHash.isNotEmpty() && Security.verifySecret(secret, user.pinHash, user.pinSalt)
        } else {
            Security.verifySecret(secret, user.passwordHash, user.passwordSalt)
        }
        if (valid) {
            return finalizeAuthenticatedLogin(
                user,
                rawPasswordForUpgrade = if (!isPin) secret else null,
                method = if (isPin) "PIN" else "PASSWORD"
            )
        }
        val nextAttempts = user.failedAttempts + 1
        val maxAttempts = 5
        val lockedUntil = if (nextAttempts >= maxAttempts) now + 30_000L else 0L
        dao.upsertUser(user.copy(failedAttempts = if (lockedUntil > 0L) 0 else nextAttempts, lockedUntilUtc = lockedUntil))
        dao.insertAuthAttempt(
            AuthAttemptEntity(
                id = UUID.randomUUID().toString(),
                userId = user.id,
                roleAttempted = user.role,
                emailAttempted = user.email.orEmpty(),
                method = if (isPin) "PIN" else "PASSWORD",
                success = false,
                reason = if (lockedUntil > 0L) "Locked out" else "Incorrect credentials",
                createdAtUtc = now
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                action = "LOGIN_FAILED",
                actorUserId = user.id,
                actorNameSnapshot = user.name,
                entityType = "USER",
                entityId = user.id,
                summary = if (isPin) "Failed PIN login (attempt $nextAttempts)" else "Failed password login (attempt $nextAttempts)"
            )
        )
        return if (lockedUntil > 0L) {
            AuthResult.LockedOut(30L)
        } else {
            AuthResult.Failed("Incorrect credentials", maxAttempts - nextAttempts)
        }
    }

    /** Verifies an Owner or Manager PIN for cashier void/return/discount approvals. */
    suspend fun verifyApproverPin(pin: String): UserEntity? = withContext(Dispatchers.IO) {
        val cleanPin = Accounting.normalizeDigits(pin)
        val users = dao.getAllUsers().filter {
            it.active && it.pinHash.isNotEmpty() && (it.role == UserRole.OWNER.name || it.role == UserRole.MANAGER.name)
        }
        users.firstOrNull { Security.verifySecret(cleanPin, it.pinHash, it.pinSalt) }
    }

    /** Resets Owner password & PIN using the one-time recovery key without erasing any data. */
    suspend fun resetOwnerWithRecoveryKey(
        recoveryKeyInput: String,
        newPassword: String,
        newPin: String
    ): String = withContext(Dispatchers.IO) {
        val owner = dao.getOwnerUser() ?: error("Owner account not found")
        require(newPassword.length >= 4) { "Password must be at least 4 characters" }
        val cleanPin = Accounting.normalizeDigits(newPin)
        require(cleanPin.length in 4..6 && cleanPin.all { it.isDigit() }) { "PIN must be 4-6 digits" }
        val normalized = Security.normalizeRecoveryKey(recoveryKeyInput)
        val hash = owner.recoveryKeyHash ?: error("No recovery key configured")
        val salt = owner.recoveryKeySalt ?: error("No recovery key configured")
        require(Security.verifySecret(normalized, hash, salt)) { "Invalid recovery key" }

        val newRecoveryKey = Security.generateRecoveryKey()
        val pwHash = Security.hashSecret(newPassword)
        val pinHash = Security.hashSecret(cleanPin)
        val recHash = Security.hashSecret(Security.normalizeRecoveryKey(newRecoveryKey))

        db.withTransaction {
            dao.upsertUser(
                owner.copy(
                    passwordHash = pwHash.hashBase64,
                    passwordSalt = pwHash.saltBase64,
                    pinHash = pinHash.hashBase64,
                    pinSalt = pinHash.saltBase64,
                    recoveryKeyHash = recHash.hashBase64,
                    recoveryKeySalt = recHash.saltBase64,
                    failedAttempts = 0,
                    lockedUntilUtc = 0L
                )
            )
            dao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    action = "OWNER_RECOVERY_RESET",
                    actorUserId = owner.id,
                    actorNameSnapshot = owner.name,
                    entityType = "USER",
                    entityId = owner.id,
                    summary = "Owner login reset using one-time recovery key; new recovery key issued"
                )
            )
        }
        newRecoveryKey
    }

    // -------------------------------------------------------------------------
    // Users & Settings (Owner-only enforced in domain layer)
    // -------------------------------------------------------------------------

    suspend fun saveUser(
        actor: RoleActor,
        existingId: String?,
        name: String,
        username: String,
        role: UserRole,
        newPassword: String?,
        newPin: String?,
        maxDiscountBps: Int,
        canSeeCostProfit: Boolean,
        active: Boolean
    ) = withContext(Dispatchers.IO) {
        PermissionPolicy.requirePermission(actor, PosPermission.MANAGE_USERS_SETTINGS_BACKUP)
        require(name.isNotBlank()) { "Name required" }
        require(username.isNotBlank()) { "Username required" }

        val existing = existingId?.let { dao.getUserById(it) }
        val pwHashed = if (!newPassword.isNullOrBlank()) {
            require(newPassword.length >= 4) { "Password must be at least 4 characters" }
            Security.hashSecret(newPassword)
        } else {
            existing?.let { Security.HashedSecret(it.passwordHash, it.passwordSalt) }
                ?: error("Password required for new user")
        }
        val pinHashed = if (!newPin.isNullOrBlank()) {
            val clean = Accounting.normalizeDigits(newPin)
            require(clean.length in 4..6 && clean.all { it.isDigit() }) { "PIN must be 4-6 digits" }
            Security.hashSecret(clean)
        } else {
            existing?.let { Security.HashedSecret(it.pinHash, it.pinSalt) }
                ?: error("PIN required for new user")
        }

        val entity = UserEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            name = name.trim(),
            username = username.trim().lowercase(),
            role = existing?.takeIf { it.role == UserRole.OWNER.name }?.role ?: role.name,
            passwordHash = pwHashed.hashBase64,
            passwordSalt = pwHashed.saltBase64,
            pinHash = pinHashed.hashBase64,
            pinSalt = pinHashed.saltBase64,
            recoveryKeyHash = existing?.recoveryKeyHash,
            recoveryKeySalt = existing?.recoveryKeySalt,
            maxDiscountBps = maxDiscountBps.coerceIn(0, 10000),
            canSeeCostProfit = if (role == UserRole.OWNER) true else if (role == UserRole.CASHIER) false else canSeeCostProfit,
            active = if (existing?.role == UserRole.OWNER.name) true else active,
            createdAtUtc = existing?.createdAtUtc ?: System.currentTimeMillis()
        )
        db.withTransaction {
            dao.upsertUser(entity)
            dao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    action = if (existing == null) "USER_CREATED" else "USER_UPDATED",
                    actorUserId = actor.userId,
                    actorNameSnapshot = actor.name,
                    entityType = "USER",
                    entityId = entity.id,
                    summary = "${entity.role} '${entity.name}' (${entity.username}) saved"
                )
            )
        }
    }

    suspend fun updateSettings(actor: RoleActor, updated: BusinessSettingsEntity) = withContext(Dispatchers.IO) {
        PermissionPolicy.requirePermission(actor, PosPermission.MANAGE_USERS_SETTINGS_BACKUP)
        db.withTransaction {
            dao.upsertSettings(updated.copy(updatedAtUtc = System.currentTimeMillis()))
            dao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    action = "SETTINGS_UPDATED",
                    actorUserId = actor.userId,
                    actorNameSnapshot = actor.name,
                    entityType = "SETTINGS",
                    entityId = "default",
                    summary = "Business profile / feature settings updated"
                )
            )
        }
    }

    suspend fun updateLanguageQuick(languageCode: String) = withContext(Dispatchers.IO) {
        val current = dao.getSettings() ?: BusinessSettingsEntity()
        dao.upsertSettings(current.copy(languageCode = languageCode, updatedAtUtc = System.currentTimeMillis()))
    }

    // -------------------------------------------------------------------------
    // Categories, Units, Products, Stock
    // -------------------------------------------------------------------------

    suspend fun saveCategory(actor: RoleActor, nameBn: String, nameEn: String, existingId: String? = null) =
        withContext(Dispatchers.IO) {
            PermissionPolicy.requirePermission(actor, PosPermission.PURCHASES_AND_STOCK_ADJUST)
            require(nameEn.isNotBlank() || nameBn.isNotBlank()) { "Category name required" }
            val entity = CategoryEntity(
                id = existingId ?: UUID.randomUUID().toString(),
                nameBn = nameBn.trim().ifBlank { nameEn.trim() },
                nameEn = nameEn.trim().ifBlank { nameBn.trim() }
            )
            dao.upsertCategory(entity)
        }

    suspend fun saveUnit(actor: RoleActor, code: String, nameBn: String, nameEn: String, baseFactorMilli: Long) =
        withContext(Dispatchers.IO) {
            PermissionPolicy.requirePermission(actor, PosPermission.PURCHASES_AND_STOCK_ADJUST)
            require(code.isNotBlank()) { "Unit code required" }
            val entity = UnitEntity(
                id = "unit-${code.trim().lowercase()}",
                code = code.trim().lowercase(),
                nameBn = nameBn.trim().ifBlank { code.trim() },
                nameEn = nameEn.trim().ifBlank { code.trim() },
                baseFactorMilli = baseFactorMilli.coerceAtLeast(1L)
            )
            dao.upsertUnit(entity)
        }

    suspend fun saveProduct(
        actor: RoleActor,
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
        archived: Boolean = false
    ) = withContext(Dispatchers.IO) {
        PermissionPolicy.requirePermission(actor, PosPermission.PURCHASES_AND_STOCK_ADJUST)
        require(name.isNotBlank()) { "Product name required" }
        require(retailPricePaisa > 0L) { "Retail price must be positive" }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existing = existingId?.let { dao.getProductById(it) }
            val product = ProductEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                name = name.trim(),
                sku = sku.trim(),
                categoryId = categoryId,
                barcode = barcode.trim(),
                secondaryBarcode = secondaryBarcode.trim(),
                unitId = unitId,
                costPaisa = costPaisa.coerceAtLeast(0L),
                retailPricePaisa = retailPricePaisa,
                wholesalePricePaisa = if (wholesalePricePaisa > 0L) wholesalePricePaisa else retailPricePaisa,
                stockQtyMilli = existing?.stockQtyMilli ?: openingStockMilli.coerceAtLeast(0L),
                minStockMilli = minStockMilli.coerceAtLeast(0L),
                archived = archived,
                createdAtUtc = existing?.createdAtUtc ?: now,
                updatedAtUtc = now
            )
            dao.upsertProduct(product)
            if (existing == null && openingStockMilli > 0L) {
                dao.insertStockMovement(
                    StockMovementEntity(
                        id = UUID.randomUUID().toString(),
                        productId = product.id,
                        productNameSnapshot = product.name,
                        type = "OPENING",
                        deltaQtyMilli = openingStockMilli,
                        balanceAfterMilli = openingStockMilli,
                        unitCostPaisa = product.costPaisa,
                        note = "Opening stock",
                        actorUserId = actor.userId,
                        createdAtUtc = now
                    )
                )
            } else if (existing != null && existing.retailPricePaisa != retailPricePaisa) {
                dao.insertAuditLog(
                    AuditLogEntity(
                        id = UUID.randomUUID().toString(),
                        action = "PRICE_CHANGED",
                        actorUserId = actor.userId,
                        actorNameSnapshot = actor.name,
                        entityType = "PRODUCT",
                        entityId = product.id,
                        summary = "${product.name}: ${existing.retailPricePaisa}p -> ${retailPricePaisa}p"
                    )
                )
            }
        }
    }

    suspend fun toggleProductArchived(actor: RoleActor, product: ProductEntity) = withContext(Dispatchers.IO) {
        PermissionPolicy.requirePermission(actor, PosPermission.PURCHASES_AND_STOCK_ADJUST)
        db.withTransaction {
            dao.upsertProduct(product.copy(archived = !product.archived, updatedAtUtc = System.currentTimeMillis()))
            dao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    action = if (product.archived) "PRODUCT_RESTORED" else "PRODUCT_ARCHIVED",
                    actorUserId = actor.userId,
                    actorNameSnapshot = actor.name,
                    entityType = "PRODUCT",
                    entityId = product.id,
                    summary = product.name
                )
            )
        }
    }

    suspend fun adjustStock(
        actor: RoleActor,
        productId: String,
        type: String, // ADJUSTMENT, DAMAGED, LOST, RECONCILIATION
        deltaOrTargetMilli: Long,
        isAbsoluteCount: Boolean,
        note: String
    ) = withContext(Dispatchers.IO) {
        PermissionPolicy.requirePermission(actor, PosPermission.PURCHASES_AND_STOCK_ADJUST)
        val settings = dao.getSettings() ?: BusinessSettingsEntity()
        val now = System.currentTimeMillis()
        db.withTransaction {
            val product = dao.getProductById(productId) ?: error("Product not found")
            val delta = if (isAbsoluteCount) deltaOrTargetMilli - product.stockQtyMilli else deltaOrTargetMilli
            val newBal = product.stockQtyMilli + delta
            if (!settings.allowNegativeStock && newBal < 0L) {
                error("Negative stock is blocked in settings")
            }
            dao.upsertProduct(product.copy(stockQtyMilli = newBal, updatedAtUtc = now))
            dao.insertStockMovement(
                StockMovementEntity(
                    id = UUID.randomUUID().toString(),
                    productId = product.id,
                    productNameSnapshot = product.name,
                    type = type,
                    deltaQtyMilli = delta,
                    balanceAfterMilli = newBal,
                    unitCostPaisa = product.costPaisa,
                    note = note.trim(),
                    actorUserId = actor.userId,
                    createdAtUtc = now
                )
            )
            dao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    action = "STOCK_ADJUSTMENT",
                    actorUserId = actor.userId,
                    actorNameSnapshot = actor.name,
                    entityType = "PRODUCT",
                    entityId = product.id,
                    summary = "$type on ${product.name}: delta=${Accounting.milliToInputString(delta)} ($note)"
                )
            )
        }
    }

    /** All-or-nothing atomic CSV import: rejects entire batch if any row has validation errors. */
    suspend fun importProductsAtomically(
        actor: RoleActor,
        rows: List<ExportUtils.CsvImportRow>
    ): Int = withContext(Dispatchers.IO) {
        PermissionPolicy.requirePermission(actor, PosPermission.PURCHASES_AND_STOCK_ADJUST)
        require(rows.isNotEmpty()) { "No rows to import" }
        require(rows.all { it.isValid }) { "Fix all row errors before importing (all-or-nothing rule)" }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existingCategories = dao.getAllCategories().associateBy { it.nameEn.lowercase() }.toMutableMap()
            val existingUnits = dao.getAllUnits().associateBy { it.code.lowercase() }.toMutableMap()

            rows.forEach { row ->
                val catKey = row.categoryName.lowercase()
                val category = existingCategories[catKey] ?: CategoryEntity(
                    id = UUID.randomUUID().toString(),
                    nameBn = row.categoryName,
                    nameEn = row.categoryName
                ).also {
                    dao.upsertCategory(it)
                    existingCategories[catKey] = it
                }
                val unitKey = row.unitCode.lowercase()
                val unit = existingUnits[unitKey] ?: UnitEntity(
                    id = "unit-$unitKey",
                    code = unitKey,
                    nameBn = unitKey,
                    nameEn = unitKey.uppercase()
                ).also {
                    dao.upsertUnit(it)
                    existingUnits[unitKey] = it
                }
                val product = ProductEntity(
                    id = UUID.randomUUID().toString(),
                    name = row.name,
                    sku = row.sku,
                    categoryId = category.id,
                    barcode = row.barcode,
                    unitId = unit.id,
                    costPaisa = row.costPaisa,
                    retailPricePaisa = row.retailPricePaisa,
                    wholesalePricePaisa = row.wholesalePricePaisa,
                    stockQtyMilli = row.openingStockMilli,
                    minStockMilli = row.minStockMilli,
                    createdAtUtc = now,
                    updatedAtUtc = now
                )
                dao.upsertProduct(product)
                if (row.openingStockMilli > 0L) {
                    dao.insertStockMovement(
                        StockMovementEntity(
                            id = UUID.randomUUID().toString(),
                            productId = product.id,
                            productNameSnapshot = product.name,
                            type = "OPENING",
                            deltaQtyMilli = row.openingStockMilli,
                            balanceAfterMilli = row.openingStockMilli,
                            unitCostPaisa = row.costPaisa,
                            note = "CSV Import",
                            actorUserId = actor.userId,
                            createdAtUtc = now
                        )
                    )
                }
            }
            dao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    action = "CSV_IMPORT",
                    actorUserId = actor.userId,
                    actorNameSnapshot = actor.name,
                    entityType = "PRODUCT",
                    summary = "Imported ${rows.size} products atomically"
                )
            )
        }
        rows.size
    }

    suspend fun findProductByBarcode(code: String): ProductEntity? = withContext(Dispatchers.IO) {
        val clean = Accounting.normalizeDigits(code.trim())
        if (clean.isEmpty()) return@withContext null
        dao.findProductByBarcode(clean)
    }

    suspend fun getAllBarcodes(): Set<String> = withContext(Dispatchers.IO) {
        dao.getAllBarcodes().filter { it.isNotBlank() }.toSet()
    }

    // -------------------------------------------------------------------------
    // Sales (atomic invoice creation, hold/resume, void, return)
    // -------------------------------------------------------------------------

    suspend fun getSaleBundle(saleId: String): SaleDetailBundle? = withContext(Dispatchers.IO) {
        val sale = dao.getSaleById(saleId) ?: return@withContext null
        SaleDetailBundle(
            sale = sale,
            items = dao.getSaleItems(saleId),
            payments = dao.getSalePayments(saleId)
        )
    }

    suspend fun completeSale(
        actor: RoleActor,
        lines: List<SaleDraftLine>,
        customerId: String?,
        billDiscountType: DiscountType,
        billDiscountValue: Long,
        payments: List<PaymentAllocation>,
        notes: String = "",
        approverId: String? = null,
        resumedHeldSaleId: String? = null
    ): SaleDetailBundle = withContext(Dispatchers.IO) {
        PermissionPolicy.requirePermission(actor, PosPermission.SELL_AND_COLLECT)
        require(lines.isNotEmpty()) { "Cart is empty" }
        val settings = dao.getSettings() ?: BusinessSettingsEntity()
        val now = System.currentTimeMillis()

        val taxMode = if (settings.taxMode == "INCLUSIVE") TaxMode.INCLUSIVE else TaxMode.EXCLUSIVE
        val lineGrosses = lines.map { Accounting.calculateLineGrossPaisa(it.qtyMilli, it.unitPricePaisa) }
        val lineDiscounts = lines.mapIndexed { idx, line ->
            Accounting.calculateDiscountPaisa(lineGrosses[idx], line.discountType, line.discountValue)
        }
        val totals = Accounting.calculateBillTotals(
            lineGrosses = lineGrosses,
            lineDiscounts = lineDiscounts,
            billDiscountType = billDiscountType,
            billDiscountValue = billDiscountValue,
            taxEnabled = settings.taxEnabled,
            taxRateBps = settings.taxRateBps,
            taxMode = taxMode,
            roundToWholeTaka = settings.roundToWholeTaka
        )

        // Check cashier discount limit in domain layer
        val totalDiscount = totals.itemDiscountTotalPaisa + totals.billDiscountPaisa
        if (totalDiscount > 0L && totals.subtotalPaisa > 0L) {
            val effectiveBps = Accounting.divRoundHalfUp(totalDiscount * 10000L, totals.subtotalPaisa).toInt()
            PermissionPolicy.requireDiscountAllowed(actor, effectiveBps, approverId != null)
        }

        val paidTotal = payments.sumOf { it.amountPaisa.coerceAtLeast(0L) }
        val effectivePaid = paidTotal.coerceAtMost(totals.grandTotalPaisa)
        val dueTotal = (totals.grandTotalPaisa - effectivePaid).coerceAtLeast(0L)

        if (dueTotal > 0L && customerId == null) {
            error("Please select a saved customer to record a due balance")
        }

        db.withTransaction {
            val customer = customerId?.let { dao.getPartyById(it) }
            val seq = settings.nextInvoiceSeq
            val invoiceNo = "${settings.invoicePrefix}-${seq.toString().padStart(5, '0')}"
            dao.upsertSettings(settings.copy(nextInvoiceSeq = seq + 1L, updatedAtUtc = now))

            val saleId = UUID.randomUUID().toString()
            var cogsTotal = 0L
            val saleItems = mutableListOf<SaleItemEntity>()

            lines.forEachIndexed { idx, draft ->
                val product = dao.getProductById(draft.productId) ?: error("Product not found: ${draft.productName}")
                val newQty = product.stockQtyMilli - draft.qtyMilli
                if (!settings.allowNegativeStock && newQty < 0L) {
                    error("Insufficient stock for ${product.name}")
                }
                val lineGross = lineGrosses[idx]
                val lineDisc = lineDiscounts[idx]
                val lineNet = (lineGross - lineDisc).coerceAtLeast(0L)
                val lineCogs = Accounting.calculateLineGrossPaisa(draft.qtyMilli, product.costPaisa)
                cogsTotal += lineCogs

                dao.upsertProduct(product.copy(stockQtyMilli = newQty, updatedAtUtc = now))
                dao.insertStockMovement(
                    StockMovementEntity(
                        id = UUID.randomUUID().toString(),
                        productId = product.id,
                        productNameSnapshot = product.name,
                        type = "SALE",
                        deltaQtyMilli = -draft.qtyMilli,
                        balanceAfterMilli = newQty,
                        unitCostPaisa = product.costPaisa,
                        refType = "SALE",
                        refId = invoiceNo,
                        actorUserId = actor.userId,
                        createdAtUtc = now
                    )
                )
                saleItems.add(
                    SaleItemEntity(
                        id = UUID.randomUUID().toString(),
                        saleId = saleId,
                        productId = product.id,
                        productNameSnapshot = product.name,
                        unitCodeSnapshot = draft.unitCode,
                        qtyMilli = draft.qtyMilli,
                        unitPricePaisa = draft.unitPricePaisa,
                        unitCostPaisaAtSale = product.costPaisa,
                        discountType = draft.discountType.name,
                        discountValue = draft.discountValue,
                        discountPaisa = lineDisc,
                        lineTotalPaisa = lineNet
                    )
                )
            }

            val sale = SaleEntity(
                id = saleId,
                invoiceNumber = invoiceNo,
                status = "COMPLETED",
                customerId = customer?.id,
                customerNameSnapshot = customer?.name ?: "Walk-in",
                subtotalPaisa = totals.subtotalPaisa,
                itemDiscountTotalPaisa = totals.itemDiscountTotalPaisa,
                billDiscountType = billDiscountType.name,
                billDiscountValue = billDiscountValue,
                billDiscountPaisa = totals.billDiscountPaisa,
                taxPaisa = totals.taxPaisa,
                taxModeSnapshot = taxMode.name,
                roundingPaisa = totals.roundingPaisa,
                grandTotalPaisa = totals.grandTotalPaisa,
                netSalesExTaxPaisa = totals.netSalesExTaxPaisa,
                cogsTotalPaisa = cogsTotal,
                paidPaisa = effectivePaid,
                duePaisa = dueTotal,
                notes = notes.trim(),
                createdByUserId = actor.userId,
                approvedByUserId = approverId,
                createdAtUtc = now
            )

            // Cap recorded payment rows to grand total (excess is change given back)
            var remainingToAllocate = totals.grandTotalPaisa
            val savedPayments = mutableListOf<SalePaymentEntity>()
            payments.filter { it.amountPaisa > 0L }.forEach { p ->
                if (remainingToAllocate <= 0L) return@forEach
                val alloc = p.amountPaisa.coerceAtMost(remainingToAllocate)
                remainingToAllocate -= alloc
                savedPayments.add(
                    SalePaymentEntity(
                        id = UUID.randomUUID().toString(),
                        saleId = saleId,
                        method = p.method,
                        amountPaisa = alloc,
                        reference = p.reference.trim(),
                        createdAtUtc = now
                    )
                )
            }

            dao.upsertSale(sale)
            dao.insertSaleItems(saleItems)
            if (savedPayments.isNotEmpty()) dao.insertSalePayments(savedPayments)

            if (dueTotal > 0L && customer != null) {
                dao.upsertParty(customer.copy(balancePaisa = customer.balancePaisa + dueTotal))
                dao.insertLedgerTransaction(
                    LedgerTransactionEntity(
                        id = UUID.randomUUID().toString(),
                        partyId = customer.id,
                        partyType = "CUSTOMER",
                        type = "SALE_DUE",
                        amountPaisa = dueTotal,
                        paymentMethod = "DUE",
                        refId = invoiceNo,
                        note = "Invoice $invoiceNo due",
                        actorUserId = actor.userId,
                        createdAtUtc = now
                    )
                )
            }

            if (totalDiscount > 0L) {
                dao.insertAuditLog(
                    AuditLogEntity(
                        id = UUID.randomUUID().toString(),
                        action = "DISCOUNT_APPLIED",
                        actorUserId = actor.userId,
                        actorNameSnapshot = actor.name,
                        entityType = "SALE",
                        entityId = invoiceNo,
                        summary = "Discount ${totalDiscount}p on $invoiceNo"
                    )
                )
            }

            if (resumedHeldSaleId != null) {
                dao.deleteHeldSale(resumedHeldSaleId)
            }

            SaleDetailBundle(sale, saleItems, savedPayments)
        }
    }

    suspend fun holdSale(
        actor: RoleActor,
        lines: List<SaleDraftLine>,
        customerId: String?,
        notes: String = ""
    ) = withContext(Dispatchers.IO) {
        PermissionPolicy.requirePermission(actor, PosPermission.SELL_AND_COLLECT)
        require(lines.isNotEmpty()) { "Cart is empty" }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val customer = customerId?.let { dao.getPartyById(it) }
            val saleId = UUID.randomUUID().toString()
            val holdCode = "HOLD-${(now % 1000000L).toString().padStart(6, '0')}"
            val subtotal = lines.sumOf { Accounting.calculateLineGrossPaisa(it.qtyMilli, it.unitPricePaisa) }
            dao.upsertSale(
                SaleEntity(
                    id = saleId,
                    invoiceNumber = holdCode,
                    status = "HELD",
                    customerId = customer?.id,
                    customerNameSnapshot = customer?.name ?: "Walk-in",
                    subtotalPaisa = subtotal,
                    grandTotalPaisa = subtotal,
                    notes = notes.trim(),
                    createdByUserId = actor.userId,
                    createdAtUtc = now
                )
            )
            dao.insertSaleItems(
                lines.map { d ->
                    val gross = Accounting.calculateLineGrossPaisa(d.qtyMilli, d.unitPricePaisa)
                    val disc = Accounting.calculateDiscountPaisa(gross, d.discountType, d.discountValue)
                    SaleItemEntity(
                        id = UUID.randomUUID().toString(),
                        saleId = saleId,
                        productId = d.productId,
                        productNameSnapshot = d.productName,
                        unitCodeSnapshot = d.unitCode,
                        qtyMilli = d.qtyMilli,
                        unitPricePaisa = d.unitPricePaisa,
                        unitCostPaisaAtSale = 0L,
                        discountType = d.discountType.name,
                        discountValue = d.discountValue,
                        discountPaisa = disc,
                        lineTotalPaisa = (gross - disc).coerceAtLeast(0L)
                    )
                }
            )
        }
    }

    suspend fun deleteHeldSale(saleId: String) = withContext(Dispatchers.IO) {
        dao.deleteHeldSale(saleId)
    }

    /** Voids a completed sale atomically: reverses stock movements, customer due, and writes audit log. */
    suspend fun voidSale(
        actor: RoleActor,
        saleId: String,
        reason: String,
        approverId: String? = null
    ) = withContext(Dispatchers.IO) {
        if (approverId == null) {
            PermissionPolicy.requirePermission(actor, PosPermission.RETURN_OR_VOID)
        }
        require(reason.isNotBlank()) { "Void reason is required" }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val sale = dao.getSaleById(saleId) ?: error("Sale not found")
            require(sale.status == "COMPLETED") { "Only completed sales can be voided" }
            val items = dao.getSaleItems(saleId)
            items.forEach { item ->
                val remaining = (item.qtyMilli - item.returnedQtyMilli).coerceAtLeast(0L)
                if (remaining > 0L) {
                    val product = dao.getProductById(item.productId)
                    if (product != null) {
                        val newBal = product.stockQtyMilli + remaining
                        dao.upsertProduct(product.copy(stockQtyMilli = newBal, updatedAtUtc = now))
                        dao.insertStockMovement(
                            StockMovementEntity(
                                id = UUID.randomUUID().toString(),
                                productId = product.id,
                                productNameSnapshot = product.name,
                                type = "VOID_REVERSAL",
                                deltaQtyMilli = remaining,
                                balanceAfterMilli = newBal,
                                unitCostPaisa = item.unitCostPaisaAtSale,
                                refType = "VOID",
                                refId = sale.invoiceNumber,
                                note = reason.trim(),
                                actorUserId = actor.userId,
                                createdAtUtc = now
                            )
                        )
                    }
                }
            }
            if (sale.duePaisa > 0L && sale.customerId != null) {
                val customer = dao.getPartyById(sale.customerId)
                if (customer != null) {
                    dao.upsertParty(customer.copy(balancePaisa = (customer.balancePaisa - sale.duePaisa).coerceAtLeast(0L)))
                    dao.insertLedgerTransaction(
                        LedgerTransactionEntity(
                            id = UUID.randomUUID().toString(),
                            partyId = customer.id,
                            partyType = "CUSTOMER",
                            type = "RETURN_CREDIT",
                            amountPaisa = -sale.duePaisa,
                            paymentMethod = "VOID",
                            refId = sale.invoiceNumber,
                            note = "Void: $reason",
                            actorUserId = actor.userId,
                            createdAtUtc = now
                        )
                    )
                }
            }
            dao.upsertSale(
                sale.copy(
                    status = "VOIDED",
                    reason = reason.trim(),
                    approvedByUserId = approverId ?: actor.userId
                )
            )
            dao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    action = "SALE_VOIDED",
                    actorUserId = actor.userId,
                    actorNameSnapshot = actor.name,
                    entityType = "SALE",
                    entityId = sale.invoiceNumber,
                    summary = "Voided ${sale.invoiceNumber}: $reason"
                )
            )
        }
    }

    /** Processes full or partial return of a sale atomically with stock restoration and audit log. */
    suspend fun returnSaleItems(
        actor: RoleActor,
        saleId: String,
        returnQtyByItemId: Map<String, Long>,
        reason: String,
        approverId: String? = null
    ) = withContext(Dispatchers.IO) {
        if (approverId == null) {
            PermissionPolicy.requirePermission(actor, PosPermission.RETURN_OR_VOID)
        }
        require(reason.isNotBlank()) { "Return reason is required" }
        val nonZero = returnQtyByItemId.filterValues { it > 0L }
        require(nonZero.isNotEmpty()) { "Select at least one item to return" }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val sale = dao.getSaleById(saleId) ?: error("Sale not found")
            require(sale.status == "COMPLETED" || sale.status == "PARTIAL_RETURN") { "Sale cannot be returned" }
            val items = dao.getSaleItems(saleId)
            var returnTotalPaisa = 0L
            var allReturned = true

            items.forEach { item ->
                val reqQty = nonZero[item.id] ?: 0L
                val maxReturnable = (item.qtyMilli - item.returnedQtyMilli).coerceAtLeast(0L)
                if (reqQty > maxReturnable) error("Return quantity exceeds sold quantity for ${item.productNameSnapshot}")
                val newReturned = item.returnedQtyMilli + reqQty
                if (newReturned < item.qtyMilli) allReturned = false
                if (reqQty > 0L) {
                    val unitNet = if (item.qtyMilli > 0L) {
                        Accounting.divRoundHalfUp(item.lineTotalPaisa * 1000L, item.qtyMilli)
                    } else 0L
                    val itemRefund = Accounting.calculateLineGrossPaisa(reqQty, unitNet)
                    returnTotalPaisa += itemRefund
                    dao.updateSaleItem(item.copy(returnedQtyMilli = newReturned))

                    val product = dao.getProductById(item.productId)
                    if (product != null) {
                        val newBal = product.stockQtyMilli + reqQty
                        dao.upsertProduct(product.copy(stockQtyMilli = newBal, updatedAtUtc = now))
                        dao.insertStockMovement(
                            StockMovementEntity(
                                id = UUID.randomUUID().toString(),
                                productId = product.id,
                                productNameSnapshot = product.name,
                                type = "SALE_RETURN",
                                deltaQtyMilli = reqQty,
                                balanceAfterMilli = newBal,
                                unitCostPaisa = item.unitCostPaisaAtSale,
                                refType = "RETURN",
                                refId = sale.invoiceNumber,
                                note = reason.trim(),
                                actorUserId = actor.userId,
                                createdAtUtc = now
                            )
                        )
                    }
                }
            }

            // Adjust customer due first if sale had due balance
            if (sale.duePaisa > 0L && sale.customerId != null && returnTotalPaisa > 0L) {
                val creditDue = returnTotalPaisa.coerceAtMost(sale.duePaisa)
                val customer = dao.getPartyById(sale.customerId)
                if (customer != null) {
                    dao.upsertParty(customer.copy(balancePaisa = (customer.balancePaisa - creditDue).coerceAtLeast(0L)))
                    dao.insertLedgerTransaction(
                        LedgerTransactionEntity(
                            id = UUID.randomUUID().toString(),
                            partyId = customer.id,
                            partyType = "CUSTOMER",
                            type = "RETURN_CREDIT",
                            amountPaisa = -creditDue,
                            paymentMethod = "RETURN",
                            refId = sale.invoiceNumber,
                            note = "Return credit: $reason",
                            actorUserId = actor.userId,
                            createdAtUtc = now
                        )
                    )
                }
            }

            dao.upsertSale(
                sale.copy(
                    status = if (allReturned) "RETURNED" else "PARTIAL_RETURN",
                    returnedTotalPaisa = sale.returnedTotalPaisa + returnTotalPaisa,
                    reason = reason.trim(),
                    approvedByUserId = approverId ?: actor.userId
                )
            )
            dao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    action = "SALE_RETURNED",
                    actorUserId = actor.userId,
                    actorNameSnapshot = actor.name,
                    entityType = "SALE",
                    entityId = sale.invoiceNumber,
                    summary = "Returned ${returnTotalPaisa}p on ${sale.invoiceNumber}: $reason"
                )
            )
        }
    }

    // -------------------------------------------------------------------------
    // Purchases (moving weighted average cost update)
    // -------------------------------------------------------------------------

    suspend fun createPurchase(
        actor: RoleActor,
        supplierId: String?,
        lines: List<PurchaseDraftLine>,
        paidPaisa: Long,
        paymentMethod: String,
        notes: String
    ): PurchaseEntity = withContext(Dispatchers.IO) {
        PermissionPolicy.requirePermission(actor, PosPermission.PURCHASES_AND_STOCK_ADJUST)
        require(lines.isNotEmpty()) { "Add at least one item" }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val supplier = supplierId?.let { dao.getPartyById(it) }
            val purchaseId = UUID.randomUUID().toString()
            val invoiceNo = "PO-${(now % 1000000L).toString().padStart(6, '0')}"
            var total = 0L
            val items = mutableListOf<PurchaseItemEntity>()
            val unitsMap = dao.getAllUnits().associateBy { it.id }

            lines.forEach { line ->
                val product = dao.getProductById(line.productId) ?: error("Product not found")
                val lineTotal = Accounting.calculateLineGrossPaisa(line.qtyMilli, line.unitCostPaisa)
                total += lineTotal
                val newCost = Accounting.calculateMovingWeightedAverageCost(
                    existingQtyMilli = product.stockQtyMilli,
                    existingCostPaisa = product.costPaisa,
                    incomingQtyMilli = line.qtyMilli,
                    incomingCostPaisa = line.unitCostPaisa
                )
                val newQty = product.stockQtyMilli + line.qtyMilli
                dao.upsertProduct(product.copy(stockQtyMilli = newQty, costPaisa = newCost, updatedAtUtc = now))
                dao.insertStockMovement(
                    StockMovementEntity(
                        id = UUID.randomUUID().toString(),
                        productId = product.id,
                        productNameSnapshot = product.name,
                        type = "PURCHASE",
                        deltaQtyMilli = line.qtyMilli,
                        balanceAfterMilli = newQty,
                        unitCostPaisa = line.unitCostPaisa,
                        refType = "PURCHASE",
                        refId = invoiceNo,
                        actorUserId = actor.userId,
                        createdAtUtc = now
                    )
                )
                items.add(
                    PurchaseItemEntity(
                        id = UUID.randomUUID().toString(),
                        purchaseId = purchaseId,
                        productId = product.id,
                        productNameSnapshot = product.name,
                        unitCodeSnapshot = unitsMap[product.unitId]?.code ?: "pcs",
                        qtyMilli = line.qtyMilli,
                        unitCostPaisa = line.unitCostPaisa,
                        lineTotalPaisa = lineTotal
                    )
                )
            }

            val effPaid = paidPaisa.coerceIn(0L, total)
            val due = (total - effPaid).coerceAtLeast(0L)
            if (due > 0L && supplier == null) {
                error("Select a supplier to record purchase due")
            }

            val purchase = PurchaseEntity(
                id = purchaseId,
                invoiceNumber = invoiceNo,
                supplierId = supplier?.id,
                supplierNameSnapshot = supplier?.name ?: "Cash Purchase",
                totalPaisa = total,
                paidPaisa = effPaid,
                duePaisa = due,
                paymentMethod = paymentMethod,
                notes = notes.trim(),
                createdByUserId = actor.userId,
                createdAtUtc = now
            )
            dao.upsertPurchase(purchase)
            dao.insertPurchaseItems(items)

            if (due > 0L && supplier != null) {
                dao.upsertParty(supplier.copy(balancePaisa = supplier.balancePaisa + due))
                dao.insertLedgerTransaction(
                    LedgerTransactionEntity(
                        id = UUID.randomUUID().toString(),
                        partyId = supplier.id,
                        partyType = "SUPPLIER",
                        type = "PURCHASE_DUE",
                        amountPaisa = due,
                        paymentMethod = "DUE",
                        refId = invoiceNo,
                        note = "Purchase $invoiceNo due",
                        actorUserId = actor.userId,
                        createdAtUtc = now
                    )
                )
            }
            if (effPaid > 0L && supplier != null) {
                dao.insertLedgerTransaction(
                    LedgerTransactionEntity(
                        id = UUID.randomUUID().toString(),
                        partyId = supplier.id,
                        partyType = "SUPPLIER",
                        type = "PAYMENT",
                        amountPaisa = 0L,
                        paymentMethod = paymentMethod,
                        refId = invoiceNo,
                        note = "Paid on purchase $invoiceNo",
                        actorUserId = actor.userId,
                        createdAtUtc = now
                    )
                )
            }
            dao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    action = "PURCHASE_CREATED",
                    actorUserId = actor.userId,
                    actorNameSnapshot = actor.name,
                    entityType = "PURCHASE",
                    entityId = invoiceNo,
                    summary = "Purchase $invoiceNo total ${total}p"
                )
            )
            purchase
        }
    }

    // -------------------------------------------------------------------------
    // Ledger (Customers & Suppliers)
    // -------------------------------------------------------------------------

    suspend fun saveParty(
        actor: RoleActor,
        existingId: String?,
        type: String,
        name: String,
        phone: String,
        address: String,
        openingBalancePaisa: Long
    ) = withContext(Dispatchers.IO) {
        PermissionPolicy.requirePermission(actor, PosPermission.SELL_AND_COLLECT)
        require(name.isNotBlank()) { "Name is required" }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existing = existingId?.let { dao.getPartyById(it) }
            val party = PartyEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                type = existing?.type ?: type,
                name = name.trim(),
                phone = phone.trim(),
                address = address.trim(),
                openingBalancePaisa = existing?.openingBalancePaisa ?: openingBalancePaisa.coerceAtLeast(0L),
                balancePaisa = existing?.balancePaisa ?: openingBalancePaisa.coerceAtLeast(0L),
                createdAtUtc = existing?.createdAtUtc ?: now
            )
            dao.upsertParty(party)
            if (existing == null && openingBalancePaisa > 0L) {
                dao.insertLedgerTransaction(
                    LedgerTransactionEntity(
                        id = UUID.randomUUID().toString(),
                        partyId = party.id,
                        partyType = party.type,
                        type = "OPENING",
                        amountPaisa = openingBalancePaisa,
                        paymentMethod = "OPENING",
                        note = "Opening balance",
                        actorUserId = actor.userId,
                        createdAtUtc = now
                    )
                )
            }
        }
    }

    suspend fun recordPartyPayment(
        actor: RoleActor,
        partyId: String,
        amountPaisa: Long,
        paymentMethod: String,
        note: String
    ) = withContext(Dispatchers.IO) {
        require(amountPaisa > 0L) { "Amount must be greater than zero" }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val party = dao.getPartyById(partyId) ?: error("Party not found")
            if (party.type == "SUPPLIER") {
                PermissionPolicy.requirePermission(actor, PosPermission.PURCHASES_AND_STOCK_ADJUST)
            } else {
                PermissionPolicy.requirePermission(actor, PosPermission.SELL_AND_COLLECT)
            }
            val newBalance = (party.balancePaisa - amountPaisa).coerceAtLeast(0L)
            dao.upsertParty(party.copy(balancePaisa = newBalance))
            dao.insertLedgerTransaction(
                LedgerTransactionEntity(
                    id = UUID.randomUUID().toString(),
                    partyId = party.id,
                    partyType = party.type,
                    type = if (party.type == "CUSTOMER") "COLLECTION" else "PAYMENT",
                    amountPaisa = -amountPaisa,
                    paymentMethod = paymentMethod,
                    note = note.trim(),
                    actorUserId = actor.userId,
                    createdAtUtc = now
                )
            )
        }
    }

    // -------------------------------------------------------------------------
    // Expenses (audited)
    // -------------------------------------------------------------------------

    suspend fun saveExpense(
        actor: RoleActor,
        existingId: String?,
        category: String,
        title: String,
        amountPaisa: Long,
        paymentMethod: String,
        note: String
    ) = withContext(Dispatchers.IO) {
        PermissionPolicy.requirePermission(actor, PosPermission.MANAGE_EXPENSES)
        require(title.isNotBlank()) { "Expense title required" }
        require(amountPaisa > 0L) { "Amount must be positive" }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val isEdit = existingId != null
            val expense = ExpenseEntity(
                id = existingId ?: UUID.randomUUID().toString(),
                category = category.trim().ifBlank { "OTHER" },
                title = title.trim(),
                amountPaisa = amountPaisa,
                paymentMethod = paymentMethod,
                note = note.trim(),
                createdByUserId = actor.userId,
                createdAtUtc = now,
                updatedAtUtc = now
            )
            dao.upsertExpense(expense)
            dao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    action = if (isEdit) "EXPENSE_EDITED" else "EXPENSE_ADDED",
                    actorUserId = actor.userId,
                    actorNameSnapshot = actor.name,
                    entityType = "EXPENSE",
                    entityId = expense.id,
                    summary = "${expense.category}: ${expense.title} (${amountPaisa}p)"
                )
            )
        }
    }

    // -------------------------------------------------------------------------
    // Day Closing / Cash Sessions
    // -------------------------------------------------------------------------

    suspend fun openCashSession(actor: RoleActor, openingCashPaisa: Long, notes: String) =
        withContext(Dispatchers.IO) {
            PermissionPolicy.requirePermission(actor, PosPermission.DAY_CLOSING)
            val existing = dao.getOpenCashSession()
            require(existing == null) { "A cash session is already open" }
            dao.upsertCashSession(
                CashSessionEntity(
                    id = UUID.randomUUID().toString(),
                    status = "OPEN",
                    openingCashPaisa = openingCashPaisa.coerceAtLeast(0L),
                    notes = notes.trim(),
                    openedByUserId = actor.userId,
                    openedAtUtc = System.currentTimeMillis()
                )
            )
        }

    suspend fun calculateLiveCashSummary(session: CashSessionEntity): LiveCashSummary =
        withContext(Dispatchers.IO) {
            val since = session.openedAtUtc
            val validSales = dao.getAllSales()
                .filter { it.createdAtUtc >= since && (it.status == "COMPLETED" || it.status == "PARTIAL_RETURN") }
                .map { it.id }
                .toSet()
            val cashSales = dao.getAllSalePayments()
                .filter { it.saleId in validSales && it.method == "CASH" }
                .sumOf { it.amountPaisa }
            val cashCollections = dao.getAllLedgerTransactions()
                .filter { it.createdAtUtc >= since && it.type == "COLLECTION" && it.paymentMethod == "CASH" }
                .sumOf { -it.amountPaisa }
            val cashExpenses = dao.getAllExpenses()
                .filter { it.createdAtUtc >= since && it.paymentMethod == "CASH" }
                .sumOf { it.amountPaisa }
            val cashSupplierPayments = dao.getAllLedgerTransactions()
                .filter { it.createdAtUtc >= since && it.type == "PAYMENT" && it.paymentMethod == "CASH" }
                .sumOf { if (it.amountPaisa < 0) -it.amountPaisa else 0L } +
                dao.getAllPurchases()
                    .filter { it.createdAtUtc >= since && it.paymentMethod == "CASH" }
                    .sumOf { it.paidPaisa }

            val expected = session.openingCashPaisa + cashSales + cashCollections - cashExpenses - cashSupplierPayments
            LiveCashSummary(
                session = session,
                cashSalesPaisa = cashSales,
                cashCollectionsPaisa = cashCollections,
                cashExpensesPaisa = cashExpenses,
                cashSupplierPaymentsPaisa = cashSupplierPayments,
                expectedCashPaisa = expected
            )
        }

    suspend fun closeCashSession(actor: RoleActor, session: CashSessionEntity, countedCashPaisa: Long, notes: String) =
        withContext(Dispatchers.IO) {
            PermissionPolicy.requirePermission(actor, PosPermission.DAY_CLOSING)
            val summary = calculateLiveCashSummary(session)
            val diff = countedCashPaisa - summary.expectedCashPaisa
            val now = System.currentTimeMillis()
            db.withTransaction {
                dao.upsertCashSession(
                    session.copy(
                        status = "CLOSED",
                        cashSalesPaisa = summary.cashSalesPaisa,
                        cashCollectionsPaisa = summary.cashCollectionsPaisa,
                        cashExpensesPaisa = summary.cashExpensesPaisa,
                        cashSupplierPaymentsPaisa = summary.cashSupplierPaymentsPaisa,
                        expectedCashPaisa = summary.expectedCashPaisa,
                        countedCashPaisa = countedCashPaisa,
                        differencePaisa = diff,
                        notes = notes.trim(),
                        closedByUserId = actor.userId,
                        closedAtUtc = now
                    )
                )
                dao.insertAuditLog(
                    AuditLogEntity(
                        id = UUID.randomUUID().toString(),
                        action = "DAY_CLOSED",
                        actorUserId = actor.userId,
                        actorNameSnapshot = actor.name,
                        entityType = "CASH_SESSION",
                        entityId = session.id,
                        summary = "Expected ${summary.expectedCashPaisa}p, Counted ${countedCashPaisa}p, Diff ${diff}p"
                    )
                )
            }
        }

    suspend fun recordBackupMetadata(fileName: String, sizeBytes: Long, sha256: String, externalSaved: Boolean) =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            db.withTransaction {
                dao.insertBackupRecord(
                    BackupRecordEntity(
                        id = UUID.randomUUID().toString(),
                        fileName = fileName,
                        sizeBytes = sizeBytes,
                        sha256 = sha256,
                        externalSaved = externalSaved,
                        verified = true,
                        createdAtUtc = now
                    )
                )
                if (externalSaved) {
                    val settings = dao.getSettings()
                    if (settings != null) {
                        dao.upsertSettings(settings.copy(lastExternalBackupUtc = now, updatedAtUtc = now))
                    }
                }
            }
        }
}
