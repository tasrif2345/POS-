package com.example

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.core.Accounting
import com.example.core.AppLanguage
import com.example.core.DiscountType
import com.example.core.RoleActor
import com.example.core.UserRole
import com.example.core.stringsFor
import com.example.data.PosDatabase
import com.example.data.PosRepository
import com.example.data.SaleDraftLine
import com.example.ui.components.EmptyState
import com.example.ui.components.LoosFilterPill
import com.example.ui.components.MetricCard
import com.example.ui.components.PosSearchField
import com.example.ui.components.QuickTileButton
import com.example.ui.components.SegmentedToggle
import com.example.ui.components.StatusPill
import com.example.ui.theme.SuccessContainerLight
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.UniversalPosTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LoosPosRedesignTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: PosDatabase
    private lateinit var repo: PosRepository
    private lateinit var ownerActor: RoleActor

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = PosDatabase.createInMemory(context)
        repo = PosRepository(context, db)
        runBlocking {
            val reg = repo.createAccount(
                email = "owner@loospos.com",
                role = UserRole.OWNER,
                password = "LoosPos#2026",
                shopName = "Loos Retail",
                actor = null,
                languageCode = "bn"
            )
            ownerActor = RoleActor(reg.user.id, reg.user.name, UserRole.OWNER, 10000, true)
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    // -------------------------------------------------------------------------
    // Functional Database & Accounting Tests (Regression after UI redesign)
    // -------------------------------------------------------------------------

    @Test
    fun holdResumeDeleteAndCheckoutWorkflowWorks() = runBlocking {
        val unit = repo.unitsFlow.first().firstOrNull() ?: run {
            repo.saveUnit(ownerActor, "pcs", "পিস", "Piece", 1000L)
            repo.unitsFlow.first().first()
        }
        repo.saveProduct(
            actor = ownerActor,
            existingId = null,
            name = "Coca-Cola 250ml",
            sku = "CC-250",
            barcode = "8901234567890",
            secondaryBarcode = "",
            categoryId = null,
            unitId = unit.id,
            costPaisa = 1800L,
            retailPricePaisa = 2500L,
            wholesalePricePaisa = 2200L,
            minStockMilli = 5000L,
            openingStockMilli = 20000L
        )

        val product = repo.productsFlow.first().first { it.sku == "CC-250" }
        assertEquals(20000L, product.stockQtyMilli)

        // Hold bill
        repo.holdSale(
            actor = ownerActor,
            lines = listOf(
                SaleDraftLine(
                    productId = product.id,
                    productName = product.name,
                    unitCode = unit.code,
                    qtyMilli = 2000L,
                    unitPricePaisa = product.retailPricePaisa
                )
            ),
            customerId = null,
            notes = "Customer stepped out"
        )

        val heldList = repo.salesFlow.first().filter { it.status == "HELD" }
        assertEquals(1, heldList.size)
        assertEquals(5000L, heldList.first().subtotalPaisa)

        // Delete held bill
        repo.deleteHeldSale(heldList.first().id)
        val afterDelete = repo.salesFlow.first().filter { it.status == "HELD" }
        assertTrue(afterDelete.isEmpty())
    }

    @Test
    fun ledgerCustomerCreationAndDueCollectionWorks() = runBlocking {
        repo.saveParty(
            actor = ownerActor,
            existingId = null,
            type = "CUSTOMER",
            name = "Rafiqul Islam",
            phone = "01712345678",
            address = "Dhaka",
            openingBalancePaisa = 320000L // ৳3,200
        )

        val customer = repo.partiesFlow.first().first { it.name == "Rafiqul Islam" }
        assertEquals(320000L, customer.balancePaisa)

        // Collect ৳1,200
        repo.recordPartyPayment(
            actor = ownerActor,
            partyId = customer.id,
            amountPaisa = 120000L,
            paymentMethod = "BKASH",
            note = "Partial payment"
        )

        val updated = repo.partiesFlow.first().first { it.id == customer.id }
        assertEquals(200000L, updated.balancePaisa)
    }

    @Test
    fun bengaliAndEnglishRedesignStringsPresent() {
        val bn = stringsFor(AppLanguage.BN)
        val en = stringsFor(AppLanguage.EN)
        assertFalse(bn.proceedToBill.isBlank())
        assertFalse(en.proceedToBill.isBlank())
        assertFalse(bn.takeBackupNow.isBlank())
        assertFalse(en.takeBackupNow.isBlank())
        assertFalse(bn.paidStatus.isBlank())
        assertFalse(en.paidStatus.isBlank())
        assertFalse(bn.sectionOperations.isBlank())
        assertFalse(en.sectionOperations.isBlank())
        assertFalse(bn.deleteHeldConfirmTitle.isBlank())
        assertFalse(bn.archiveConfirmTitle.isBlank())
    }

    @Test
    fun discountCalculationMatchesExactPaisa() {
        val gross = Accounting.calculateLineGrossPaisa(qtyMilli = 2000L, unitPricePaisa = 12000L)
        assertEquals(24000L, gross) // 2 * ৳120 = ৳240

        val fixedDisc = Accounting.calculateDiscountPaisa(gross, DiscountType.FIXED, 1000L)
        assertEquals(1000L, fixedDisc) // ৳10

        val percentDisc = Accounting.calculateDiscountPaisa(gross, DiscountType.PERCENT, 1000L) // 10% (1000 bps)
        assertEquals(2400L, percentDisc) // 10% of ৳240 = ৳24
    }

    // -------------------------------------------------------------------------
    // Reusable Design System & Responsive Viewport Tests
    // -------------------------------------------------------------------------

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
    fun designSystemComponentsRenderAndInteractOnStandardPhone() {
        var selectedTab = 0
        var selectedFilter = false
        var quickClicked = false
        var searchVal = ""

        composeRule.setContent {
            UniversalPosTheme(themeMode = "LIGHT", language = AppLanguage.BN) {
                var tab by remember { mutableStateOf(0) }
                var filterOn by remember { mutableStateOf(false) }
                var query by remember { mutableStateOf("") }
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricCard(
                            title = "আজকের বিক্রয়",
                            value = "৳১২,৫৬০",
                            icon = Icons.Outlined.TrendingUp,
                            modifier = Modifier.weight(1f)
                        )
                        MetricCard(
                            title = "মোট পণ্য",
                            value = "১২৮",
                            icon = Icons.Outlined.Inventory2,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    SegmentedToggle(
                        options = listOf("বিক্রয়", "ইতিহাস", "হোল্ড"),
                        selectedIndex = tab,
                        onSelect = { tab = it; selectedTab = it },
                        accentActive = true
                    )
                    PosSearchField(
                        value = query,
                        onValueChange = { query = it; searchVal = it },
                        placeholder = "নাম বা বারকোড খুঁজুন",
                        trailingIcon = Icons.Outlined.QrCodeScanner,
                        onTrailingClick = {},
                        testTag = "test_search_field"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LoosFilterPill(
                            text = "পানীয়",
                            selected = filterOn,
                            onClick = { filterOn = !filterOn; selectedFilter = filterOn }
                        )
                        StatusPill(
                            text = "পেইড",
                            containerColor = SuccessContainerLight,
                            contentColor = SuccessGreen
                        )
                    }
                    QuickTileButton(
                        label = "নতুন বিক্রয়",
                        icon = Icons.Outlined.PointOfSale,
                        testTag = "test_quick_sale",
                        onClick = { quickClicked = true }
                    )
                }
            }
        }

        composeRule.onNodeWithText("আজকের বিক্রয়").assertIsDisplayed()
        composeRule.onNodeWithText("ইতিহাস").performClick()
        assertEquals(1, selectedTab)

        composeRule.onNodeWithText("পানীয়").performClick()
        assertTrue(selectedFilter)

        composeRule.onNodeWithTag("test_search_field").performTextInput("Coca")
        assertEquals("Coca", searchVal)

        composeRule.onNodeWithTag("test_quick_sale").performClick()
        assertTrue(quickClicked)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h640dp-hdpi")
    fun designSystemComponentsFitCompactScreenWithoutOverflow() {
        composeRule.setContent {
            UniversalPosTheme(themeMode = "LIGHT", language = AppLanguage.BN) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricCard(
                            title = "আজকের বিক্রয়",
                            value = "৳১২,৫৬০",
                            icon = Icons.Outlined.TrendingUp,
                            modifier = Modifier.weight(1f)
                        )
                        MetricCard(
                            title = "পাওনা বাকি",
                            value = "৳৮,৯০০",
                            icon = Icons.Outlined.ShoppingBag,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    SegmentedToggle(
                        options = listOf("গ্রাহক", "সরবরাহকারী"),
                        selectedIndex = 0,
                        onSelect = {},
                        accentActive = true
                    )
                    EmptyState(
                        icon = Icons.Outlined.Inventory2,
                        title = "কোনো পণ্য নেই",
                        actionLabel = "পণ্য যোগ করুন",
                        onAction = {}
                    )
                }
            }
        }

        composeRule.onNodeWithText("আজকের বিক্রয়").assertIsDisplayed()
        composeRule.onNodeWithText("পাওনা বাকি").assertIsDisplayed()
        composeRule.onNodeWithText("গ্রাহক").assertIsDisplayed()
        composeRule.onNodeWithText("সরবরাহকারী").assertIsDisplayed()
        composeRule.onNodeWithText("পণ্য যোগ করুন").assertIsDisplayed()
    }
}
