package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.DDeliveryViewModel
import com.example.ui.components.CashOnlyBadge
import com.example.ui.components.DDeliveryLogoMark
import com.example.ui.components.StatusPill
import com.example.ui.theme.*

@Composable
fun AuthScreen(vm: DDeliveryViewModel) {
    val context = LocalContext.current
    val isLoading by vm.isAuthLoading.collectAsStateWithLifecycle()
    val existingAccounts by vm.allAccounts.collectAsStateWithLifecycle()
    val isSupabaseReady = vm.isSupabaseConfigured

    var authTab by remember { mutableIntStateOf(if (isSupabaseReady) 0 else 2) } // 0=Email, 1=Phone OTP, 2=Local Workspace
    var isSignUp by remember { mutableStateOf(false) }

    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("+263") }
    var password by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var otpSent by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(PureSurface, AlabasterCanvas, AlabasterCanvas)
                )
            )
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 540.dp)
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(Modifier.height(6.dp))

            // Brand hero card with the edited D delivery logo
            DDeliveryLogoMark(height = 112.dp)

            Text(
                text = "Anything. Anywhere. Delivered.",
                style = MaterialTheme.typography.titleMedium,
                color = AsphaltCharcoal,
                textAlign = TextAlign.Center
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CashOnlyBadge()
                StatusPill(
                    label = "HARARE V1.2",
                    containerColor = SignalOrangeSoft,
                    contentColor = SignalOrangeDark,
                    icon = Icons.Filled.LocationOn
                )
            }

            // Supabase Status Card (transparently truthful!)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = if (isSupabaseReady) EmeraldContainer else AmberContainer,
                border = BorderStroke(
                    1.dp,
                    if (isSupabaseReady) EmeraldTrust.copy(alpha = 0.25f) else AmberWarning.copy(alpha = 0.3f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (isSupabaseReady) Icons.Filled.CloudDone else Icons.Filled.Info,
                        contentDescription = null,
                        tint = if (isSupabaseReady) EmeraldTrust else AmberWarning,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isSupabaseReady) "Supabase Auth Connected" else "Supabase Credentials Pending",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSupabaseReady) EmeraldTrust else AmberWarning
                        )
                        Text(
                            text = if (isSupabaseReady) {
                                "Logins authenticate against your configured Supabase project using the publishable anon key."
                            } else {
                                "Add SUPABASE_URL and SUPABASE_ANON_KEY in AI Studio Secrets to enable live Supabase logins. You can still run every delivery, driver, verify, and ledger workflow in Local Workspace mode below."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = AsphaltCharcoal.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            // Auth Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = PureSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shadowElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        listOf("Email", "Phone OTP", "Local").forEachIndexed { idx, label ->
                            SegmentedButton(
                                selected = authTab == idx,
                                onClick = { authTab = idx },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
                                modifier = Modifier.testTag("auth_tab_$idx")
                            ) {
                                Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    when (authTab) {
                        0 -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (isSignUp) "Create Supabase Account" else "Sign In with Supabase",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                TextButton(onClick = { isSignUp = !isSignUp }) {
                                    Text(if (isSignUp) "Have account?" else "New user?")
                                }
                            }
                            if (isSignUp) {
                                OutlinedTextField(
                                    value = fullName,
                                    onValueChange = { fullName = it },
                                    label = { Text("Full Name") },
                                    leadingIcon = { Icon(Icons.Outlined.Person, null) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = phone,
                                    onValueChange = { phone = it },
                                    label = { Text("Phone (+263...)") },
                                    leadingIcon = { Icon(Icons.Outlined.Phone, null) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it },
                                label = { Text("Email address") },
                                leadingIcon = { Icon(Icons.Outlined.Email, null) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("supabase_email_input")
                            )
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("Password") },
                                leadingIcon = { Icon(Icons.Outlined.Lock, null) },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("supabase_password_input")
                            )
                            Button(
                                onClick = {
                                    if (isSignUp) vm.signUpWithSupabaseEmail(fullName, email, phone, password)
                                    else vm.signInWithSupabaseEmail(email, password)
                                },
                                enabled = !isLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("supabase_submit_button")
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text(if (isSignUp) "Create Account" else "Sign In")
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                TextButton(onClick = { vm.sendSupabaseRecovery(email) }) {
                                    Text("Recover password")
                                }
                                vm.supabaseAuth.googleOAuthAuthorizeUrl()?.let { url ->
                                    TextButton(onClick = {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    }) {
                                        Text("Google OAuth")
                                    }
                                }
                            }
                        }

                        1 -> {
                            Text("Phone OTP (Supabase SMS)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Enter your Zimbabwean mobile number (+263...) to request an SMS OTP from your Supabase Auth provider.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it },
                                label = { Text("Phone (+26377...)") },
                                leadingIcon = { Icon(Icons.Outlined.PhoneAndroid, null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (otpSent) {
                                OutlinedTextField(
                                    value = otpCode,
                                    onValueChange = { otpCode = it },
                                    label = { Text("6-digit OTP code") },
                                    leadingIcon = { Icon(Icons.Outlined.Pin, null) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Button(
                                onClick = {
                                    if (!otpSent) {
                                        vm.sendSupabasePhoneOtp(phone)
                                        if (isSupabaseReady) otpSent = true
                                    } else {
                                        vm.verifySupabasePhoneOtp(phone, otpCode)
                                    }
                                },
                                enabled = !isLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                            ) {
                                Text(if (!otpSent) "Send SMS OTP" else "Verify OTP & Sign In")
                            }
                        }

                        2 -> {
                            Text("Local Device Workspace", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "One account supports Customer mode immediately, Driver mode after Verification Admin approval, plus D Delivery Verify & Admin Desk.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = fullName,
                                onValueChange = { fullName = it },
                                label = { Text("Full Name") },
                                leadingIcon = { Icon(Icons.Outlined.Person, null) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("local_name_input")
                            )
                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it },
                                label = { Text("Email (optional)") },
                                leadingIcon = { Icon(Icons.Outlined.Email, null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it },
                                label = { Text("Phone (+263...)") },
                                leadingIcon = { Icon(Icons.Outlined.Phone, null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { vm.createOrEnterLocalAccount(fullName, email, phone) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("local_continue_button")
                            ) {
                                Icon(Icons.Filled.Login, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Continue to D Delivery")
                            }
                        }
                    }
                }
            }

            // Existing accounts on this device (allows realistic multi-account duplicate-ID / self-approval testing!)
            if (existingAccounts.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = PureSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Saved Accounts on Device", style = MaterialTheme.typography.titleSmall)
                        existingAccounts.forEach { acc ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { vm.switchExistingAccount(acc.accountId) }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(acc.fullName, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                                    Text(
                                        "${acc.email.ifBlank { acc.phone.ifBlank { acc.accountId } }} • ${acc.authProvider}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(Icons.Filled.ChevronRight, contentDescription = "Sign in", tint = SignalOrange)
                            }
                        }
                    }
                }
            }

            // Shopkeeper Verify quick entry (no login required per Section 15!)
            OutlinedButton(
                onClick = {
                    vm.createOrEnterLocalAccount("Shopkeeper Verifier", "", "")
                    vm.switchMode(com.example.domain.AppMode.VERIFY)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Filled.QrCodeScanner, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Open D Delivery Verify (Shops)")
            }

            Text(
                "ddelivery.co.zw • verify.ddelivery.co.zw • Version 1.2 Cash-Only",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}
