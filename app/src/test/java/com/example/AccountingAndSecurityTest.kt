package com.example

import com.example.core.Accounting
import com.example.core.AppLanguage
import com.example.core.DiscountType
import com.example.core.ExportUtils
import com.example.core.PermissionDeniedException
import com.example.core.PermissionPolicy
import com.example.core.PosPermission
import com.example.core.RoleActor
import com.example.core.TaxMode
import com.example.core.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountingAndSecurityTest {

    @Test
    fun bengaliAndEnglishDigitParsingAndFormatting() {
        assertEquals(125050L, Accounting.parseMoneyToPaisa("১,২৫০.৫০"))
        assertEquals(125050L, Accounting.parseMoneyToPaisa("1,250.50"))
        assertEquals("১,২৫০.০০ ৳", Accounting.formatMoney(125000L, AppLanguage.BN))
        assertEquals("৳1,250.00", Accounting.formatMoney(125000L, AppLanguage.EN))
        assertEquals("৳1,25,000.00", Accounting.formatMoney(12500000L, AppLanguage.EN))
        assertEquals(2500L, Accounting.parseQtyToMilli("২.৫"))
    }

    @Test
    fun exclusiveAndInclusiveTaxAndRounding() {
        val ex = Accounting.calculateBillTotals(
            lineGrosses = listOf(10000L, 5000L), // 150.00
            lineDiscounts = listOf(0L, 0L),
            billDiscountType = DiscountType.PERCENT,
            billDiscountValue = 1000L, // 10% -> 15.00 off => 135.00
            taxEnabled = true,
            taxRateBps = 500, // 5% => 6.75
            taxMode = TaxMode.EXCLUSIVE,
            roundToWholeTaka = true
        )
        assertEquals(15000L, ex.subtotalPaisa)
        assertEquals(1500L, ex.billDiscountPaisa)
        assertEquals(675L, ex.taxPaisa)
        assertEquals(14175L, ex.preRoundingTotalPaisa)
        assertEquals(25L, ex.roundingPaisa)
        assertEquals(14200L, ex.grandTotalPaisa)

        val inc = Accounting.calculateBillTotals(
            lineGrosses = listOf(10500L), // 105.00 tax inclusive @ 5%
            lineDiscounts = listOf(0L),
            billDiscountType = DiscountType.FIXED,
            billDiscountValue = 0L,
            taxEnabled = true,
            taxRateBps = 500,
            taxMode = TaxMode.INCLUSIVE,
            roundToWholeTaka = false
        )
        assertEquals(500L, inc.taxPaisa)
        assertEquals(10000L, inc.netSalesExTaxPaisa)
        assertEquals(10500L, inc.grandTotalPaisa)
    }

    @Test
    fun movingWeightedAverageCosting() {
        // 10 pcs @ 100.00 + 10 pcs @ 120.00 => avg 110.00
        assertEquals(
            11000L,
            Accounting.calculateMovingWeightedAverageCost(10000L, 10000L, 10000L, 12000L)
        )
        // Negative/zero stock adopts incoming unit cost
        assertEquals(
            12500L,
            Accounting.calculateMovingWeightedAverageCost(-2000L, 9000L, 5000L, 12500L)
        )
    }

    @Test
    fun rolePermissionsEnforced() {
        val owner = RoleActor("1", "Owner", UserRole.OWNER, 10000, true)
        val manager = RoleActor("2", "Mgr", UserRole.MANAGER, 2000, false)
        val cashier = RoleActor("3", "Cash", UserRole.CASHIER, 500, false)

        assertTrue(PermissionPolicy.hasPermission(owner, PosPermission.MANAGE_USERS_SETTINGS_BACKUP))
        assertFalse(PermissionPolicy.hasPermission(manager, PosPermission.MANAGE_USERS_SETTINGS_BACKUP))
        assertFalse(PermissionPolicy.hasPermission(manager, PosPermission.VIEW_COST_AND_PROFIT))
        assertTrue(PermissionPolicy.hasPermission(manager, PosPermission.RETURN_OR_VOID))
        assertFalse(PermissionPolicy.hasPermission(cashier, PosPermission.PURCHASES_AND_STOCK_ADJUST))
        assertFalse(PermissionPolicy.hasPermission(cashier, PosPermission.RETURN_OR_VOID))

        var denied = false
        try {
            PermissionPolicy.requireDiscountAllowed(cashier, 1000, hasApproval = false)
        } catch (_: PermissionDeniedException) {
            denied = true
        }
        assertTrue(denied)
        PermissionPolicy.requireDiscountAllowed(cashier, 1000, hasApproval = true)
    }

    @Test
    fun csvImportChecksDuplicatesAndErrors() {
        val csv = """
            name,sku,barcode,category,unit_code,cost_bdt,retail_bdt,wholesale_bdt,opening_stock,min_stock
            Rice,R1,8941100001001,Grocery,kg,70,80,75,10,2
            Oil,O1,8941100001001,Grocery,ltr,160,175,170,5,1
            ,BAD,,Grocery,pcs,10,bad,10,1,0
        """.trimIndent()
        val rows = ExportUtils.parseCsvProducts(csv, existingBarcodes = setOf("999"))
        assertEquals(3, rows.size)
        assertTrue(rows[0].isValid)
        assertFalse(rows[1].isValid) // duplicate barcode inside CSV
        assertFalse(rows[2].isValid) // missing name & invalid price
    }
}
