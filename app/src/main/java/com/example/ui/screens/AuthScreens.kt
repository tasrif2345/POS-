package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.Accounting
import com.example.core.AppLanguage
import com.example.core.LocalStrings
import com.example.data.AuthResult
import com.example.data.UserEntity
import com.example.ui.components.CleanCard
import com.example.ui.components.PinKeypad
import com.example.ui.components.SegmentedToggle
import com.example.ui.components.StatusPill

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
            .background(MaterialTheme.colorScheme.background)
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PointOfSale,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column {
                        Text(s.appName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        StatusPill(
                            text = s.offlineBadge,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                OutlinedButton(
                    onClick = { onLanguageChange(if (currentLanguage == AppLanguage.BN) "en" else "bn") },
                    modifier = Modifier.testTag("setup_language_toggle")
                ) {
                    Icon(Icons.Outlined.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(if (currentLanguage == AppLanguage.BN) "EN" else "বাংলা")
                }
            }

            Text(
                text = s.setupTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = s.setupSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            CleanCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(s.businessProfile, style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = shopName,
                        onValueChange = { shopName = it; errorMsg = null },
                        label = { Text(s.shopName) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("setup_shop_name")
                    )
                    OutlinedTextField(
                        value = ownerName,
                        onValueChange = { ownerName = it; errorMsg = null },
                        label = { Text(s.ownerName) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("setup_owner_name")
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("${s.phone} (${s.optional})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("${s.address} (${s.optional})") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            CleanCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(s.loginTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it.trim(); errorMsg = null },
                        label = { Text(s.username) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("setup_username")
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; errorMsg = null },
                        label = { Text(s.password) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth().testTag("setup_password")
                    )
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = Accounting.normalizeDigits(it).filter { c -> c.isDigit() }.take(6); errorMsg = null },
                        label = { Text(s.pin) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth().testTag("setup_pin")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = s.starterCatalogToggle,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f).padding(end = 12.dp)
                        )
                        Switch(
                            checked = loadStarter,
                            onCheckedChange = { loadStarter = it }
                        )
                    }
                }
            }

            if (errorMsg != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMsg.orEmpty(),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = {
                    onCompleteSetup(
                        shopName, ownerName, phone, address, username, password, pin,
                        currentLanguage.code, loadStarter
                    ) { err -> errorMsg = err }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("complete_setup_button")
            ) {
                Text(s.completeSetup, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(24.dp))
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
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = recoveryKey,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        letterSpacing = 1.5.sp,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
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
    val activeUsers = remember(users) { users.filter { it.active } }
    var selectedUser by remember(activeUsers) { mutableStateOf(activeUsers.firstOrNull()) }
    var modeIndex by remember { mutableStateOf(0) } // 0 = PIN, 1 = Password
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = shopName.ifBlank { s.appName },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = s.loginSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (activeUsers.size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    activeUsers.forEach { u ->
                        val selected = selectedUser?.id == u.id
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedUser = u; pin = ""; errorMsg = null },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(u.name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                Text(u.role, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            SegmentedToggle(
                options = listOf(s.loginWithPin, s.loginWithPassword),
                selectedIndex = modeIndex,
                onSelect = { modeIndex = it; errorMsg = null }
            )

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

            val uname = selectedUser?.username ?: activeUsers.firstOrNull()?.username.orEmpty()
            if (modeIndex == 0) {
                PinKeypad(
                    pinLength = pin.length,
                    onDigit = { d ->
                        val next = pin + d
                        pin = next
                        errorMsg = null
                    },
                    onBackspace = { if (pin.isNotEmpty()) pin = pin.dropLast(1) },
                    onSubmit = {
                        if (pin.length >= 4 && uname.isNotEmpty()) {
                            onLoginPin(uname, pin, ::handleAuthResult)
                        }
                    }
                )
            } else {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; errorMsg = null },
                    label = { Text(s.password) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth().testTag("login_password_input")
                )
                Button(
                    onClick = {
                        if (password.isNotEmpty() && uname.isNotEmpty()) {
                            onLoginPassword(uname, password, ::handleAuthResult)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("login_submit_button")
                ) {
                    Text(s.signIn)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { showRecovery = true }) {
                    Text(s.forgotLogin, style = MaterialTheme.typography.labelMedium)
                }
                TextButton(onClick = onToggleLanguage) {
                    Text(if (s.language == AppLanguage.BN) "English" else "বাংলা")
                }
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
