package com.example

import android.content.Context
import android.util.Base64
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.AppLanguage
import com.example.core.PasswordStrengthLevel
import com.example.core.PermissionDeniedException
import com.example.core.PermissionPolicy
import com.example.core.PosPermission
import com.example.core.RoleActor
import com.example.core.Security
import com.example.core.UserRole
import com.example.data.AuthResult
import com.example.data.PosDatabase
import com.example.data.PosRepository
import com.example.ui.screens.CreateAccountScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.theme.UniversalPosTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthSystemRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: PosDatabase
    private lateinit var repo: PosRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = PosDatabase.createInMemory(context)
        repo = PosRepository(context, db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    // -------------------------------------------------------------------------
    // Security Tests
    // -------------------------------------------------------------------------

    @Test
    fun argon2idHashVerifyAndLegacyPbkdf2Compatibility() {
        val hashed = Security.hashSecret("LoosPos#2026")
        assertTrue(Security.isArgon2idHash(hashed.hashBase64))
        assertTrue(Security.verifySecret("LoosPos#2026", hashed.hashBase64, hashed.saltBase64))
        assertFalse(Security.verifySecret("WrongPass", hashed.hashBase64, hashed.saltBase64))

        // Verify legacy PBKDF2 hash still verifies cleanly
        val salt = Security.generateSalt()
        val spec = PBEKeySpec("Legacy#123".toCharArray(), salt, 120_000, 256)
        val raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        val legacyHashB64 = Base64.encodeToString(raw, Base64.NO_WRAP)
        val legacySaltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)

        assertFalse(Security.isArgon2idHash(legacyHashB64))
        assertTrue(Security.verifySecret("Legacy#123", legacyHashB64, legacySaltB64))
        assertFalse(Security.verifySecret("WrongLegacy", legacyHashB64, legacySaltB64))
    }

    @Test
    fun emailValidationMaskingAndPasswordStrength() {
        assertTrue(Security.isValidEmail("owner@loospos.com"))
        assertTrue(Security.isValidEmail("  Store.Mgr+1@shop.co.bd  "))
        assertFalse(Security.isValidEmail("not-an-email"))
        assertFalse(Security.isValidEmail("missing@domain"))
        assertEquals("owner@loospos.com", Security.normalizeEmail("  OWNER@LoosPOS.com "))
        assertEquals("ow***@loospos.com", Security.maskEmail("owner@loospos.com"))

        assertEquals(PasswordStrengthLevel.EMPTY, Security.evaluatePasswordStrength("").level)
        assertEquals(PasswordStrengthLevel.WEAK, Security.evaluatePasswordStrength("12345").level)
        assertEquals(PasswordStrengthLevel.FAIR, Security.evaluatePasswordStrength("abc123").level)
        assertEquals(PasswordStrengthLevel.STRONG, Security.evaluatePasswordStrength("LoosPos#2026").level)
    }

    @Test
    fun backupEncryptionRoundTrip() {
        val payload = """{"app":"LoosPOS","users":2}""".toByteArray(Charsets.UTF_8)
        val encrypted = Security.encryptBackupBytes(payload, "BackupPass#99")
        val decrypted = Security.decryptBackupBytes(encrypted, "BackupPass#99")
        assertEquals(String(payload, Charsets.UTF_8), String(decrypted, Charsets.UTF_8))

        var failed = false
        try {
            Security.decryptBackupBytes(encrypted, "WrongPass")
        } catch (_: Exception) {
            failed = true
        }
        assertTrue("Expected decryption failure with wrong password", failed)
    }

    // -------------------------------------------------------------------------
    // RBAC Tests
    // -------------------------------------------------------------------------

    @Test
    fun rbacRoleAssignmentAndPermissions() {
        val owner = RoleActor("1", "Owner", UserRole.OWNER, 10000, true)
        val manager = RoleActor("2", "Manager", UserRole.MANAGER, 2500, false)
        val cashier = RoleActor("3", "Cashier", UserRole.CASHIER, 500, false)

        // Owner assignment restricted to initial setup or existing Owner
        assertTrue(PermissionPolicy.canAssignRole(UserRole.OWNER, actor = null, ownerAlreadyExists = false))
        assertFalse(PermissionPolicy.canAssignRole(UserRole.OWNER, actor = null, ownerAlreadyExists = true))
        assertFalse(PermissionPolicy.canAssignRole(UserRole.OWNER, actor = manager, ownerAlreadyExists = true))
        assertFalse(PermissionPolicy.canAssignRole(UserRole.OWNER, actor = cashier, ownerAlreadyExists = true))
        assertTrue(PermissionPolicy.canAssignRole(UserRole.OWNER, actor = owner, ownerAlreadyExists = true))

        // Manager operational permissions vs Owner-only restrictions
        assertTrue(PermissionPolicy.hasPermission(manager, PosPermission.VIEW_OPERATIONAL_REPORTS))
        assertTrue(PermissionPolicy.hasPermission(manager, PosPermission.PURCHASES_AND_STOCK_ADJUST))
        assertFalse(PermissionPolicy.hasPermission(manager, PosPermission.MANAGE_ACCOUNTS))
        assertFalse(PermissionPolicy.hasPermission(manager, PosPermission.MANAGE_USERS_SETTINGS_BACKUP))

        // Cashier restricted sales permissions
        assertTrue(PermissionPolicy.hasPermission(cashier, PosPermission.SELL_AND_COLLECT))
        assertFalse(PermissionPolicy.hasPermission(cashier, PosPermission.VIEW_OPERATIONAL_REPORTS))
        assertFalse(PermissionPolicy.hasPermission(cashier, PosPermission.VIEW_COST_AND_PROFIT))
        assertFalse(PermissionPolicy.hasPermission(cashier, PosPermission.MANAGE_EXPENSES))
    }

    // -------------------------------------------------------------------------
    // Registration & Login DB Tests
    // -------------------------------------------------------------------------

    @Test
    fun registrationValidatesFieldsUniqueEmailAndOwnerAuthorization() = runBlocking {
        assertFalse(repo.ownerAccountExists())

        // Initial Owner registration succeeds and stores Argon2id hash + hashed session token
        val ownerReg = repo.createAccount(
            email = "Owner@LoosPOS.com",
            role = UserRole.OWNER,
            password = "StrongOwner#1",
            shopName = "Loos Flagship",
            actor = null,
            languageCode = "en"
        )
        assertEquals("owner@loospos.com", ownerReg.user.email)
        assertEquals("Loos Flagship", ownerReg.user.shopName)
        assertEquals(UserRole.OWNER.name, ownerReg.user.role)
        assertTrue(Security.isArgon2idHash(ownerReg.user.passwordHash))
        assertNotNull(ownerReg.recoveryKey)
        assertNotEquals(ownerReg.rawSessionToken, ownerReg.session.tokenHash)
        assertEquals(Security.sha256Hex(ownerReg.rawSessionToken), ownerReg.session.tokenHash)
        assertTrue(repo.ownerAccountExists())

        // Duplicate email rejected
        var duplicateRejected = false
        try {
            repo.createAccount("owner@loospos.com", UserRole.CASHIER, "Valid#123", "Loos Flagship")
        } catch (_: IllegalArgumentException) {
            duplicateRejected = true
        }
        assertTrue("Duplicate email must be rejected", duplicateRejected)

        // Unauthorized second Owner rejected
        var ownerDenied = false
        try {
            repo.createAccount("rogue@loospos.com", UserRole.OWNER, "Valid#123", "Loos Flagship", actor = null)
        } catch (_: PermissionDeniedException) {
            ownerDenied = true
        }
        assertTrue("Unauthorized Owner creation must be rejected", ownerDenied)

        // Invalid email rejected
        var badEmailRejected = false
        try {
            repo.createAccount("bad-email", UserRole.CASHIER, "Valid#123", "Loos Flagship")
        } catch (_: IllegalArgumentException) {
            badEmailRejected = true
        }
        assertTrue("Invalid email must be rejected", badEmailRejected)

        // Weak password rejected
        var weakPwRejected = false
        try {
            repo.createAccount("c1@loospos.com", UserRole.CASHIER, "123", "Loos Flagship")
        } catch (_: IllegalArgumentException) {
            weakPwRejected = true
        }
        assertTrue("Weak password must be rejected", weakPwRejected)

        // Authorized Owner CAN create another Owner, plus offline Manager/Cashier accounts
        val ownerActor = RoleActor(ownerReg.user.id, ownerReg.user.name, UserRole.OWNER, 10000, true)
        val secondOwner = repo.createAccount("coowner@loospos.com", UserRole.OWNER, "CoOwner#1", "Loos Flagship", actor = ownerActor)
        assertEquals(UserRole.OWNER.name, secondOwner.user.role)
        assertNull(secondOwner.recoveryKey)

        val cashier = repo.createAccount("cashier1@loospos.com", UserRole.CASHIER, "Cashier#1", "Loos Flagship")
        assertEquals(UserRole.CASHIER.name, cashier.user.role)

        val storedUsers = repo.usersFlow.first()
        assertEquals(3, storedUsers.size)
    }

    @Test
    fun loginDisambiguationLockoutAndLogout() = runBlocking {
        // Two cashiers sharing the same role and password
        val c1 = repo.createAccount("rahim@loospos.com", UserRole.CASHIER, "Shared#123", "Loos Shop")
        val c2 = repo.createAccount("karim@loospos.com", UserRole.CASHIER, "Shared#123", "Loos Shop")

        // Logging in with role + password triggers explicit disambiguation (never silently picks wrong user)
        val ambig = repo.loginWithRoleAndPassword(UserRole.CASHIER, "Shared#123")
        assertTrue("Expected DisambiguationRequired, got $ambig", ambig is AuthResult.DisambiguationRequired)
        val candidates = (ambig as AuthResult.DisambiguationRequired).candidates
        assertEquals(2, candidates.size)

        // Selecting specific account authenticates cleanly
        val picked = repo.loginWithRoleAndPassword(UserRole.CASHIER, "Shared#123", selectedUserId = c1.user.id)
        assertTrue(picked is AuthResult.Success)
        val pickedSuccess = picked as AuthResult.Success
        assertEquals(c1.user.id, pickedSuccess.user.id)
        assertNotNull(pickedSuccess.session)

        // Logout invalidates the session in DB
        repo.logoutSession(pickedSuccess.session?.id, pickedSuccess.user.id, pickedSuccess.user.name)
        val latestActive = db.posDao().getLatestActiveSession()
        assertNull(latestActive)

        // Wrong role rejected (no OWNER exists)
        val wrongRole = repo.loginWithRoleAndPassword(UserRole.OWNER, "Shared#123")
        assertTrue(wrongRole is AuthResult.Failed)

        // Lockout after 5 failed attempts
        var lastResult: AuthResult? = null
        repeat(5) {
            lastResult = repo.loginWithRoleAndPassword(UserRole.CASHIER, "WrongPass!", selectedUserId = c2.user.id)
        }
        assertTrue("Expected LockedOut after 5 failures, got $lastResult", lastResult is AuthResult.LockedOut)
    }

    @Test
    fun legacyPbkdf2AccountUpgradesToArgon2idOnLogin() = runBlocking {
        val salt = Security.generateSalt()
        val spec = PBEKeySpec("UpgradeMe#1".toCharArray(), salt, 120_000, 256)
        val raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        val legacyHashB64 = Base64.encodeToString(raw, Base64.NO_WRAP)
        val legacySaltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)

        db.posDao().upsertUser(
            com.example.data.UserEntity(
                id = "legacy-mgr",
                name = "Legacy Manager",
                username = "legacymgr",
                email = "legacy@loospos.com",
                shopName = "Loos POS",
                role = UserRole.MANAGER.name,
                passwordHash = legacyHashB64,
                passwordSalt = legacySaltB64
            )
        )

        val res = repo.loginWithRoleAndPassword(UserRole.MANAGER, "UpgradeMe#1")
        assertTrue(res is AuthResult.Success)
        val upgraded = db.posDao().getUserById("legacy-mgr")!!
        assertTrue("Password hash should upgrade transparently to Argon2id", Security.isArgon2idHash(upgraded.passwordHash))
    }

    // -------------------------------------------------------------------------
    // Compose UI Tests
    // -------------------------------------------------------------------------

    @Test
    fun createAccountScreenRendersAllFourFieldsAndSubmitButton() {
        var submittedEmail = ""
        var submittedShop = ""
        var navToLogin = false

        composeRule.setContent {
            UniversalPosTheme(themeMode = "LIGHT", language = AppLanguage.EN) {
                CreateAccountScreen(
                    existingShopName = "",
                    ownerAlreadyExists = false,
                    isSignedInOwner = false,
                    currentLanguage = AppLanguage.EN,
                    showBackButton = true,
                    onBack = { navToLogin = true },
                    onToggleLanguage = {},
                    onGoToLogin = { navToLogin = true },
                    onCreateAccount = { email, _, _, shop, onSuccess, _ ->
                        submittedEmail = email
                        submittedShop = shop
                        onSuccess(
                            com.example.data.UserEntity(
                                id = "u1",
                                name = "Test",
                                username = "test",
                                email = email,
                                shopName = shop,
                                role = UserRole.OWNER.name,
                                passwordHash = "h",
                                passwordSalt = "s"
                            )
                        )
                    }
                )
            }
        }

        // All 4 required fields + submit button + sign-in link MUST exist and be reachable
        composeRule.onNodeWithTag("create_email_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("create_role_dropdown").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("create_password_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("create_shop_name_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("create_account_submit_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("go_to_login_link").performScrollTo().assertIsDisplayed()

        // Fill form and submit
        composeRule.onNodeWithTag("create_email_input").performScrollTo().performTextInput("owner@loospos.com")
        composeRule.onNodeWithTag("create_password_input").performScrollTo().performTextInput("LoosPos#2026")
        composeRule.onNodeWithTag("create_shop_name_input").performScrollTo().performTextInput("Loos Retail")
        composeRule.onNodeWithTag("create_account_submit_button").performScrollTo().performClick()

        assertEquals("owner@loospos.com", submittedEmail)
        assertEquals("Loos Retail", submittedShop)

        composeRule.onNodeWithTag("go_to_login_link").performScrollTo().performClick()
        assertTrue(navToLogin)
    }

    @Test
    fun loginScreenRendersOnlyRoleAndPasswordFields() {
        var navToCreate = false
        var attemptedRole: UserRole? = null

        composeRule.setContent {
            UniversalPosTheme(themeMode = "LIGHT", language = AppLanguage.EN) {
                LoginScreen(
                    shopName = "Loos POS",
                    currentLanguage = AppLanguage.EN,
                    onLoginRolePassword = { role, _, _, onResult ->
                        attemptedRole = role
                        onResult(AuthResult.Failed("Invalid", 4))
                    },
                    onResetRecovery = { _, _, _, _, _ -> },
                    onToggleLanguage = {},
                    onGoToCreateAccount = { navToCreate = true }
                )
            }
        }

        // Exactly Role + Password + Forgot Password + Submit + Create Account link
        composeRule.onNodeWithTag("login_role_dropdown").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("login_password_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("login_forgot_password_link").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("login_submit_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("go_to_create_account_link").performScrollTo().assertIsDisplayed()

        // Ensure NO email, shop name, or biometric/fingerprint elements exist on Login UI
        composeRule.onNodeWithTag("create_email_input").assertDoesNotExist()
        composeRule.onNodeWithTag("create_shop_name_input").assertDoesNotExist()
        composeRule.onNodeWithTag("login_biometric_button").assertDoesNotExist()

        composeRule.onNodeWithTag("login_password_input").performScrollTo().performTextInput("Secret#1")
        composeRule.onNodeWithTag("login_submit_button").performScrollTo().performClick()
        assertEquals(UserRole.OWNER, attemptedRole)

        composeRule.onNodeWithTag("go_to_create_account_link").performScrollTo().performClick()
        assertTrue(navToCreate)
    }
}
