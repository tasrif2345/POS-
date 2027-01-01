package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PosDao {
    // Business Settings
    @Query("SELECT * FROM business_settings WHERE id = 'default' LIMIT 1")
    fun observeSettings(): Flow<BusinessSettingsEntity?>

    @Query("SELECT * FROM business_settings WHERE id = 'default' LIMIT 1")
    suspend fun getSettings(): BusinessSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: BusinessSettingsEntity)

    // Users
    @Query("SELECT * FROM users ORDER BY role ASC, name ASC")
    fun observeUsers(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users")
    suspend fun getAllUsers(): List<UserEntity>

    @Query("SELECT * FROM users WHERE username = :username LIMIT 1")
    suspend fun getUserByUsername(username: String): UserEntity?

    @Query("SELECT * FROM users WHERE LOWER(email) = LOWER(:email) LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE role = :role ORDER BY createdAtUtc ASC")
    suspend fun getUsersByRole(role: String): List<UserEntity>

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun getUserById(id: String): UserEntity?

    @Query("SELECT * FROM users WHERE role = 'OWNER' AND active = 1 LIMIT 1")
    suspend fun getOwnerUser(): UserEntity?

    @Query("SELECT COUNT(*) FROM users WHERE role = 'OWNER' AND active = 1")
    suspend fun countActiveOwners(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUser(user: UserEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUsers(users: List<UserEntity>)

    // Sessions
    @Query("SELECT * FROM sessions WHERE tokenHash = :tokenHash AND active = 1 LIMIT 1")
    suspend fun getActiveSessionByTokenHash(tokenHash: String): SessionEntity?

    @Query("SELECT * FROM sessions WHERE active = 1 ORDER BY issuedAtUtc DESC LIMIT 1")
    suspend fun getLatestActiveSession(): SessionEntity?

    @Query("SELECT * FROM sessions ORDER BY issuedAtUtc DESC LIMIT 50")
    fun observeSessions(): Flow<List<SessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: SessionEntity)

    @Query("UPDATE sessions SET active = 0, revokedAtUtc = :revokedAtUtc WHERE active = 1")
    suspend fun revokeAllActiveSessions(revokedAtUtc: Long)

    @Query("UPDATE sessions SET active = 0, revokedAtUtc = :revokedAtUtc WHERE id = :sessionId")
    suspend fun revokeSessionById(sessionId: String, revokedAtUtc: Long)

    @Query("UPDATE sessions SET active = 0, revokedAtUtc = :revokedAtUtc WHERE userId = :userId AND active = 1")
    suspend fun revokeSessionsForUser(userId: String, revokedAtUtc: Long)

    // Auth Attempts
    @Query("SELECT * FROM auth_attempts ORDER BY createdAtUtc DESC LIMIT 100")
    fun observeAuthAttempts(): Flow<List<AuthAttemptEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuthAttempt(attempt: AuthAttemptEntity)

    // Categories
    @Query("SELECT * FROM categories WHERE archived = 0 ORDER BY nameEn ASC")
    fun observeActiveCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY nameEn ASC")
    suspend fun getAllCategories(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategory(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    // Units
    @Query("SELECT * FROM units WHERE archived = 0 ORDER BY nameEn ASC")
    fun observeActiveUnits(): Flow<List<UnitEntity>>

    @Query("SELECT * FROM units ORDER BY nameEn ASC")
    suspend fun getAllUnits(): List<UnitEntity>

    @Query("SELECT * FROM units WHERE code = :code LIMIT 1")
    suspend fun getUnitByCode(code: String): UnitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUnit(unit: UnitEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUnits(units: List<UnitEntity>)

    // Products
    @Query("SELECT * FROM products ORDER BY archived ASC, name ASC")
    fun observeAllProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE archived = 0 ORDER BY name ASC")
    fun observeActiveProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products")
    suspend fun getAllProducts(): List<ProductEntity>

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
    suspend fun getProductById(id: String): ProductEntity?

    @Query("SELECT * FROM products WHERE archived = 0 AND (barcode = :code OR secondaryBarcode = :code) LIMIT 1")
    suspend fun findProductByBarcode(code: String): ProductEntity?

    @Query("SELECT barcode FROM products WHERE barcode != '' UNION SELECT secondaryBarcode FROM products WHERE secondaryBarcode != ''")
    suspend fun getAllBarcodes(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProduct(product: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProducts(products: List<ProductEntity>)

    // Parties (Customers & Suppliers)
    @Query("SELECT * FROM parties WHERE archived = 0 ORDER BY name ASC")
    fun observeActiveParties(): Flow<List<PartyEntity>>

    @Query("SELECT * FROM parties")
    suspend fun getAllParties(): List<PartyEntity>

    @Query("SELECT * FROM parties WHERE id = :id LIMIT 1")
    suspend fun getPartyById(id: String): PartyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertParty(party: PartyEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertParties(parties: List<PartyEntity>)

    // Sales
    @Query("SELECT * FROM sales ORDER BY createdAtUtc DESC")
    fun observeSales(): Flow<List<SaleEntity>>

    @Query("SELECT * FROM sales")
    suspend fun getAllSales(): List<SaleEntity>

    @Query("SELECT * FROM sales WHERE id = :id LIMIT 1")
    suspend fun getSaleById(id: String): SaleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSale(sale: SaleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSales(sales: List<SaleEntity>)

    @Query("DELETE FROM sales WHERE id = :saleId AND status = 'HELD'")
    suspend fun deleteHeldSale(saleId: String)

    // Sale Items
    @Query("SELECT * FROM sale_items WHERE saleId = :saleId")
    suspend fun getSaleItems(saleId: String): List<SaleItemEntity>

    @Query("SELECT * FROM sale_items")
    fun observeAllSaleItems(): Flow<List<SaleItemEntity>>

    @Query("SELECT * FROM sale_items")
    suspend fun getAllSaleItems(): List<SaleItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSaleItems(items: List<SaleItemEntity>)

    @Update
    suspend fun updateSaleItem(item: SaleItemEntity)

    // Sale Payments
    @Query("SELECT * FROM sale_payments WHERE saleId = :saleId")
    suspend fun getSalePayments(saleId: String): List<SalePaymentEntity>

    @Query("SELECT * FROM sale_payments")
    fun observeAllSalePayments(): Flow<List<SalePaymentEntity>>

    @Query("SELECT * FROM sale_payments")
    suspend fun getAllSalePayments(): List<SalePaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSalePayments(payments: List<SalePaymentEntity>)

    // Purchases
    @Query("SELECT * FROM purchases ORDER BY createdAtUtc DESC")
    fun observePurchases(): Flow<List<PurchaseEntity>>

    @Query("SELECT * FROM purchases")
    suspend fun getAllPurchases(): List<PurchaseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPurchase(purchase: PurchaseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchases(purchases: List<PurchaseEntity>)

    @Query("SELECT * FROM purchase_items WHERE purchaseId = :purchaseId")
    suspend fun getPurchaseItems(purchaseId: String): List<PurchaseItemEntity>

    @Query("SELECT * FROM purchase_items")
    suspend fun getAllPurchaseItems(): List<PurchaseItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchaseItems(items: List<PurchaseItemEntity>)

    // Stock Movements
    @Query("SELECT * FROM stock_movements ORDER BY createdAtUtc DESC LIMIT 300")
    fun observeRecentStockMovements(): Flow<List<StockMovementEntity>>

    @Query("SELECT * FROM stock_movements WHERE productId = :productId ORDER BY createdAtUtc DESC")
    fun observeStockMovementsForProduct(productId: String): Flow<List<StockMovementEntity>>

    @Query("SELECT * FROM stock_movements")
    suspend fun getAllStockMovements(): List<StockMovementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockMovement(movement: StockMovementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockMovements(movements: List<StockMovementEntity>)

    // Ledger Transactions
    @Query("SELECT * FROM ledger_transactions ORDER BY createdAtUtc DESC")
    fun observeAllLedgerTransactions(): Flow<List<LedgerTransactionEntity>>

    @Query("SELECT * FROM ledger_transactions WHERE partyId = :partyId ORDER BY createdAtUtc DESC")
    fun observeLedgerForParty(partyId: String): Flow<List<LedgerTransactionEntity>>

    @Query("SELECT * FROM ledger_transactions")
    suspend fun getAllLedgerTransactions(): List<LedgerTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLedgerTransaction(tx: LedgerTransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLedgerTransactions(txs: List<LedgerTransactionEntity>)

    // Expenses
    @Query("SELECT * FROM expenses ORDER BY createdAtUtc DESC")
    fun observeExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses")
    suspend fun getAllExpenses(): List<ExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpense(expense: ExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpenses(expenses: List<ExpenseEntity>)

    // Cash Sessions
    @Query("SELECT * FROM cash_sessions ORDER BY openedAtUtc DESC")
    fun observeCashSessions(): Flow<List<CashSessionEntity>>

    @Query("SELECT * FROM cash_sessions WHERE status = 'OPEN' ORDER BY openedAtUtc DESC LIMIT 1")
    suspend fun getOpenCashSession(): CashSessionEntity?

    @Query("SELECT * FROM cash_sessions")
    suspend fun getAllCashSessions(): List<CashSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCashSession(session: CashSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCashSessions(sessions: List<CashSessionEntity>)

    // Audit Logs
    @Query("SELECT * FROM audit_logs ORDER BY createdAtUtc DESC LIMIT 400")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs")
    suspend fun getAllAuditLogs(): List<AuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLogs(logs: List<AuditLogEntity>)

    // Backup Records
    @Query("SELECT * FROM backup_records ORDER BY createdAtUtc DESC")
    fun observeBackupRecords(): Flow<List<BackupRecordEntity>>

    @Query("SELECT * FROM backup_records")
    suspend fun getAllBackupRecords(): List<BackupRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBackupRecord(record: BackupRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBackupRecords(records: List<BackupRecordEntity>)

    // Clear helpers for atomic backup restore
    @Query("DELETE FROM sale_payments") suspend fun clearSalePayments()
    @Query("DELETE FROM sale_items") suspend fun clearSaleItems()
    @Query("DELETE FROM sales") suspend fun clearSales()
    @Query("DELETE FROM purchase_items") suspend fun clearPurchaseItems()
    @Query("DELETE FROM purchases") suspend fun clearPurchases()
    @Query("DELETE FROM stock_movements") suspend fun clearStockMovements()
    @Query("DELETE FROM ledger_transactions") suspend fun clearLedgerTransactions()
    @Query("DELETE FROM expenses") suspend fun clearExpenses()
    @Query("DELETE FROM cash_sessions") suspend fun clearCashSessions()
    @Query("DELETE FROM audit_logs") suspend fun clearAuditLogs()
    @Query("DELETE FROM backup_records") suspend fun clearBackupRecords()
    @Query("DELETE FROM products") suspend fun clearProducts()
    @Query("DELETE FROM parties") suspend fun clearParties()
    @Query("DELETE FROM categories") suspend fun clearCategories()
    @Query("DELETE FROM units") suspend fun clearUnits()
    @Query("DELETE FROM sessions") suspend fun clearSessions()
    @Query("DELETE FROM auth_attempts") suspend fun clearAuthAttempts()
    @Query("DELETE FROM users") suspend fun clearUsers()
    @Query("DELETE FROM business_settings") suspend fun clearSettings()
}
