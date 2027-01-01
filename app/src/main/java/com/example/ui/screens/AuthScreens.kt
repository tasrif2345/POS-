package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.Accounting
import com.example.core.AppLanguage
import com.example.core.LocalStrings
import com.example.core.PasswordStrengthLevel
import com.example.core.Security
import com.example.core.UserRole
import com.example.data.AuthResult
import com.example.data.UserEntity
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.GraphiteBlack
import com.example.ui.theme.GraphiteMuted
import com.example.ui.theme.MediumSlateBlue
import com.example.ui.theme.MediumSlateBlueDeep
import com.example.ui.theme.SlateBlueContainerLight
import com.example.ui.theme.SuccessGreen
import kotlinx.coroutines.launch

/**
 * Soft layered abstract Medium Slate Blue corner accent matching the Apple-inspired Loos POS aesthetic.
 */
@Composable
private fun AuthCornerWaves(isDark: Boolean, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Subtle wide halo wash
        val backPath = Path().apply {
            moveTo(w * 0.18f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.96f)
            cubicTo(w * 0.72f, h * 0.88f, w * 0.34f, h * 0.84f, w * 0.24f, h * 0.54f)
            cubicTo(w * 0.16f, h * 0.32f, w * 0.10f, h * 0.14f, w * 0.18f, 0f)
            close()
        }
        drawPath(
            path = backPath,
            color = accent.copy(alpha = if (isDark) 0.20f else 0.16f)
        )

        // Inner sweeping translucent wave
        val midPath = Path().apply {
            moveTo(w * 0.42f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.82f)
            cubicTo(w * 0.76f, h * 0.72f, w * 0.52f, h * 0.62f, w * 0.44f, h * 0.36f)
            cubicTo(w * 0.38f, h * 0.18f, w * 0.34f, h * 0.08f, w * 0.42f, 0f)
            close()
        }
        drawPath(
            path = midPath,
            color = accent.copy(alpha = if (isDark) 0.32f else 0.30f)
        )

        // Soft ambient top-left glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accent.copy(alpha = if (isDark) 0.08f else 0.06f),
                    Color.Transparent
                ),
                center = Offset(w * 0.1f, h * 0.1f),
                radius = w * 0.9f
            ),
            radius = w * 0.9f,
            center = Offset(w * 0.1f, h * 0.1f)
        )
    }
}

@Composable
private fun LanguagePillButton(
    currentLanguage: AppLanguage,
    headingColor: Color,
    isDark: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val s = LocalStrings.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (isDark) Color(0xFF2C2C2E).copy(alpha = 0.92f) else Color.White.copy(alpha = 0.90f),
        border = BorderStroke(
            width = 1.dp,
            color = if (isDark) Color.White.copy(alpha = 0.10f) else Color(0xFFE4E0F8)
        ),
        shadowElevation = 2.dp,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Language,
                contentDescription = s.languageLabel,
                tint = if (isDark) Color(0xFFD6CEFF) else GraphiteBlack,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = if (currentLanguage == AppLanguage.BN) "EN" else "বাংলা",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = headingColor
            )
        }
    }
}

@Composable
private fun BackCircleButton(
    headingColor: Color,
    isDark: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val s = LocalStrings.current
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (isDark) Color(0xFF2C2C2E).copy(alpha = 0.92f) else Color.White.copy(alpha = 0.92f),
        border = BorderStroke(
            width = 1.dp,
            color = if (isDark) Color.White.copy(alpha = 0.10f) else Color(0xFFEAEAEF)
        ),
        shadowElevation = 2.dp,
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = s.back,
                tint = headingColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun AuthBrandHeader(
    title: String,
    subtitle: String,
    headingColor: Color,
    subtitleColor: Color,
    isDark: Boolean
) {
    val s = LocalStrings.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = if (isDark) Color(0xFF242426) else Color.White,
            shadowElevation = 8.dp,
            border = BorderStroke(
                width = 1.dp,
                color = if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFEFEEF5)
            ),
            modifier = Modifier.size(78.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_loos_pos_logo),
                contentDescription = s.appName,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = s.appName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = headingColor,
            letterSpacing = 0.2.sp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = headingColor,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = subtitleColor,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
    }
}

@Composable
private fun authFieldColors(isDark: Boolean) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MediumSlateBlue,
    unfocusedBorderColor = if (isDark) Color(0xFF3A3A3C) else Color(0xFFE3E3EA),
    focusedContainerColor = if (isDark) Color(0xFF232325) else Color.White,
    unfocusedContainerColor = if (isDark) Color(0xFF232325) else Color(0xFFF6F6FA),
    focusedLabelColor = MediumSlateBlue,
    unfocusedLabelColor = if (isDark) Color(0xFFAEAEB2) else GraphiteMuted,
    focusedLeadingIconColor = MediumSlateBlue,
    unfocusedLeadingIconColor = if (isDark) Color(0xFFAEAEB2) else GraphiteBlack.copy(alpha = 0.72f),
    focusedTrailingIconColor = MediumSlateBlue,
    unfocusedTrailingIconColor = if (isDark) Color(0xFFAEAEB2) else GraphiteBlack.copy(alpha = 0.65f),
    cursorColor = MediumSlateBlue
)

@Composable
private fun AuthPrimaryButton(
    text: String,
    isLoading: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = !isLoading,
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MediumSlateBlue,
            contentColor = Color.White,
            disabledContainerColor = MediumSlateBlue.copy(alpha = 0.55f),
            disabledContentColor = Color.White.copy(alpha = 0.85f)
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp
        ),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .shadow(
                elevation = 10.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = MediumSlateBlue.copy(alpha = 0.35f),
                spotColor = MediumSlateBlue.copy(alpha = 0.45f)
            )
            .testTag(testTag)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier.size(22.dp)
            )
        } else {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp
            )
            Spacer(Modifier.width(10.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun roleDisplayLabel(role: UserRole, s: com.example.core.AppStrings): String = when (role) {
    UserRole.OWNER -> s.roleOwner
    UserRole.MANAGER -> s.roleManager
    UserRole.CASHIER -> s.roleCashier
}

/**
 * Loos POS Create Account Screen (also serves Initial Owner Setup when no Owner exists yet).
 * Displays all 4 mandatory fields in exact order inside a clean Apple-inspired floating card
 * with single-source IME padding and BringIntoView auto-scrolling.
 *
 * Fields:
 * 1. Email Address
 * 2. User Role (Owner / Manager / Cashier)
 * 3. Password (show/hide toggle + live strength meter)
 * 4. Shop Name
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateAccountScreen(
    existingShopName: String,
    ownerAlreadyExists: Boolean,
    isSignedInOwner: Boolean,
    currentLanguage: AppLanguage,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onToggleLanguage: () -> Unit,
    onGoToLogin: () -> Unit,
    onCreateAccount: (
        email: String,
        role: UserRole,
        password: String,
        shopName: String,
        onSuccess: (UserEntity) -> Unit,
        onError: (String) -> Unit
    ) -> Unit
) {
    val s = LocalStrings.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val canvasColor = MaterialTheme.colorScheme.background
    val cardColor = if (isDark) Color(0xFF1C1C1E) else Color.White
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFECECF2)
    val headingColor = if (isDark) Color(0xFFF5F5F7) else GraphiteBlack
    val subtitleColor = if (isDark) Color(0xFFAEAEB2) else GraphiteMuted
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val allowOwnerRole = !ownerAlreadyExists || isSignedInOwner
    val availableRoles = remember { listOf(UserRole.OWNER, UserRole.MANAGER, UserRole.CASHIER) }
    val initialRole = remember(allowOwnerRole, ownerAlreadyExists) {
        if (allowOwnerRole && !ownerAlreadyExists) UserRole.OWNER else UserRole.CASHIER
    }

    var email by remember { mutableStateOf("") }
    var selectedRole by remember(ownerAlreadyExists, isSignedInOwner) { mutableStateOf(initialRole) }
    var roleMenuExpanded by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var shopName by remember(existingShopName) { mutableStateOf(existingShopName) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val emailRequester = remember { BringIntoViewRequester() }
    val passwordRequester = remember { BringIntoViewRequester() }
    val shopRequester = remember { BringIntoViewRequester() }
    val submitRequester = remember { BringIntoViewRequester() }

    val strength = remember(password) { Security.evaluatePasswordStrength(password) }
    val strengthColor by animateColorAsState(
        targetValue = when (strength.level) {
            PasswordStrengthLevel.EMPTY -> Color.Transparent
            PasswordStrengthLevel.WEAK -> CrimsonError
            PasswordStrengthLevel.FAIR -> Color(0xFFD97706)
            PasswordStrengthLevel.STRONG -> SuccessGreen
        },
        label = "pw_strength_color"
    )
    val strengthText = when (strength.level) {
        PasswordStrengthLevel.EMPTY -> ""
        PasswordStrengthLevel.WEAK -> s.passwordWeak
        PasswordStrengthLevel.FAIR -> s.passwordFair
        PasswordStrengthLevel.STRONG -> s.passwordStrong
    }

    fun submit() {
        if (isSubmitting) return
        val cleanEmail = Security.normalizeEmail(email)
        val cleanShop = shopName.trim()
        when {
            !Security.isValidEmail(cleanEmail) -> {
                errorMsg = s.invalidEmailError
                return
            }
            selectedRole == UserRole.OWNER && !allowOwnerRole -> {
                errorMsg = s.ownerRoleLockedHint
                return
            }
            password.length < 6 -> {
                errorMsg = s.weakPasswordError
                return
            }
            cleanShop.isBlank() -> {
                errorMsg = s.shopNameRequiredError
                return
            }
        }
        errorMsg = null
        isSubmitting = true
        onCreateAccount(
            cleanEmail,
            selectedRole,
            password,
            cleanShop,
            { _ -> isSubmitting = false },
            { err ->
                isSubmitting = false
                errorMsg = err
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasColor)
    ) {
        AuthCornerWaves(
            isDark = isDark,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(width = 230.dp, height = 230.dp)
        )

        // Single-source imePadding + verticalScroll prevents viewport collapse & double insets
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Top action bar: Back circle + Language pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showBackButton) {
                        BackCircleButton(
                            headingColor = headingColor,
                            isDark = isDark,
                            testTag = "create_back_button",
                            onClick = onBack
                        )
                    } else {
                        Spacer(Modifier.size(48.dp))
                    }

                    LanguagePillButton(
                        currentLanguage = currentLanguage,
                        headingColor = headingColor,
                        isDark = isDark,
                        testTag = "create_language_toggle",
                        onClick = onToggleLanguage
                    )
                }

                // Centered Loos POS logo + title + subtitle
                AuthBrandHeader(
                    title = s.createAccountTitle,
                    subtitle = s.createAccountSubtitle,
                    headingColor = headingColor,
                    subtitleColor = subtitleColor,
                    isDark = isDark
                )

                // Floating rounded form card containing all 4 mandatory fields
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = cardColor,
                    border = BorderStroke(1.dp, cardBorder),
                    shadowElevation = if (isDark) 0.dp else 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // FIELD 01 — Email Address
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it; errorMsg = null },
                            placeholder = { Text(s.emailAddress) },
                            leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = authFieldColors(isDark),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                            ),
                            isError = email.isNotEmpty() && !Security.isValidEmail(email),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewRequester(emailRequester)
                                .onFocusChanged { if (it.isFocused) scope.launch { emailRequester.bringIntoView() } }
                                .testTag("create_email_input")
                        )

                        // FIELD 02 — User Role Dropdown (with clean label above)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = s.userRole,
                                style = MaterialTheme.typography.labelMedium,
                                color = subtitleColor,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                            ExposedDropdownMenuBox(
                                expanded = roleMenuExpanded,
                                onExpandedChange = { roleMenuExpanded = !roleMenuExpanded },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = roleDisplayLabel(selectedRole, s),
                                    onValueChange = {},
                                    readOnly = true,
                                    leadingIcon = { Icon(Icons.Outlined.Group, contentDescription = null) },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roleMenuExpanded) },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = authFieldColors(isDark),
                                    modifier = Modifier
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                                        .fillMaxWidth()
                                        .testTag("create_role_dropdown")
                                )
                                ExposedDropdownMenu(
                                    expanded = roleMenuExpanded,
                                    onDismissRequest = { roleMenuExpanded = false }
                                ) {
                                    availableRoles.forEach { role ->
                                        val lockedOwner = role == UserRole.OWNER && !allowOwnerRole
                                        DropdownMenuItem(
                                            text = {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(
                                                        text = roleDisplayLabel(role, s),
                                                        color = if (lockedOwner) subtitleColor else MaterialTheme.colorScheme.onSurface
                                                    )
                                                    if (lockedOwner) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.Lock,
                                                            contentDescription = null,
                                                            tint = subtitleColor,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            },
                                            onClick = {
                                                roleMenuExpanded = false
                                                if (lockedOwner) {
                                                    errorMsg = s.ownerRoleLockedHint
                                                } else {
                                                    selectedRole = role
                                                    errorMsg = null
                                                }
                                            },
                                            modifier = Modifier.testTag("create_role_option_${role.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }

                        if (selectedRole == UserRole.OWNER && !allowOwnerRole) {
                            Text(
                                text = s.ownerRoleLockedHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }

                        // FIELD 03 — Password (with show/hide toggle + strength meter)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it; errorMsg = null },
                                placeholder = { Text(s.password) },
                                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { passwordVisible = !passwordVisible },
                                        modifier = Modifier.testTag("create_password_toggle")
                                    ) {
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                            contentDescription = if (passwordVisible) s.hidePassword else s.showPassword
                                        )
                                    }
                                },
                                singleLine = true,
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                shape = RoundedCornerShape(16.dp),
                                colors = authFieldColors(isDark),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(passwordRequester)
                                    .onFocusChanged { if (it.isFocused) scope.launch { passwordRequester.bringIntoView() } }
                                    .testTag("create_password_input")
                            )

                            if (strength.level != PasswordStrengthLevel.EMPTY) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    LinearProgressIndicator(
                                        progress = { strength.progress },
                                        color = strengthColor,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                    )
                                    Text(
                                        text = strengthText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = strengthColor,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        // FIELD 04 — Shop Name
                        OutlinedTextField(
                            value = shopName,
                            onValueChange = { shopName = it; errorMsg = null },
                            placeholder = { Text(s.shopName) },
                            leadingIcon = { Icon(Icons.Outlined.Storefront, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = authFieldColors(isDark),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    focusManager.clearFocus()
                                    submit()
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewRequester(shopRequester)
                                .onFocusChanged {
                                    if (it.isFocused) {
                                        scope.launch {
                                            shopRequester.bringIntoView()
                                            submitRequester.bringIntoView()
                                        }
                                    }
                                }
                                .testTag("create_shop_name_input")
                        )
                    }
                }

                if (errorMsg != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMsg.orEmpty(),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                // Primary CTA button
                AuthPrimaryButton(
                    text = s.createAccountButton,
                    isLoading = isSubmitting,
                    testTag = "create_account_submit_button",
                    modifier = Modifier.bringIntoViewRequester(submitRequester)
                ) {
                    focusManager.clearFocus()
                    submit()
                }

                // Footer: Already have an account? Sign in
                if (!isSignedInOwner) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, bottom = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = s.alreadyHaveAccount,
                            style = MaterialTheme.typography.bodyMedium,
                            color = subtitleColor
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = s.signInLink,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MediumSlateBlue,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onGoToLogin
                                )
                                .padding(horizontal = 6.dp, vertical = 12.dp)
                                .testTag("go_to_login_link")
                        )
                    }
                } else {
                    Spacer(Modifier.height(14.dp))
                }
            }
        }
    }
}

/**
 * Loos POS Login Screen — strictly password-based offline authentication.
 * Keeps ONLY:
 * 1. User Role dropdown (Owner / Manager / Cashier)
 * 2. Password input with show/hide toggle
 * 3. Sign In button
 * 4. Create Account navigation
 * 5. Secure Owner password recovery option
 *
 * No Email, Username, Fingerprint, or Biometric elements exist anywhere on this screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    shopName: String,
    currentLanguage: AppLanguage,
    onLoginRolePassword: (
        role: UserRole,
        password: String,
        selectedUserId: String?,
        onResult: (AuthResult) -> Unit
    ) -> Unit,
    onResetRecovery: (key: String, newPw: String, newPin: String, onSuccess: (String) -> Unit, onError: (String) -> Unit) -> Unit,
    onToggleLanguage: () -> Unit,
    onGoToCreateAccount: () -> Unit
) {
    val s = LocalStrings.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val canvasColor = MaterialTheme.colorScheme.background
    val cardColor = if (isDark) Color(0xFF1C1C1E) else Color.White
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFECECF2)
    val headingColor = if (isDark) Color(0xFFF5F5F7) else GraphiteBlack
    val subtitleColor = if (isDark) Color(0xFFAEAEB2) else GraphiteMuted
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val roles = remember { listOf(UserRole.OWNER, UserRole.MANAGER, UserRole.CASHIER) }
    var selectedRole by remember { mutableStateOf(UserRole.OWNER) }
    var roleExpanded by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var disambiguationCandidates by remember { mutableStateOf<List<UserEntity>?>(null) }
    var showRecovery by remember { mutableStateOf(false) }
    var newlyIssuedKey by remember { mutableStateOf<String?>(null) }

    val passwordRequester = remember { BringIntoViewRequester() }
    val submitRequester = remember { BringIntoViewRequester() }

    fun handleResult(res: AuthResult) {
        isSubmitting = false
        when (res) {
            is AuthResult.Success -> {
                errorMsg = null
                disambiguationCandidates = null
            }
            is AuthResult.DisambiguationRequired -> {
                errorMsg = null
                disambiguationCandidates = res.candidates
            }
            is AuthResult.LockedOut -> {
                errorMsg = "${s.lockedOutMessage} (${res.remainingSeconds}s)"
            }
            is AuthResult.Failed -> {
                errorMsg = "${res.message}${if (res.attemptsLeft > 0) " (${res.attemptsLeft} left)" else ""}"
            }
        }
    }

    fun submit(selectedUserId: String? = null) {
        if (isSubmitting) return
        if (password.isEmpty()) {
            errorMsg = s.weakPasswordError
            return
        }
        errorMsg = null
        isSubmitting = true
        onLoginRolePassword(selectedRole, password, selectedUserId, ::handleResult)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasColor)
    ) {
        AuthCornerWaves(
            isDark = isDark,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(width = 230.dp, height = 230.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Top bar: Language pill top-right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LanguagePillButton(
                        currentLanguage = currentLanguage,
                        headingColor = headingColor,
                        isDark = isDark,
                        testTag = "login_language_toggle",
                        onClick = onToggleLanguage
                    )
                }

                Spacer(Modifier.height(6.dp))

                // Centered Loos POS logo + title + subtitle
                AuthBrandHeader(
                    title = s.welcomeBackTitle,
                    subtitle = if (shopName.isNotBlank()) "$shopName • ${s.welcomeBackSubtitle}" else s.welcomeBackSubtitle,
                    headingColor = headingColor,
                    subtitleColor = subtitleColor,
                    isDark = isDark
                )

                // Floating rounded form card containing ONLY Role & Password + Recovery link
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = cardColor,
                    border = BorderStroke(1.dp, cardBorder),
                    shadowElevation = if (isDark) 0.dp else 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // FIELD 01 — User Role Dropdown (Owner / Manager / Cashier)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = s.userRole,
                                style = MaterialTheme.typography.labelMedium,
                                color = subtitleColor,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                            ExposedDropdownMenuBox(
                                expanded = roleExpanded,
                                onExpandedChange = { roleExpanded = !roleExpanded },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = roleDisplayLabel(selectedRole, s),
                                    onValueChange = {},
                                    readOnly = true,
                                    leadingIcon = { Icon(Icons.Outlined.Group, contentDescription = null) },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roleExpanded) },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = authFieldColors(isDark),
                                    modifier = Modifier
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                                        .fillMaxWidth()
                                        .testTag("login_role_dropdown")
                                )
                                ExposedDropdownMenu(
                                    expanded = roleExpanded,
                                    onDismissRequest = { roleExpanded = false }
                                ) {
                                    roles.forEach { role ->
                                        DropdownMenuItem(
                                            text = { Text(roleDisplayLabel(role, s)) },
                                            onClick = {
                                                selectedRole = role
                                                roleExpanded = false
                                                errorMsg = null
                                            },
                                            modifier = Modifier.testTag("login_role_option_${role.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }

                        // FIELD 02 — Password (with show/hide toggle)
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it; errorMsg = null },
                            placeholder = { Text(s.password) },
                            leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                            trailingIcon = {
                                IconButton(
                                    onClick = { passwordVisible = !passwordVisible },
                                    modifier = Modifier.testTag("login_password_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = if (passwordVisible) s.hidePassword else s.showPassword
                                    )
                                }
                            },
                            singleLine = true,
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            shape = RoundedCornerShape(16.dp),
                            colors = authFieldColors(isDark),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    focusManager.clearFocus()
                                    submit()
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewRequester(passwordRequester)
                                .onFocusChanged {
                                    if (it.isFocused) {
                                        scope.launch {
                                            passwordRequester.bringIntoView()
                                            submitRequester.bringIntoView()
                                        }
                                    }
                                }
                                .testTag("login_password_input")
                        )

                        // Secure Owner password recovery option
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Text(
                                text = s.forgotShort,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MediumSlateBlue,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showRecovery = true }
                                    .padding(horizontal = 6.dp, vertical = 10.dp)
                                    .testTag("login_forgot_password_link")
                            )
                        }
                    }
                }

                if (errorMsg != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMsg.orEmpty(),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                // Primary CTA button: Sign In
                AuthPrimaryButton(
                    text = s.signInLink,
                    isLoading = isSubmitting,
                    testTag = "login_submit_button",
                    modifier = Modifier.bringIntoViewRequester(submitRequester)
                ) {
                    focusManager.clearFocus()
                    submit()
                }

                Spacer(Modifier.height(6.dp))

                // Footer: Don't have an account? Create Account (ALWAYS available)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = s.dontHaveAccount,
                        style = MaterialTheme.typography.bodyMedium,
                        color = subtitleColor
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = s.createAccountLink,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MediumSlateBlue,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onGoToCreateAccount
                            )
                            .padding(horizontal = 6.dp, vertical = 12.dp)
                            .testTag("go_to_create_account_link")
                    )
                }
            }
        }
    }

    // Explicit multi-account disambiguation if multiple accounts share role + password
    disambiguationCandidates?.let { candidates ->
        AlertDialog(
            onDismissRequest = { disambiguationCandidates = null },
            title = { Text(s.selectAccountTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = s.selectAccountSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    candidates.forEach { user ->
                        val maskedEmail = user.email?.let(Security::maskEmail) ?: user.username
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    disambiguationCandidates = null
                                    if (password.isNotEmpty()) {
                                        submit(selectedUserId = user.id)
                                    }
                                }
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(user.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "$maskedEmail • ${user.shopName.ifBlank { user.role }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { disambiguationCandidates = null }) { Text(s.cancel) }
            }
        )
    }

    if (showRecovery) {
        var rKey by remember { mutableStateOf("") }
        var nPw by remember { mutableStateOf("") }
        var nPin by remember { mutableStateOf("") }
        var rErr by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showRecovery = false },
            title = { Text(s.recoveryResetTitle) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = rKey,
                        onValueChange = { rKey = it; rErr = null },
                        label = { Text(s.recoveryKeyLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = nPw,
                        onValueChange = { nPw = it; rErr = null },
                        label = { Text(s.newPassword) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = nPin,
                        onValueChange = { nPin = Accounting.normalizeDigits(it).filter { c -> c.isDigit() }.take(6) },
                        label = { Text(s.newPin) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (rErr != null) {
                        Text(rErr.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            dismissButton = { OutlinedButton(onClick = { showRecovery = false }) { Text(s.cancel) } },
            confirmButton = {
                Button(onClick = {
                    onResetRecovery(
                        rKey, nPw, nPin,
                        { nextKey ->
                            showRecovery = false
                            newlyIssuedKey = nextKey
                        },
                        { err -> rErr = err }
                    )
                }) { Text(s.resetOwnerLogin) }
            }
        )
    }

    if (newlyIssuedKey != null) {
        RecoveryKeyOneTimeDialog(
            recoveryKey = newlyIssuedKey.orEmpty(),
            onConfirmed = { newlyIssuedKey = null }
        )
    }
}

@Composable
fun RecoveryKeyOneTimeDialog(
    recoveryKey: String,
    onConfirmed: () -> Unit
) {
    val s = LocalStrings.current
    AlertDialog(
        onDismissRequest = {},
        icon = { Icon(Icons.Outlined.Key, contentDescription = null, tint = MediumSlateBlue) },
        title = { Text(s.recoveryKeyTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = s.recoveryKeyWarning,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SlateBlueContainerLight,
                    border = BorderStroke(1.dp, MediumSlateBlue),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = recoveryKey,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        letterSpacing = 1.5.sp,
                        textAlign = TextAlign.Center,
                        color = MediumSlateBlueDeep,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmed,
                modifier = Modifier.testTag("confirm_recovery_key_saved")
            ) {
                Text(s.iSavedRecoveryKey)
            }
        }
    )
}
