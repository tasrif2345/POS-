package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SwitchAccount
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.Accounting
import com.example.core.LocalStrings
import com.example.core.PosPermission
import com.example.data.AuthAttemptEntity
import com.example.data.SessionEntity
import com.example.data.UserEntity
import com.example.ui.PosViewModel
import com.example.ui.components.CleanCard
import com.example.ui.components.StatusPill

@Composable
fun AccountSecurityScreen(
    vm: PosViewModel,
    currentUser: UserEntity,
    currentSession: SessionEntity?,
    authAttempts: List<AuthAttemptEntity>,
    onOpenCreateAccount: () -> Unit,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val lang = s.language
    val isOwner = vm.can(PosPermission.MANAGE_ACCOUNTS)

    var newPin by remember { mutableStateOf("") }
    var pinFeedback by remember { mutableStateOf<String?>(null) }

    SubScreenScaffold(title = s.accountAndSecurity, onBack = onBack) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Active Session Card
            item {
                CleanCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Outlined.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(s.activeSessionTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            StatusPill(
                                text = currentUser.role,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Text(currentUser.name, style = MaterialTheme.typography.titleLarge)
                        if (!currentUser.email.isNullOrBlank()) {
                            Text(currentUser.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (currentSession != null) {
                            Text(
                                text = "Issued: ${Accounting.formatDateTime(currentSession.issuedAtUtc, lang)} • Expires: ${Accounting.formatDateTime(currentSession.expiresAtUtc, lang)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { vm.switchAccount() },
                                modifier = Modifier.weight(1f).testTag("security_switch_account")
                            ) {
                                Icon(Icons.Outlined.SwitchAccount, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(s.switchAccount)
                            }
                            Button(
                                onClick = { vm.logout() },
                                modifier = Modifier.weight(1f).testTag("security_logout")
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(s.logout)
                            }
                        }
                    }
                }
            }

            // Optional Quick Approval PIN Card
            item {
                CleanCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(s.pin, style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = newPin,
                            onValueChange = { newPin = Accounting.normalizeDigits(it).filter { c -> c.isDigit() }.take(6); pinFeedback = null },
                            label = { Text(s.newPin) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                vm.updateMyPin(
                                    newPin,
                                    onSuccess = { newPin = ""; pinFeedback = "PIN updated" },
                                    onError = { err -> pinFeedback = err }
                                )
                            },
                            enabled = newPin.length in 4..6,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(s.save)
                        }
                        if (pinFeedback != null) {
                            Text(pinFeedback.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            // Owner-only Account Creation shortcut
            if (isOwner) {
                item {
                    OutlinedButton(
                        onClick = onOpenCreateAccount,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("security_create_account_button")
                    ) {
                        Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(s.createAccountTitle)
                    }
                }
            }

            // Recent Auth Attempts
            if (authAttempts.isNotEmpty()) {
                item {
                    Text(
                        text = "Recent Auth Activity",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                items(authAttempts.take(15), key = { it.id }) { a ->
                    CleanCard {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${a.method} • ${a.roleAttempted}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "${a.reason} • ${Accounting.formatDateTime(a.createdAtUtc, lang)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = if (a.success) "OK" else "FAIL",
                                containerColor = if (a.success) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                                contentColor = if (a.success) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}
