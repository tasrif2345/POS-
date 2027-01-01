package com.example.data

import android.content.Context
import androidx.room.withTransaction
import com.example.core.Security
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Consistent encrypted snapshot backup & restore engine.
 * - Never copies a live WAL database file directly; queries a consistent snapshot inside a DB transaction.
 * - Encrypts the JSON snapshot with AES-256-GCM using a key derived from the backup password via PBKDF2
 *   so it can be restored on a different phone without depending on the old phone's Keystore.
 * - Before restore: verifies decryption + schema version + integrity checksum, writes a safety backup
 *   to app-private storage, then replaces all tables atomically inside a single transaction.
 */
class BackupManager(
    private val context: Context,
    private val db: PosDatabase,
    private val dao: PosDao
) {
    companion object {
        const val SCHEMA_VERSION = 1
    }

    data class BackupResult(
        val encryptedBytes: ByteArray,
        val sha256: String,
        val sizeBytes: Long,
        val recordCount: Int
    )

    data class RestoreSummary(
        val schemaVersion: Int,
        val exportedAtUtc: Long,
        val productCount: Int,
        val saleCount: Int,
        val partyCount: Int,
        val safetyBackupFile: String
    )

    suspend fun createEncryptedSnapshot(backupPassword: String): BackupResult = withContext(Dispatchers.IO) {
        require(backupPassword.length >= 6) { "Backup password must be at least 6 characters" }
        val root = db.withTransaction {
            val payload = JSONObject()
            val settings = dao.getSettings()
            if (settings != null) payload.put("settings", settingsToJson(settings))
            payload.put("users", JSONArray().apply { dao.getAllUsers().forEach { put(userToJson(it)) } })
            payload.put("categories", JSONArray().apply { dao.getAllCategories().forEach { put(categoryToJson(it)) } })
            payload.put("units", JSONArray().apply { dao.getAllUnits().forEach { put(unitToJson(it)) } })
            payload.put("products", JSONArray().apply { dao.getAllProducts().forEach { put(productToJson(it)) } })
            payload.put("parties", JSONArray().apply { dao.getAllParties().forEach { put(partyToJson(it)) } })
            payload.put("sales", JSONArray().apply { dao.getAllSales().forEach { put(saleToJson(it)) } })
            payload.put("saleItems", JSONArray().apply { dao.getAllSaleItems().forEach { put(saleItemToJson(it)) } })
            payload.put("salePayments", JSONArray().apply { dao.getAllSalePayments().forEach { put(salePaymentToJson(it)) } })
            payload.put("purchases", JSONArray().apply { dao.getAllPurchases().forEach { put(purchaseToJson(it)) } })
            payload.put("purchaseItems", JSONArray().apply { dao.getAllPurchaseItems().forEach { put(purchaseItemToJson(it)) } })
            payload.put("stockMovements", JSONArray().apply { dao.getAllStockMovements().forEach { put(stockMovementToJson(it)) } })
            payload.put("ledgerTransactions", JSONArray().apply { dao.getAllLedgerTransactions().forEach { put(ledgerToJson(it)) } })
            payload.put("expenses", JSONArray().apply { dao.getAllExpenses().forEach { put(expenseToJson(it)) } })
            payload.put("cashSessions", JSONArray().apply { dao.getAllCashSessions().forEach { put(cashSessionToJson(it)) } })
            payload.put("auditLogs", JSONArray().apply { dao.getAllAuditLogs().forEach { put(auditToJson(it)) } })
            payload.put("backupRecords", JSONArray().apply { dao.getAllBackupRecords().forEach { put(backupRecordToJson(it)) } })

            val payloadBytes = payload.toString().toByteArray(Charsets.UTF_8)
            JSONObject().apply {
                put("app", "LoosPOS")
                put("schemaVersion", SCHEMA_VERSION)
                put("exportedAtUtc", System.currentTimeMillis())
                put("payloadSha256", Security.sha256Hex(payloadBytes))
                put("payload", payload)
            }
        }

        val plainBytes = root.toString().toByteArray(Charsets.UTF_8)
        val encrypted = Security.encryptBackupBytes(plainBytes, backupPassword)
        val sha = Security.sha256Hex(encrypted)
        val payloadObj = root.getJSONObject("payload")
        val count = payloadObj.getJSONArray("products").length() +
            payloadObj.getJSONArray("sales").length() +
            payloadObj.getJSONArray("parties").length()

        BackupResult(
            encryptedBytes = encrypted,
            sha256 = sha,
            sizeBytes = encrypted.size.toLong(),
            recordCount = count
        )
    }

    suspend fun restoreFromEncryptedSnapshot(
        encryptedBytes: ByteArray,
        backupPassword: String,
        actorUserId: String,
        actorName: String
    ): RestoreSummary = withContext(Dispatchers.IO) {
        val decrypted = try {
            Security.decryptBackupBytes(encryptedBytes, backupPassword)
        } catch (e: Exception) {
            throw IllegalArgumentException("Could not decrypt backup. Check your password or file integrity.")
        }

        val root = JSONObject(String(decrypted, Charsets.UTF_8))
        val appId = root.optString("app")
        require(appId == "LoosPOS" || appId == "UniversalPOS") { "Not a valid Loos POS backup file" }
        val version = root.optInt("schemaVersion", -1)
        require(version == SCHEMA_VERSION) { "Unsupported backup schema version: $version" }
        val exportedAt = root.optLong("exportedAtUtc", 0L)
        val payload = root.getJSONObject("payload")
        val expectedSha = root.optString("payloadSha256", "")
        val actualSha = Security.sha256Hex(payload.toString().toByteArray(Charsets.UTF_8))
        require(expectedSha.isEmpty() || expectedSha == actualSha) { "Backup integrity check failed" }

        // Take a local pre-restore safety snapshot first
        val safetyDir = File(context.filesDir, "safety_backups").apply { mkdirs() }
        val safetyFile = File(safetyDir, "pre_restore_${System.currentTimeMillis()}.upos")
        val safetyBytes = createEncryptedSnapshot(backupPassword).encryptedBytes
        safetyFile.writeBytes(safetyBytes)

        val settings = payload.optJSONObject("settings")?.let(::settingsFromJson)
        val users = payload.optJSONArray("users").mapObjects(::userFromJson)
        val categories = payload.optJSONArray("categories").mapObjects(::categoryFromJson)
        val units = payload.optJSONArray("units").mapObjects(::unitFromJson)
        val products = payload.optJSONArray("products").mapObjects(::productFromJson)
        val parties = payload.optJSONArray("parties").mapObjects(::partyFromJson)
        val sales = payload.optJSONArray("sales").mapObjects(::saleFromJson)
        val saleItems = payload.optJSONArray("saleItems").mapObjects(::saleItemFromJson)
        val salePayments = payload.optJSONArray("salePayments").mapObjects(::salePaymentFromJson)
        val purchases = payload.optJSONArray("purchases").mapObjects(::purchaseFromJson)
        val purchaseItems = payload.optJSONArray("purchaseItems").mapObjects(::purchaseItemFromJson)
        val stockMovements = payload.optJSONArray("stockMovements").mapObjects(::stockMovementFromJson)
        val ledger = payload.optJSONArray("ledgerTransactions").mapObjects(::ledgerFromJson)
        val expenses = payload.optJSONArray("expenses").mapObjects(::expenseFromJson)
        val cashSessions = payload.optJSONArray("cashSessions").mapObjects(::cashSessionFromJson)
        val auditLogs = payload.optJSONArray("auditLogs").mapObjects(::auditFromJson)
        val backupRecords = payload.optJSONArray("backupRecords").mapObjects(::backupRecordFromJson)

        require(users.isNotEmpty() && settings != null) { "Backup is missing required shop or owner records" }

        db.withTransaction {
            // Clear children before parents for FK integrity
            dao.clearSalePayments()
            dao.clearSaleItems()
            dao.clearSales()
            dao.clearPurchaseItems()
            dao.clearPurchases()
            dao.clearStockMovements()
            dao.clearLedgerTransactions()
            dao.clearExpenses()
            dao.clearCashSessions()
            dao.clearAuditLogs()
            dao.clearBackupRecords()
            dao.clearProducts()
            dao.clearParties()
            dao.clearCategories()
            dao.clearUnits()
            dao.clearSessions()
            dao.clearAuthAttempts()
            dao.clearUsers()
            dao.clearSettings()

            // Re-insert parents before children
            dao.upsertSettings(settings)
            dao.insertUsers(users)
            dao.insertCategories(categories)
            dao.insertUnits(units)
            dao.insertProducts(products)
            dao.insertParties(parties)
            dao.insertSales(sales)
            dao.insertSaleItems(saleItems)
            dao.insertSalePayments(salePayments)
            dao.insertPurchases(purchases)
            dao.insertPurchaseItems(purchaseItems)
            dao.insertStockMovements(stockMovements)
            dao.insertLedgerTransactions(ledger)
            dao.insertExpenses(expenses)
            dao.insertCashSessions(cashSessions)
            dao.insertAuditLogs(auditLogs)
            dao.insertBackupRecords(backupRecords)
            dao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    action = "BACKUP_RESTORED",
                    actorUserId = actorUserId,
                    actorNameSnapshot = actorName,
                    entityType = "DATABASE",
                    summary = "Restored ${products.size} products, ${sales.size} sales, ${parties.size} parties"
                )
            )
        }

        RestoreSummary(
            schemaVersion = version,
            exportedAtUtc = exportedAt,
            productCount = products.size,
            saleCount = sales.size,
            partyCount = parties.size,
            safetyBackupFile = safetyFile.name
        )
    }

    private fun <T> JSONArray?.mapObjects(mapper: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        val list = mutableListOf<T>()
        for (i in 0 until length()) list.add(mapper(getJSONObject(i)))
        return list
    }

    private fun settingsToJson(s: BusinessSettingsEntity) = JSONObject().apply {
        put("id", s.id); put("shopName", s.shopName); put("ownerName", s.ownerName)
        put("phone", s.phone); put("address", s.address); put("taxNumber", s.taxNumber)
        put("languageCode", s.languageCode); put("themeMode", s.themeMode)
        put("taxEnabled", s.taxEnabled); put("taxRateBps", s.taxRateBps); put("taxMode", s.taxMode)
        put("roundToWholeTaka", s.roundToWholeTaka); put("allowNegativeStock", s.allowNegativeStock)
        put("autoLockMinutes", s.autoLockMinutes); put("invoicePrefix", s.invoicePrefix)
        put("nextInvoiceSeq", s.nextInvoiceSeq); put("printerWidthMm", s.printerWidthMm)
        put("bluetoothPrinterName", s.bluetoothPrinterName); put("receiptFooter", s.receiptFooter)
        put("setupCompleted", s.setupCompleted)
        put("featureWholesalePrice", s.featureWholesalePrice); put("featureCustomerDue", s.featureCustomerDue)
        put("featureSupplierDue", s.featureSupplierDue); put("featureExpenses", s.featureExpenses)
        put("featureHoldBills", s.featureHoldBills); put("featureSplitPayments", s.featureSplitPayments)
        put("featureBarcodeScan", s.featureBarcodeScan)
        put("lastExternalBackupUtc", s.lastExternalBackupUtc ?: JSONObject.NULL)
        put("updatedAtUtc", s.updatedAtUtc)
    }

    private fun settingsFromJson(j: JSONObject) = BusinessSettingsEntity(
        id = j.optString("id", "default"),
        shopName = j.optString("shopName"),
        ownerName = j.optString("ownerName"),
        phone = j.optString("phone"),
        address = j.optString("address"),
        taxNumber = j.optString("taxNumber"),
        languageCode = j.optString("languageCode", "bn"),
        themeMode = j.optString("themeMode", "SYSTEM"),
        taxEnabled = j.optBoolean("taxEnabled", false),
        taxRateBps = j.optInt("taxRateBps", 500),
        taxMode = j.optString("taxMode", "EXCLUSIVE"),
        roundToWholeTaka = j.optBoolean("roundToWholeTaka", false),
        allowNegativeStock = j.optBoolean("allowNegativeStock", false),
        autoLockMinutes = j.optInt("autoLockMinutes", 15),
        invoicePrefix = j.optString("invoicePrefix", "INV"),
        nextInvoiceSeq = j.optLong("nextInvoiceSeq", 1L),
        printerWidthMm = j.optInt("printerWidthMm", 58),
        bluetoothPrinterName = j.optString("bluetoothPrinterName"),
        receiptFooter = j.optString("receiptFooter"),
        setupCompleted = j.optBoolean("setupCompleted", true),
        featureWholesalePrice = j.optBoolean("featureWholesalePrice", true),
        featureCustomerDue = j.optBoolean("featureCustomerDue", true),
        featureSupplierDue = j.optBoolean("featureSupplierDue", true),
        featureExpenses = j.optBoolean("featureExpenses", true),
        featureHoldBills = j.optBoolean("featureHoldBills", true),
        featureSplitPayments = j.optBoolean("featureSplitPayments", true),
        featureBarcodeScan = j.optBoolean("featureBarcodeScan", true),
        lastExternalBackupUtc = if (j.isNull("lastExternalBackupUtc")) null else j.optLong("lastExternalBackupUtc"),
        updatedAtUtc = j.optLong("updatedAtUtc", System.currentTimeMillis())
    )

    private fun userToJson(u: UserEntity) = JSONObject().apply {
        put("id", u.id); put("name", u.name); put("username", u.username)
        put("email", u.email ?: JSONObject.NULL); put("shopName", u.shopName)
        put("role", u.role)
        put("passwordHash", u.passwordHash); put("passwordSalt", u.passwordSalt)
        put("pinHash", u.pinHash); put("pinSalt", u.pinSalt)
        put("recoveryKeyHash", u.recoveryKeyHash ?: JSONObject.NULL)
        put("recoveryKeySalt", u.recoveryKeySalt ?: JSONObject.NULL)
        put("maxDiscountBps", u.maxDiscountBps); put("canSeeCostProfit", u.canSeeCostProfit)
        put("active", u.active)
        put("lastLoginAtUtc", u.lastLoginAtUtc ?: JSONObject.NULL)
        put("createdAtUtc", u.createdAtUtc); put("updatedAtUtc", u.updatedAtUtc)
    }

    private fun userFromJson(j: JSONObject) = UserEntity(
        id = j.getString("id"), name = j.getString("name"), username = j.getString("username"),
        email = if (j.isNull("email")) null else j.optString("email").ifBlank { null },
        shopName = j.optString("shopName", ""),
        role = j.getString("role"), passwordHash = j.getString("passwordHash"), passwordSalt = j.getString("passwordSalt"),
        pinHash = j.optString("pinHash", ""), pinSalt = j.optString("pinSalt", ""),
        recoveryKeyHash = if (j.isNull("recoveryKeyHash")) null else j.optString("recoveryKeyHash"),
        recoveryKeySalt = if (j.isNull("recoveryKeySalt")) null else j.optString("recoveryKeySalt"),
        maxDiscountBps = j.optInt("maxDiscountBps", 500), canSeeCostProfit = j.optBoolean("canSeeCostProfit", false),
        active = j.optBoolean("active", true),
        lastLoginAtUtc = if (j.isNull("lastLoginAtUtc")) null else j.optLong("lastLoginAtUtc"),
        createdAtUtc = j.optLong("createdAtUtc", System.currentTimeMillis()),
        updatedAtUtc = j.optLong("updatedAtUtc", System.currentTimeMillis())
    )

    private fun categoryToJson(c: CategoryEntity) = JSONObject().apply {
        put("id", c.id); put("nameBn", c.nameBn); put("nameEn", c.nameEn); put("archived", c.archived); put("createdAtUtc", c.createdAtUtc)
    }
    private fun categoryFromJson(j: JSONObject) = CategoryEntity(
        id = j.getString("id"), nameBn = j.getString("nameBn"), nameEn = j.getString("nameEn"),
        archived = j.optBoolean("archived", false), createdAtUtc = j.optLong("createdAtUtc", 0L)
    )

    private fun unitToJson(u: UnitEntity) = JSONObject().apply {
        put("id", u.id); put("code", u.code); put("nameBn", u.nameBn); put("nameEn", u.nameEn)
        put("baseFactorMilli", u.baseFactorMilli); put("archived", u.archived)
    }
    private fun unitFromJson(j: JSONObject) = UnitEntity(
        id = j.getString("id"), code = j.getString("code"), nameBn = j.getString("nameBn"), nameEn = j.getString("nameEn"),
        baseFactorMilli = j.optLong("baseFactorMilli", 1000L), archived = j.optBoolean("archived", false)
    )

    private fun productToJson(p: ProductEntity) = JSONObject().apply {
        put("id", p.id); put("name", p.name); put("sku", p.sku)
        put("categoryId", p.categoryId ?: JSONObject.NULL)
        put("barcode", p.barcode); put("secondaryBarcode", p.secondaryBarcode); put("unitId", p.unitId)
        put("costPaisa", p.costPaisa); put("retailPricePaisa", p.retailPricePaisa); put("wholesalePricePaisa", p.wholesalePricePaisa)
        put("stockQtyMilli", p.stockQtyMilli); put("minStockMilli", p.minStockMilli); put("archived", p.archived)
        put("createdAtUtc", p.createdAtUtc); put("updatedAtUtc", p.updatedAtUtc)
    }
    private fun productFromJson(j: JSONObject) = ProductEntity(
        id = j.getString("id"), name = j.getString("name"), sku = j.optString("sku"),
        categoryId = if (j.isNull("categoryId")) null else j.optString("categoryId"),
        barcode = j.optString("barcode"), secondaryBarcode = j.optString("secondaryBarcode"), unitId = j.getString("unitId"),
        costPaisa = j.optLong("costPaisa"), retailPricePaisa = j.optLong("retailPricePaisa"), wholesalePricePaisa = j.optLong("wholesalePricePaisa"),
        stockQtyMilli = j.optLong("stockQtyMilli"), minStockMilli = j.optLong("minStockMilli"),
        archived = j.optBoolean("archived", false),
        createdAtUtc = j.optLong("createdAtUtc", 0L), updatedAtUtc = j.optLong("updatedAtUtc", 0L)
    )

    private fun partyToJson(p: PartyEntity) = JSONObject().apply {
        put("id", p.id); put("type", p.type); put("name", p.name); put("phone", p.phone); put("address", p.address)
        put("openingBalancePaisa", p.openingBalancePaisa); put("balancePaisa", p.balancePaisa)
        put("archived", p.archived); put("createdAtUtc", p.createdAtUtc)
    }
    private fun partyFromJson(j: JSONObject) = PartyEntity(
        id = j.getString("id"), type = j.getString("type"), name = j.getString("name"),
        phone = j.optString("phone"), address = j.optString("address"),
        openingBalancePaisa = j.optLong("openingBalancePaisa"), balancePaisa = j.optLong("balancePaisa"),
        archived = j.optBoolean("archived", false), createdAtUtc = j.optLong("createdAtUtc", 0L)
    )

    private fun saleToJson(s: SaleEntity) = JSONObject().apply {
        put("id", s.id); put("invoiceNumber", s.invoiceNumber); put("status", s.status)
        put("customerId", s.customerId ?: JSONObject.NULL); put("customerNameSnapshot", s.customerNameSnapshot)
        put("subtotalPaisa", s.subtotalPaisa); put("itemDiscountTotalPaisa", s.itemDiscountTotalPaisa)
        put("billDiscountType", s.billDiscountType); put("billDiscountValue", s.billDiscountValue); put("billDiscountPaisa", s.billDiscountPaisa)
        put("taxPaisa", s.taxPaisa); put("taxModeSnapshot", s.taxModeSnapshot); put("roundingPaisa", s.roundingPaisa)
        put("grandTotalPaisa", s.grandTotalPaisa); put("netSalesExTaxPaisa", s.netSalesExTaxPaisa); put("cogsTotalPaisa", s.cogsTotalPaisa)
        put("paidPaisa", s.paidPaisa); put("duePaisa", s.duePaisa); put("returnedTotalPaisa", s.returnedTotalPaisa)
        put("reason", s.reason); put("notes", s.notes); put("createdByUserId", s.createdByUserId)
        put("approvedByUserId", s.approvedByUserId ?: JSONObject.NULL); put("createdAtUtc", s.createdAtUtc)
    }
    private fun saleFromJson(j: JSONObject) = SaleEntity(
        id = j.getString("id"), invoiceNumber = j.getString("invoiceNumber"), status = j.getString("status"),
        customerId = if (j.isNull("customerId")) null else j.optString("customerId"),
        customerNameSnapshot = j.optString("customerNameSnapshot", "Walk-in"),
        subtotalPaisa = j.optLong("subtotalPaisa"), itemDiscountTotalPaisa = j.optLong("itemDiscountTotalPaisa"),
        billDiscountType = j.optString("billDiscountType", "FIXED"), billDiscountValue = j.optLong("billDiscountValue"),
        billDiscountPaisa = j.optLong("billDiscountPaisa"), taxPaisa = j.optLong("taxPaisa"),
        taxModeSnapshot = j.optString("taxModeSnapshot", "EXCLUSIVE"), roundingPaisa = j.optLong("roundingPaisa"),
        grandTotalPaisa = j.optLong("grandTotalPaisa"), netSalesExTaxPaisa = j.optLong("netSalesExTaxPaisa"),
        cogsTotalPaisa = j.optLong("cogsTotalPaisa"), paidPaisa = j.optLong("paidPaisa"), duePaisa = j.optLong("duePaisa"),
        returnedTotalPaisa = j.optLong("returnedTotalPaisa"), reason = j.optString("reason"), notes = j.optString("notes"),
        createdByUserId = j.getString("createdByUserId"),
        approvedByUserId = if (j.isNull("approvedByUserId")) null else j.optString("approvedByUserId"),
        createdAtUtc = j.optLong("createdAtUtc", 0L)
    )

    private fun saleItemToJson(i: SaleItemEntity) = JSONObject().apply {
        put("id", i.id); put("saleId", i.saleId); put("productId", i.productId)
        put("productNameSnapshot", i.productNameSnapshot); put("unitCodeSnapshot", i.unitCodeSnapshot)
        put("qtyMilli", i.qtyMilli); put("returnedQtyMilli", i.returnedQtyMilli)
        put("unitPricePaisa", i.unitPricePaisa); put("unitCostPaisaAtSale", i.unitCostPaisaAtSale)
        put("discountType", i.discountType); put("discountValue", i.discountValue); put("discountPaisa", i.discountPaisa)
        put("lineTotalPaisa", i.lineTotalPaisa)
    }
    private fun saleItemFromJson(j: JSONObject) = SaleItemEntity(
        id = j.getString("id"), saleId = j.getString("saleId"), productId = j.getString("productId"),
        productNameSnapshot = j.getString("productNameSnapshot"), unitCodeSnapshot = j.getString("unitCodeSnapshot"),
        qtyMilli = j.optLong("qtyMilli"), returnedQtyMilli = j.optLong("returnedQtyMilli"),
        unitPricePaisa = j.optLong("unitPricePaisa"), unitCostPaisaAtSale = j.optLong("unitCostPaisaAtSale"),
        discountType = j.optString("discountType", "FIXED"), discountValue = j.optLong("discountValue"),
        discountPaisa = j.optLong("discountPaisa"), lineTotalPaisa = j.optLong("lineTotalPaisa")
    )

    private fun salePaymentToJson(p: SalePaymentEntity) = JSONObject().apply {
        put("id", p.id); put("saleId", p.saleId); put("method", p.method); put("amountPaisa", p.amountPaisa)
        put("reference", p.reference); put("createdAtUtc", p.createdAtUtc)
    }
    private fun salePaymentFromJson(j: JSONObject) = SalePaymentEntity(
        id = j.getString("id"), saleId = j.getString("saleId"), method = j.getString("method"),
        amountPaisa = j.optLong("amountPaisa"), reference = j.optString("reference"), createdAtUtc = j.optLong("createdAtUtc", 0L)
    )

    private fun purchaseToJson(p: PurchaseEntity) = JSONObject().apply {
        put("id", p.id); put("invoiceNumber", p.invoiceNumber); put("supplierId", p.supplierId ?: JSONObject.NULL)
        put("supplierNameSnapshot", p.supplierNameSnapshot); put("status", p.status)
        put("totalPaisa", p.totalPaisa); put("paidPaisa", p.paidPaisa); put("duePaisa", p.duePaisa)
        put("paymentMethod", p.paymentMethod); put("notes", p.notes); put("createdByUserId", p.createdByUserId); put("createdAtUtc", p.createdAtUtc)
    }
    private fun purchaseFromJson(j: JSONObject) = PurchaseEntity(
        id = j.getString("id"), invoiceNumber = j.getString("invoiceNumber"),
        supplierId = if (j.isNull("supplierId")) null else j.optString("supplierId"),
        supplierNameSnapshot = j.optString("supplierNameSnapshot"), status = j.optString("status", "COMPLETED"),
        totalPaisa = j.optLong("totalPaisa"), paidPaisa = j.optLong("paidPaisa"), duePaisa = j.optLong("duePaisa"),
        paymentMethod = j.optString("paymentMethod", "CASH"), notes = j.optString("notes"),
        createdByUserId = j.getString("createdByUserId"), createdAtUtc = j.optLong("createdAtUtc", 0L)
    )

    private fun purchaseItemToJson(i: PurchaseItemEntity) = JSONObject().apply {
        put("id", i.id); put("purchaseId", i.purchaseId); put("productId", i.productId)
        put("productNameSnapshot", i.productNameSnapshot); put("unitCodeSnapshot", i.unitCodeSnapshot)
        put("qtyMilli", i.qtyMilli); put("unitCostPaisa", i.unitCostPaisa); put("lineTotalPaisa", i.lineTotalPaisa)
    }
    private fun purchaseItemFromJson(j: JSONObject) = PurchaseItemEntity(
        id = j.getString("id"), purchaseId = j.getString("purchaseId"), productId = j.getString("productId"),
        productNameSnapshot = j.getString("productNameSnapshot"), unitCodeSnapshot = j.getString("unitCodeSnapshot"),
        qtyMilli = j.optLong("qtyMilli"), unitCostPaisa = j.optLong("unitCostPaisa"), lineTotalPaisa = j.optLong("lineTotalPaisa")
    )

    private fun stockMovementToJson(m: StockMovementEntity) = JSONObject().apply {
        put("id", m.id); put("productId", m.productId); put("productNameSnapshot", m.productNameSnapshot)
        put("type", m.type); put("deltaQtyMilli", m.deltaQtyMilli); put("balanceAfterMilli", m.balanceAfterMilli)
        put("unitCostPaisa", m.unitCostPaisa); put("refType", m.refType); put("refId", m.refId)
        put("note", m.note); put("actorUserId", m.actorUserId); put("createdAtUtc", m.createdAtUtc)
    }
    private fun stockMovementFromJson(j: JSONObject) = StockMovementEntity(
        id = j.getString("id"), productId = j.getString("productId"), productNameSnapshot = j.getString("productNameSnapshot"),
        type = j.getString("type"), deltaQtyMilli = j.optLong("deltaQtyMilli"), balanceAfterMilli = j.optLong("balanceAfterMilli"),
        unitCostPaisa = j.optLong("unitCostPaisa"), refType = j.optString("refType"), refId = j.optString("refId"),
        note = j.optString("note"), actorUserId = j.getString("actorUserId"), createdAtUtc = j.optLong("createdAtUtc", 0L)
    )

    private fun ledgerToJson(t: LedgerTransactionEntity) = JSONObject().apply {
        put("id", t.id); put("partyId", t.partyId); put("partyType", t.partyType); put("type", t.type)
        put("amountPaisa", t.amountPaisa); put("paymentMethod", t.paymentMethod); put("refId", t.refId)
        put("note", t.note); put("actorUserId", t.actorUserId); put("createdAtUtc", t.createdAtUtc)
    }
    private fun ledgerFromJson(j: JSONObject) = LedgerTransactionEntity(
        id = j.getString("id"), partyId = j.getString("partyId"), partyType = j.getString("partyType"),
        type = j.getString("type"), amountPaisa = j.optLong("amountPaisa"), paymentMethod = j.optString("paymentMethod", "CASH"),
        refId = j.optString("refId"), note = j.optString("note"), actorUserId = j.getString("actorUserId"),
        createdAtUtc = j.optLong("createdAtUtc", 0L)
    )

    private fun expenseToJson(e: ExpenseEntity) = JSONObject().apply {
        put("id", e.id); put("category", e.category); put("title", e.title); put("amountPaisa", e.amountPaisa)
        put("paymentMethod", e.paymentMethod); put("note", e.note); put("createdByUserId", e.createdByUserId)
        put("createdAtUtc", e.createdAtUtc); put("updatedAtUtc", e.updatedAtUtc)
    }
    private fun expenseFromJson(j: JSONObject) = ExpenseEntity(
        id = j.getString("id"), category = j.getString("category"), title = j.getString("title"),
        amountPaisa = j.optLong("amountPaisa"), paymentMethod = j.optString("paymentMethod", "CASH"),
        note = j.optString("note"), createdByUserId = j.getString("createdByUserId"),
        createdAtUtc = j.optLong("createdAtUtc", 0L), updatedAtUtc = j.optLong("updatedAtUtc", 0L)
    )

    private fun cashSessionToJson(s: CashSessionEntity) = JSONObject().apply {
        put("id", s.id); put("status", s.status); put("openingCashPaisa", s.openingCashPaisa)
        put("cashSalesPaisa", s.cashSalesPaisa); put("cashCollectionsPaisa", s.cashCollectionsPaisa)
        put("cashExpensesPaisa", s.cashExpensesPaisa); put("cashSupplierPaymentsPaisa", s.cashSupplierPaymentsPaisa)
        put("expectedCashPaisa", s.expectedCashPaisa); put("countedCashPaisa", s.countedCashPaisa)
        put("differencePaisa", s.differencePaisa); put("notes", s.notes)
        put("openedByUserId", s.openedByUserId); put("closedByUserId", s.closedByUserId ?: JSONObject.NULL)
        put("openedAtUtc", s.openedAtUtc); put("closedAtUtc", s.closedAtUtc ?: JSONObject.NULL)
    }
    private fun cashSessionFromJson(j: JSONObject) = CashSessionEntity(
        id = j.getString("id"), status = j.getString("status"), openingCashPaisa = j.optLong("openingCashPaisa"),
        cashSalesPaisa = j.optLong("cashSalesPaisa"), cashCollectionsPaisa = j.optLong("cashCollectionsPaisa"),
        cashExpensesPaisa = j.optLong("cashExpensesPaisa"), cashSupplierPaymentsPaisa = j.optLong("cashSupplierPaymentsPaisa"),
        expectedCashPaisa = j.optLong("expectedCashPaisa"), countedCashPaisa = j.optLong("countedCashPaisa"),
        differencePaisa = j.optLong("differencePaisa"), notes = j.optString("notes"),
        openedByUserId = j.getString("openedByUserId"),
        closedByUserId = if (j.isNull("closedByUserId")) null else j.optString("closedByUserId"),
        openedAtUtc = j.optLong("openedAtUtc", 0L),
        closedAtUtc = if (j.isNull("closedAtUtc")) null else j.optLong("closedAtUtc")
    )

    private fun auditToJson(a: AuditLogEntity) = JSONObject().apply {
        put("id", a.id); put("action", a.action); put("actorUserId", a.actorUserId)
        put("actorNameSnapshot", a.actorNameSnapshot); put("entityType", a.entityType)
        put("entityId", a.entityId); put("summary", a.summary); put("createdAtUtc", a.createdAtUtc)
    }
    private fun auditFromJson(j: JSONObject) = AuditLogEntity(
        id = j.getString("id"), action = j.getString("action"), actorUserId = j.getString("actorUserId"),
        actorNameSnapshot = j.getString("actorNameSnapshot"), entityType = j.optString("entityType"),
        entityId = j.optString("entityId"), summary = j.getString("summary"), createdAtUtc = j.optLong("createdAtUtc", 0L)
    )

    private fun backupRecordToJson(b: BackupRecordEntity) = JSONObject().apply {
        put("id", b.id); put("fileName", b.fileName); put("sizeBytes", b.sizeBytes); put("sha256", b.sha256)
        put("externalSaved", b.externalSaved); put("verified", b.verified); put("createdAtUtc", b.createdAtUtc)
    }
    private fun backupRecordFromJson(j: JSONObject) = BackupRecordEntity(
        id = j.getString("id"), fileName = j.getString("fileName"), sizeBytes = j.optLong("sizeBytes"),
        sha256 = j.getString("sha256"), externalSaved = j.optBoolean("externalSaved", false),
        verified = j.optBoolean("verified", true), createdAtUtc = j.optLong("createdAtUtc", 0L)
    )
}
