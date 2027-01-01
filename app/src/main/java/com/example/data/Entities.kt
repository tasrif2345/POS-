package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "business_settings")
data class BusinessSettingsEntity(
    @PrimaryKey val id: String = "default",
    val shopName: String = "",
    val ownerName: String = "",
    val phone: String = "",
    val address: String = "",
    val taxNumber: String = "",
    val languageCode: String = "bn", // Default Bengali
    val themeMode: String = "SYSTEM", // LIGHT, DARK, SYSTEM
    val taxEnabled: Boolean = false,
    val taxRateBps: Int = 500, // 5.00%
    val taxMode: String = "EXCLUSIVE", // EXCLUSIVE, INCLUSIVE
    val roundToWholeTaka: Boolean = false,
    val allowNegativeStock: Boolean = false,
    val autoLockMinutes: Int = 15,
    val invoicePrefix: String = "INV",
    val nextInvoiceSeq: Long = 1L,
    val printerWidthMm: Int = 58, // 58 or 80
    val bluetoothPrinterName: String = "",
    val receiptFooter: String = "ধন্যবাদ! আবার আসবেন।",
    val setupCompleted: Boolean = false,
    // Configurable Business Feature Engine flags (disabling never deletes history)
    val featureWholesalePrice: Boolean = true,
    val featureCustomerDue: Boolean = true,
    val featureSupplierDue: Boolean = true,
    val featureExpenses: Boolean = true,
    val featureHoldBills: Boolean = true,
    val featureSplitPayments: Boolean = true,
    val featureBarcodeScan: Boolean = true,
    // V2-ready schema flags (unused in V1)
    val featureVariantsV2: Boolean = false,
    val featureBatchExpiryV2: Boolean = false,
    val featureSerialWarrantyV2: Boolean = false,
    val lastExternalBackupUtc: Long? = null,
    val updatedAtUtc: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "users",
    indices = [
        Index(value = ["username"], unique = true),
        Index(value = ["email"], unique = true),
        Index(value = ["role"])
    ]
)
data class UserEntity(
    @PrimaryKey val id: String,
    val name: String,
    val username: String,
    val email: String? = null,
    val shopName: String = "",
    val role: String, // OWNER, MANAGER, CASHIER
    val passwordHash: String,
    val passwordSalt: String,
    val pinHash: String = "",
    val pinSalt: String = "",
    val recoveryKeyHash: String? = null,
    val recoveryKeySalt: String? = null,
    val maxDiscountBps: Int = 500, // Cashier default 5%
    val canSeeCostProfit: Boolean = false, // Optional for Manager
    val active: Boolean = true,
    val failedAttempts: Int = 0,
    val lockedUntilUtc: Long = 0L,
    val lastLoginAtUtc: Long? = null,
    val createdAtUtc: Long = System.currentTimeMillis(),
    val updatedAtUtc: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "sessions",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["userId"]),
        Index(value = ["tokenHash"], unique = true),
        Index(value = ["active"])
    ]
)
data class SessionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val role: String,
    val tokenHash: String, // SHA-256 hash of session token (never plaintext)
    val issuedAtUtc: Long = System.currentTimeMillis(),
    val expiresAtUtc: Long,
    val revokedAtUtc: Long? = null,
    val active: Boolean = true
)

@Entity(
    tableName = "auth_attempts",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["userId"]),
        Index(value = ["createdAtUtc"])
    ]
)
data class AuthAttemptEntity(
    @PrimaryKey val id: String,
    val userId: String? = null,
    val roleAttempted: String = "",
    val emailAttempted: String = "",
    val method: String, // PASSWORD, PIN, RECOVERY, REGISTER
    val success: Boolean,
    val reason: String = "",
    val createdAtUtc: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "categories",
    indices = [Index(value = ["nameEn"])]
)
data class CategoryEntity(
    @PrimaryKey val id: String,
    val nameBn: String,
    val nameEn: String,
    val archived: Boolean = false,
    val createdAtUtc: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "units",
    indices = [Index(value = ["code"], unique = true)]
)
data class UnitEntity(
    @PrimaryKey val id: String,
    val code: String,
    val nameBn: String,
    val nameEn: String,
    val baseFactorMilli: Long = 1000L, // 1.000 = base unit, 12000 = dozen
    val archived: Boolean = false
)

@Entity(
    tableName = "products",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = UnitEntity::class,
            parentColumns = ["id"],
            childColumns = ["unitId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["categoryId"]),
        Index(value = ["unitId"]),
        Index(value = ["name"]),
        Index(value = ["barcode"]),
        Index(value = ["sku"])
    ]
)
data class ProductEntity(
    @PrimaryKey val id: String,
    val name: String,
    val sku: String = "",
    val categoryId: String? = null,
    val barcode: String = "",
    val secondaryBarcode: String = "",
    val unitId: String,
    val costPaisa: Long = 0L, // Moving weighted average cost
    val retailPricePaisa: Long,
    val wholesalePricePaisa: Long = 0L,
    val stockQtyMilli: Long = 0L,
    val minStockMilli: Long = 0L,
    val imageUri: String? = null,
    val archived: Boolean = false,
    // V2-ready nullable extension columns
    val variantGroupId: String? = null,
    val trackBatch: Boolean = false,
    val trackSerial: Boolean = false,
    val createdAtUtc: Long = System.currentTimeMillis(),
    val updatedAtUtc: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "parties",
    indices = [Index(value = ["type"]), Index(value = ["name"])]
)
data class PartyEntity(
    @PrimaryKey val id: String,
    val type: String, // CUSTOMER, SUPPLIER
    val name: String,
    val phone: String = "",
    val address: String = "",
    val openingBalancePaisa: Long = 0L,
    val balancePaisa: Long = 0L, // Customer owes us (>0) or we owe Supplier (>0)
    val archived: Boolean = false,
    val createdAtUtc: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "sales",
    indices = [
        Index(value = ["invoiceNumber"], unique = true),
        Index(value = ["createdAtUtc"]),
        Index(value = ["customerId"]),
        Index(value = ["status"])
    ]
)
data class SaleEntity(
    @PrimaryKey val id: String,
    val invoiceNumber: String,
    val status: String, // COMPLETED, HELD, VOIDED, PARTIAL_RETURN, RETURNED
    val customerId: String? = null,
    val customerNameSnapshot: String = "Walk-in",
    val subtotalPaisa: Long = 0L,
    val itemDiscountTotalPaisa: Long = 0L,
    val billDiscountType: String = "FIXED", // FIXED, PERCENT
    val billDiscountValue: Long = 0L,
    val billDiscountPaisa: Long = 0L,
    val taxPaisa: Long = 0L,
    val taxModeSnapshot: String = "EXCLUSIVE",
    val roundingPaisa: Long = 0L,
    val grandTotalPaisa: Long = 0L,
    val netSalesExTaxPaisa: Long = 0L,
    val cogsTotalPaisa: Long = 0L,
    val paidPaisa: Long = 0L,
    val duePaisa: Long = 0L,
    val returnedTotalPaisa: Long = 0L,
    val reason: String = "",
    val notes: String = "",
    val createdByUserId: String,
    val approvedByUserId: String? = null,
    val createdAtUtc: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "sale_items",
    foreignKeys = [
        ForeignKey(
            entity = SaleEntity::class,
            parentColumns = ["id"],
            childColumns = ["saleId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["saleId"]), Index(value = ["productId"])]
)
data class SaleItemEntity(
    @PrimaryKey val id: String,
    val saleId: String,
    val productId: String,
    val productNameSnapshot: String,
    val unitCodeSnapshot: String,
    val qtyMilli: Long,
    val returnedQtyMilli: Long = 0L,
    val unitPricePaisa: Long,
    val unitCostPaisaAtSale: Long, // Snapshot cost for exact historical profit
    val discountType: String = "FIXED",
    val discountValue: Long = 0L,
    val discountPaisa: Long = 0L,
    val lineTotalPaisa: Long
)

@Entity(
    tableName = "sale_payments",
    foreignKeys = [
        ForeignKey(
            entity = SaleEntity::class,
            parentColumns = ["id"],
            childColumns = ["saleId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["saleId"]), Index(value = ["method"])]
)
data class SalePaymentEntity(
    @PrimaryKey val id: String,
    val saleId: String,
    val method: String, // CASH, CARD, BKASH, NAGAD, ROCKET, BANK
    val amountPaisa: Long,
    val reference: String = "",
    val createdAtUtc: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "purchases",
    indices = [
        Index(value = ["invoiceNumber"], unique = true),
        Index(value = ["supplierId"]),
        Index(value = ["createdAtUtc"])
    ]
)
data class PurchaseEntity(
    @PrimaryKey val id: String,
    val invoiceNumber: String,
    val supplierId: String? = null,
    val supplierNameSnapshot: String = "",
    val status: String = "COMPLETED", // COMPLETED, RETURNED
    val totalPaisa: Long = 0L,
    val paidPaisa: Long = 0L,
    val duePaisa: Long = 0L,
    val paymentMethod: String = "CASH",
    val notes: String = "",
    val createdByUserId: String,
    val createdAtUtc: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "purchase_items",
    foreignKeys = [
        ForeignKey(
            entity = PurchaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["purchaseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["purchaseId"]), Index(value = ["productId"])]
)
data class PurchaseItemEntity(
    @PrimaryKey val id: String,
    val purchaseId: String,
    val productId: String,
    val productNameSnapshot: String,
    val unitCodeSnapshot: String,
    val qtyMilli: Long,
    val unitCostPaisa: Long,
    val lineTotalPaisa: Long
)

@Entity(
    tableName = "stock_movements",
    indices = [Index(value = ["productId"]), Index(value = ["createdAtUtc"])]
)
data class StockMovementEntity(
    @PrimaryKey val id: String,
    val productId: String,
    val productNameSnapshot: String,
    val type: String, // OPENING, SALE, SALE_RETURN, VOID_REVERSAL, PURCHASE, PURCHASE_RETURN, ADJUSTMENT, DAMAGED, LOST, RECONCILIATION
    val deltaQtyMilli: Long,
    val balanceAfterMilli: Long,
    val unitCostPaisa: Long,
    val refType: String = "",
    val refId: String = "",
    val note: String = "",
    val actorUserId: String,
    val createdAtUtc: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "ledger_transactions",
    indices = [Index(value = ["partyId"]), Index(value = ["createdAtUtc"])]
)
data class LedgerTransactionEntity(
    @PrimaryKey val id: String,
    val partyId: String,
    val partyType: String, // CUSTOMER, SUPPLIER
    val type: String, // SALE_DUE, COLLECTION, PURCHASE_DUE, PAYMENT, RETURN_CREDIT, OPENING
    val amountPaisa: Long, // Signed delta to party balancePaisa
    val paymentMethod: String = "CASH",
    val refId: String = "",
    val note: String = "",
    val actorUserId: String,
    val createdAtUtc: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "expenses",
    indices = [Index(value = ["createdAtUtc"]), Index(value = ["category"])]
)
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val category: String, // RENT, ELECTRICITY, SALARY, TRANSPORT, MAINTENANCE, custom
    val title: String,
    val amountPaisa: Long,
    val paymentMethod: String = "CASH",
    val note: String = "",
    val createdByUserId: String,
    val createdAtUtc: Long = System.currentTimeMillis(),
    val updatedAtUtc: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "cash_sessions",
    indices = [Index(value = ["status"]), Index(value = ["openedAtUtc"])]
)
data class CashSessionEntity(
    @PrimaryKey val id: String,
    val status: String, // OPEN, CLOSED
    val openingCashPaisa: Long,
    val cashSalesPaisa: Long = 0L,
    val cashCollectionsPaisa: Long = 0L,
    val cashExpensesPaisa: Long = 0L,
    val cashSupplierPaymentsPaisa: Long = 0L,
    val expectedCashPaisa: Long = 0L,
    val countedCashPaisa: Long = 0L,
    val differencePaisa: Long = 0L,
    val notes: String = "",
    val openedByUserId: String,
    val closedByUserId: String? = null,
    val openedAtUtc: Long = System.currentTimeMillis(),
    val closedAtUtc: Long? = null
)

@Entity(
    tableName = "audit_logs",
    indices = [Index(value = ["createdAtUtc"]), Index(value = ["action"])]
)
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val action: String,
    val actorUserId: String,
    val actorNameSnapshot: String,
    val entityType: String = "",
    val entityId: String = "",
    val summary: String,
    val createdAtUtc: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "backup_records",
    indices = [Index(value = ["createdAtUtc"])]
)
data class BackupRecordEntity(
    @PrimaryKey val id: String,
    val fileName: String,
    val sizeBytes: Long,
    val sha256: String,
    val externalSaved: Boolean,
    val verified: Boolean,
    val createdAtUtc: Long = System.currentTimeMillis()
)
