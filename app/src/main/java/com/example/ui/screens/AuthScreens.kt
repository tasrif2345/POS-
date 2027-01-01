package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.Accounting
import com.example.core.AppLanguage
import com.example.core.LocalStrings
import com.example.data.AuthResult
import com.example.data.UserEntity
import com.example.ui.components.PinKeypad

// 60-30-10 visual tokens: 60% White, 30% Black/Charcoal, 10% Medium Slate Blue (#7B68EE)
private val SlateBlueWaveLight = Color(0xFFA99BF8)
private val SlateBlueWaveMid = Color(0xFF7B68EE)
private val SlateBlueWaveDeep = Color(0xFF5A45DC)
private val SlateBlueBackLight = Color(0xFFC4B9FB)
private val SlateBlueBackMid = Color(0xFF8C7BF2)
private val SlateBlueSoftTint = Color(0xFFF0EEFD)
private val SlateBlueDeepInk = Color(0xFF2B2166)
private val AuthLightCanvas = Color(0xFFFFFFFF)
private val AuthInkBlack = Color(0xFF111318)
private val AuthMutedLabel = Color(0xFF5F6673)
private val AuthHairline = Color(0xFFE7E9F0)

/**
 * Decorative sculptural Medium Slate Blue ribbon tucked into the top-right corner, matching the reference UI.
 */
@Composable
private fun TopRightAccentWave(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Back shadow fold
        val backPath = Path().apply {
            moveTo(w * 0.22f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.90f)
            cubicTo(
                w * 0.72f, h * 0.88f,
                w * 0.34f, h * 0.92f,
                w * 0.26f, h * 0.76f
            )
            cubicTo(
                w * 0.14f, h * 0.56f,
                w * 0.04f, h * 0.30f,
                w * 0.22f, 0f
            )
            close()
        }
        drawPath(
            path = backPath,
            brush = Brush.linearGradient(
                colors = listOf(SlateBlueBackLight, SlateBlueBackMid)
            )
        )

        // Front sculpted fold
        val frontPath = Path().apply {
            moveTo(w * 0.42f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.82f)
            cubicTo(
                w * 0.76f, h * 0.79f,
                w * 0.45f, h * 0.84f,
                w * 0.34f, h * 0.64f
            )
            cubicTo(
                w * 0.24f, h * 0.44f,
                w * 0.28f, h * 0.18f,
                w * 0.42f, 0f
            )
            close()
        }
        drawPath(
            path = frontPath,
            brush = Brush.linearGradient(
                colors = listOf(SlateBlueWaveLight, SlateBlueWaveMid, SlateBlueWaveDeep)
            )
        )
    }
}

/**
 * Signature input field from the reference UI:
 * - Active / focused: elevated pure-white card with soft shadow, crisp micro-label, and bold value.
 * - Inactive / empty: clean flat row with outlined icon and subtle bottom hairline.
 */
@Composable
private fun ReferenceAuthField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    leadingIcon: ImageVector,
    modifier: Modifier = Modifier,
    isPassword: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: (() -> Unit)? = null,
    trailingActionText: String? = null,
    onTrailingAction: (() -> Unit)? = null,
    inputTestTag: String? = null
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    var focused by remember { mutableStateOf(false) }
    val elevated = focused || value.isNotEmpty()
    val elevation by animateDpAsState(targetValue = if (elevated) 10.dp else 0.dp, animationSpec = tween(180), label = "field_elev")
    val cardColor by animateColorAsState(
        targetValue = if (elevated) {
            if (isDark) Color(0xFF1A1E29) else Color.White
        } else {
            Color.Transparent
        },
        animationSpec = tween(180),
        label = "field_bg"
    )
    val textColor = if (isDark) Color(0xFFF5F6FA) else AuthInkBlack
    val labelColor = if (isDark) Color(0xFFA0A7B8) else AuthMutedLabel
    val dividerColor = if (isDark) Color(0xFF252B38) else AuthHairline
    val accentColor = MaterialTheme.colorScheme.primary

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (elevation > 0.dp) {
                    Modifier.shadow(
                        elevation = elevation,
                        shape = RoundedCornerShape(6.dp),
                        ambientColor = Color.Black.copy(alpha = if (isDark) 0.35f else 0.14f),
                        spotColor = Color.Black.copy(alpha = if (isDark) 0.35f else 0.14f)
                    )
                } else {
                    Modifier
                }
            ),
        shape = RoundedCornerShape(6.dp),
        color = cardColor,
        tonalElevation = 0.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (focused) accentColor else labelColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(12.dp))
                Box(modifier = Modifier.weight(1f)) {
                    Column(verticalArrangement = Arrangement.Center) {
                        if (elevated) {
                            Text(
                                text = label.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = labelColor,
                                letterSpacing = 0.6.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                        }
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (!elevated) {
                                Text(
                                    text = label.uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = labelColor,
                                    letterSpacing = 0.6.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = value,
                                onValueChange = onValueChange,
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = textColor,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = MaterialTheme.typography.bodyLarge.fontFamily
                                ),
                                cursorBrush = SolidColor(accentColor),
                                visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = keyboardType,
                                    imeAction = imeAction
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { onImeAction?.invoke() },
                                    onGo = { onImeAction?.invoke() }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { focused = it.isFocused }
                                    .then(if (inputTestTag != null) Modifier.testTag(inputTestTag) else Modifier)
                            )
                        }
                    }
                }
                if (trailingActionText != null && onTrailingAction != null) {
                    TextButton(
                        onClick = onTrailingAction,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = trailingActionText.uppercase(),
                            color = accentColor,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp
                        )
                    }
                }
            }
            if (!elevated) {
                HorizontalDivider(
                    color = dividerColor,
                    thickness = 1.dp,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }
        }
    }
}

/**
 * Right-aligned Medium Slate Blue gradient pill CTA button with trailing arrow icon (`LOGIN →` / `SIGN UP →`).
 */
@Composable
private fun SlateBluePillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val brush = if (enabled) {
        Brush.horizontalGradient(listOf(SlateBlueWaveLight, SlateBlueWaveMid, SlateBlueWaveDeep))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFFD5D8E0), Color(0xFFC0C5D0)))
    }
    Box(
        modifier = modifier
            .heightIn(min = 50.dp)
            .shadow(
                elevation = if (enabled) 10.dp else 0.dp,
                shape = RoundedCornerShape(50),
                ambientColor = SlateBlueWaveDeep.copy(alpha = 0.42f),
                spotColor = SlateBlueWaveDeep.copy(alpha = 0.42f)
            )
            .clip(RoundedCornerShape(50))
            .background(brush)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 28.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = text.uppercase(),
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun OwnerSetupScreen(
    currentLanguage: AppLanguage,
    onLanguageChange: (String) -> Unit,
    onCompleteSetup: (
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
    ) -> Unit
) {
    val s = LocalStrings.current
    val isBn = s.language == AppLanguage.BN
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val canvasColor = if (isDark) MaterialTheme.colorScheme.background else AuthLightCanvas
    val headingColor = if (isDark) Color(0xFFF5F6FA) else AuthInkBlack
    val subtitleColor = if (isDark) Color(0xFFA0A7B8) else AuthMutedLabel
    val accentColor = MaterialTheme.colorScheme.primary

    var shopName by remember { mutableStateOf("") }
    var ownerName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("owner") }
    var password by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var loadStarter by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasColor)
            .imePadding()
    ) {
        TopRightAccentWave(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(width = 165.dp, height = 110.dp)
        )

        Column(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxSize()
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top controls row (matches clean minimal left back/language slot opposite top-right wave)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onLanguageChange(if (currentLanguage == AppLanguage.BN) "en" else "bn") },
                    modifier = Modifier.testTag("setup_language_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Language,
                        contentDescription = s.languageLabel,
                        tint = headingColor
                    )
                }
                Spacer(Modifier.size(48.dp))
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = if (isBn) "নতুন অ্যাকাউন্ট" else "Create Account",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.ExtraBold,
                color = headingColor
            )
            Text(
                text = "${s.appName} • ${s.setupSubtitle}",
                style = MaterialTheme.typography.bodyMedium,
                color = subtitleColor
            )

            Spacer(Modifier.height(10.dp))

            ReferenceAuthField(
                value = shopName,
                onValueChange = { shopName = it; errorMsg = null },
                label = s.shopName,
                leadingIcon = Icons.Outlined.Storefront,
                inputTestTag = "setup_shop_name"
            )
            ReferenceAuthField(
                value = ownerName,
                onValueChange = { ownerName = it; errorMsg = null },
                label = s.ownerName,
                leadingIcon = Icons.Outlined.Person,
                inputTestTag = "setup_owner_name"
            )
            ReferenceAuthField(
                value = username,
                onValueChange = { username = it.trim(); errorMsg = null },
                label = s.username,
                leadingIcon = Icons.Outlined.Person,
                inputTestTag = "setup_username"
            )
            ReferenceAuthField(
                value = phone,
                onValueChange = { phone = it },
                label = "${s.phone} (${s.optional})",
                leadingIcon = Icons.Outlined.Phone,
                keyboardType = KeyboardType.Phone
            )
            ReferenceAuthField(
                value = address,
                onValueChange = { address = it },
                label = "${s.address} (${s.optional})",
                leadingIcon = Icons.Outlined.LocationOn
            )
            ReferenceAuthField(
                value = password,
                onValueChange = { password = it; errorMsg = null },
                label = s.password,
                leadingIcon = Icons.Outlined.Lock,
                isPassword = true,
                inputTestTag = "setup_password"
            )
            ReferenceAuthField(
                value = pin,
                onValueChange = {
                    pin = Accounting.normalizeDigits(it).filter { c -> c.isDigit() }.take(6)
                    errorMsg = null
                },
                label = s.pin,
                leadingIcon = Icons.Outlined.Dialpad,
                isPassword = true,
                keyboardType = KeyboardType.NumberPassword,
                imeAction = ImeAction.Done,
                inputTestTag = "setup_pin"
            )

            Spacer(Modifier.height(2.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = s.starterCatalogToggle,
                    style = MaterialTheme.typography.bodySmall,
                    color = subtitleColor,
                    modifier = Modifier.weight(1f).padding(end = 12.dp)
                )
                Switch(
                    checked = loadStarter,
                    onCheckedChange = { loadStarter = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = SlateBlueWaveMid
                    )
                )
            }

            if (errorMsg != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMsg.orEmpty(),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Right-aligned gradient pill CTA matching reference UI
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                SlateBluePillButton(
                    text = if (isBn) "শুরু করুন" else "Sign Up",
                    onClick = {
                        onCompleteSetup(
                            shopName, ownerName, phone, address, username, password, pin,
                            currentLanguage.code, loadStarter
                        ) { err -> errorMsg = err }
                    },
                    modifier = Modifier.testTag("complete_setup_button")
                )
            }

            Spacer(Modifier.height(18.dp))

            // Subtle language footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = s.offlineBadge,
                    style = MaterialTheme.typography.bodySmall,
                    color = subtitleColor
                )
                Text(
                    text = "  •  ",
                    style = MaterialTheme.typography.bodySmall,
                    color = subtitleColor
                )
                Text(
                    text = if (isBn) "English" else "বাংলা",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onLanguageChange(if (currentLanguage == AppLanguage.BN) "en" else "bn") }
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                )
            }
            Spacer(Modifier.height(20.dp))
        }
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
        icon = { Icon(Icons.Outlined.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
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
                    color = SlateBlueSoftTint,
                    border = BorderStroke(1.dp, SlateBlueWaveMid),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = recoveryKey,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        letterSpacing = 1.5.sp,
                        textAlign = TextAlign.Center,
                        color = SlateBlueDeepInk,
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

@Composable
fun LoginScreen(
    shopName: String,
    users: List<UserEntity>,
    onLoginPin: (username: String, pin: String, onResult: (AuthResult) -> Unit) -> Unit,
    onLoginPassword: (username: String, password: String, onResult: (AuthResult) -> Unit) -> Unit,
    onResetRecovery: (key: String, newPw: String, newPin: String, onSuccess: (String) -> Unit, onError: (String) -> Unit) -> Unit,
    onToggleLanguage: () -> Unit
) {
    val s = LocalStrings.current
    val isBn = s.language == AppLanguage.BN
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val canvasColor = if (isDark) MaterialTheme.colorScheme.background else AuthLightCanvas
    val headingColor = if (isDark) Color(0xFFF5F6FA) else AuthInkBlack
    val subtitleColor = if (isDark) Color(0xFFA0A7B8) else AuthMutedLabel
    val accentColor = MaterialTheme.colorScheme.primary

    val activeUsers = remember(users) { users.filter { it.active } }
    var selectedUser by remember(activeUsers) { mutableStateOf(activeUsers.firstOrNull()) }
    var usernameInput by remember(selectedUser) { mutableStateOf(selectedUser?.username.orEmpty()) }
    var usePinKeypad by remember { mutableStateOf(false) } // Default to sleek Login fields matching reference UI
    var pin by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showRecovery by remember { mutableStateOf(false) }
    var newlyIssuedKey by remember { mutableStateOf<String?>(null) }

    fun handleAuthResult(res: AuthResult) {
        when (res) {
            is AuthResult.Success -> errorMsg = null
            is AuthResult.LockedOut -> {
                pin = ""
                errorMsg = "${s.lockedOutMessage} (${res.remainingSeconds}s)"
            }
            is AuthResult.Failed -> {
                pin = ""
                errorMsg = "${res.message}${if (res.attemptsLeft > 0) " (${res.attemptsLeft} left)" else ""}"
            }
        }
    }

    val effectiveUsername = if (usePinKeypad) {
        selectedUser?.username ?: activeUsers.firstOrNull()?.username.orEmpty()
    } else {
        usernameInput.trim().ifEmpty { activeUsers.firstOrNull()?.username.orEmpty() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasColor)
            .imePadding()
    ) {
        TopRightAccentWave(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(width = 165.dp, height = 112.dp)
        )

        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxSize()
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top spacer & optional language button
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start
                ) {
                    IconButton(
                        onClick = onToggleLanguage,
                        modifier = Modifier.testTag("login_language_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Language,
                            contentDescription = s.languageLabel,
                            tint = subtitleColor
                        )
                    }
                }

                Spacer(Modifier.height(if (usePinKeypad) 12.dp else 64.dp))

                Text(
                    text = if (isBn) "লগইন" else "Login",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = headingColor
                )
                Text(
                    text = if (shopName.isNotBlank()) "$shopName • ${s.loginSubtitle}" else "Please sign in to continue.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = subtitleColor
                )

                if (activeUsers.size > 1) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        activeUsers.forEach { u ->
                            val selected = selectedUser?.id == u.id
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        selectedUser = u
                                        usernameInput = u.username
                                        pin = ""
                                        errorMsg = null
                                    },
                                shape = RoundedCornerShape(50),
                                color = if (selected) {
                                    if (isDark) MaterialTheme.colorScheme.primaryContainer else SlateBlueSoftTint
                                } else {
                                    Color.Transparent
                                },
                                border = BorderStroke(1.dp, if (selected) accentColor else if (isDark) Color(0xFF252B38) else AuthHairline)
                            ) {
                                Text(
                                    text = "${u.name} (${u.role})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) {
                                        if (isDark) MaterialTheme.colorScheme.onPrimaryContainer else SlateBlueDeepInk
                                    } else {
                                        subtitleColor
                                    },
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(if (usePinKeypad) 8.dp else 22.dp))

                if (errorMsg != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMsg.orEmpty(),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (!usePinKeypad) {
                    ReferenceAuthField(
                        value = usernameInput,
                        onValueChange = { usernameInput = it; errorMsg = null },
                        label = s.username,
                        leadingIcon = Icons.Outlined.Person,
                        inputTestTag = "login_username_input"
                    )

                    Spacer(Modifier.height(6.dp))

                    ReferenceAuthField(
                        value = password,
                        onValueChange = { password = it; errorMsg = null },
                        label = s.password,
                        leadingIcon = Icons.Outlined.Lock,
                        isPassword = true,
                        imeAction = ImeAction.Done,
                        onImeAction = {
                            if (password.isNotEmpty() && effectiveUsername.isNotEmpty()) {
                                onLoginPassword(effectiveUsername, password, ::handleAuthResult)
                            }
                        },
                        trailingActionText = if (isBn) "রিসেট" else "FORGOT",
                        onTrailingAction = { showRecovery = true },
                        inputTestTag = "login_password_input"
                    )

                    Spacer(Modifier.height(22.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        SlateBluePillButton(
                            text = if (isBn) "লগইন" else "Login",
                            onClick = {
                                if (password.isNotEmpty() && effectiveUsername.isNotEmpty()) {
                                    onLoginPassword(effectiveUsername, password, ::handleAuthResult)
                                } else {
                                    errorMsg = if (isBn) "পাসওয়ার্ড লিখুন" else "Please enter your password"
                                }
                            },
                            modifier = Modifier.testTag("login_submit_button")
                        )
                    }
                } else {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        PinKeypad(
                            pinLength = pin.length,
                            onDigit = { d ->
                                pin += d
                                errorMsg = null
                            },
                            onBackspace = { if (pin.isNotEmpty()) pin = pin.dropLast(1) },
                            onSubmit = {
                                if (pin.length >= 4 && effectiveUsername.isNotEmpty()) {
                                    onLoginPin(effectiveUsername, pin, ::handleAuthResult)
                                }
                            }
                        )
                    }
                }
            }

            // Bottom footer matching reference screenshot ("Don't have an account? Sign up" slot)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 28.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (usePinKeypad) {
                        if (isBn) "পাসওয়ার্ড দিয়ে লগইন করবেন?" else "Prefer password login?"
                    } else {
                        if (isBn) "দ্রুত পিন দিয়ে ঢুকবেন?" else "Quick staff access?"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = subtitleColor
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (usePinKeypad) s.loginWithPassword else s.loginWithPin,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            usePinKeypad = !usePinKeypad
                            pin = ""
                            errorMsg = null
                        }
                        .padding(horizontal = 4.dp, vertical = 12.dp)
                )
            }
        }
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
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
