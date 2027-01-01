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
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.AppMode
import com.example.ui.DDeliveryViewModel
import com.example.ui.components.DDeliveryLogoMark
import com.example.ui.theme.*

private enum class SignInMethod { GOOGLE, EMAIL, SMS }

@Composable
fun AuthScreen(vm: DDeliveryViewModel) {
    val context = LocalContext.current
    val isLoading by vm.isAuthLoading.collectAsStateWithLifecycle()
    val isSupabaseReady = vm.isSupabaseConfigured

    var method by remember { mutableStateOf(SignInMethod.GOOGLE) }
    var isSignUp by remember { mutableStateOf(false) }
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("+263") }
    var password by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var otpSent by remember { mutableStateOf(false) }
    var passwordVisible by remember { mutableStateOf(false) }

    val fieldShape = RoundedCornerShape(16.dp)
    val primaryButtonShape = RoundedCornerShape(16.dp)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AlabasterCanvas)
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 480.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            DDeliveryLogoMark(height = 58.dp)
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(
                    text = if (isSignUp) "Create your account" else "Welcome to D Delivery",
                    style = MaterialTheme.typography.headlineLarge,
                    color = AsphaltCharcoal
                )
                Text(
                    text = if (isSignUp) "A better way to send and receive." else "Send it. We’ll take it from here.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = CharcoalMuted
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = PureSurface,
                border = BorderStroke(1.dp, SlateOutline)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = if (isSignUp) "Choose how to get started" else "Continue with",
                        style = MaterialTheme.typography.titleMedium,
                        color = AsphaltCharcoal
                    )

                    // Provider selection is deliberately explicit; each option opens its own flow.
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        MethodButton(
                            title = "Continue with Google",
                            subtitle = "Use your Google account",
                            selected = method == SignInMethod.GOOGLE,
                            onClick = { method = SignInMethod.GOOGLE },
                            testTag = "auth_method_google",
                            shape = fieldShape
                        )
                        MethodButton(
                            title = "Continue with email",
                            subtitle = "Use an email address and password",
                            selected = method == SignInMethod.EMAIL,
                            onClick = { method = SignInMethod.EMAIL },
                            testTag = "auth_method_email",
                            shape = fieldShape
                        )
                        MethodButton(
                            title = "Continue with SMS",
                            subtitle = "Get a one-time code on your phone",
                            selected = method == SignInMethod.SMS,
                            onClick = { method = SignInMethod.SMS; otpSent = false; otpCode = "" },
                            testTag = "auth_method_sms",
                            shape = fieldShape
                        )
                    }

                    HorizontalDivider(color = SlateOutline)

                    when (method) {
                        SignInMethod.GOOGLE -> {
                            Text(
                                "Sign in securely using your Google account.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CharcoalMuted
                            )
                            val googleUrl = vm.supabaseAuth.googleOAuthAuthorizeUrl()
                            Button(
                                onClick = {
                                    if (googleUrl != null) {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(googleUrl)))
                                    }
                                },
                                enabled = !isLoading && isSupabaseReady && googleUrl != null,
                                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("google_sign_in_button"),
                                shape = primaryButtonShape,
                                colors = ButtonDefaults.buttonColors(containerColor = SignalOrange, contentColor = Color.White)
                            ) {
                                if (isLoading) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                                else Text("Continue with Google", fontWeight = FontWeight.SemiBold)
                            }
                        }

                        SignInMethod.EMAIL -> {
                            if (isSignUp) {
                                OutlinedTextField(
                                    value = fullName,
                                    onValueChange = { fullName = it },
                                    label = { Text("Full name") },
                                    leadingIcon = { Icon(Icons.Filled.Person, null) },
                                    modifier = Modifier.fillMaxWidth().testTag("signup_name_input"),
                                    singleLine = true,
                                    shape = fieldShape
                                )
                            }
                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it },
                                label = { Text("Email address") },
                                leadingIcon = { Icon(Icons.Filled.Email, null) },
                                modifier = Modifier.fillMaxWidth().testTag("supabase_email_input"),
                                singleLine = true,
                                shape = fieldShape
                            )
                            if (isSignUp) {
                                OutlinedTextField(
                                    value = phone,
                                    onValueChange = { phone = it },
                                    label = { Text("Phone number (optional)") },
                                    leadingIcon = { Icon(Icons.Filled.PhoneAndroid, null) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    shape = fieldShape
                                )
                            }
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("Password") },
                                leadingIcon = { Icon(Icons.Filled.Lock, null) },
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = if (passwordVisible) "Hide password" else "Show password")
                                    }
                                },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth().testTag("supabase_password_input"),
                                singleLine = true,
                                shape = fieldShape
                            )
                            Button(
                                onClick = {
                                    if (isSignUp) vm.signUpWithSupabaseEmail(fullName, email, phone, password)
                                    else vm.signInWithSupabaseEmail(email, password)
                                },
                                enabled = !isLoading && isSupabaseReady,
                                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("supabase_submit_button"),
                                shape = primaryButtonShape,
                                colors = ButtonDefaults.buttonColors(containerColor = SignalOrange, contentColor = Color.White)
                            ) {
                                if (isLoading) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                                else Text(if (isSignUp) "Create account" else "Sign in", fontWeight = FontWeight.SemiBold)
                            }
                            if (!isSignUp) {
                                TextButton(
                                    onClick = { vm.sendSupabaseRecovery(email) },
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                ) { Text("Forgot password?") }
                            }
                        }

                        SignInMethod.SMS -> {
                            Text(
                                "We’ll text a one-time verification code to your mobile number.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CharcoalMuted
                            )
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it },
                                label = { Text("Mobile number") },
                                placeholder = { Text("+263 77 123 4567") },
                                leadingIcon = { Icon(Icons.Filled.PhoneAndroid, null) },
                                modifier = Modifier.fillMaxWidth().testTag("sms_phone_input"),
                                singleLine = true,
                                shape = fieldShape
                            )
                            if (otpSent) {
                                OutlinedTextField(
                                    value = otpCode,
                                    onValueChange = { otpCode = it.filter(Char::isDigit).take(8) },
                                    label = { Text("Verification code") },
                                    modifier = Modifier.fillMaxWidth().testTag("sms_otp_input"),
                                    singleLine = true,
                                    shape = fieldShape
                                )
                            }
                            Button(
                                onClick = {
                                    if (otpSent) vm.verifySupabasePhoneOtp(phone, otpCode)
                                    else {
                                        vm.sendSupabasePhoneOtp(phone)
                                        otpSent = true
                                    }
                                },
                                enabled = !isLoading && isSupabaseReady,
                                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("sms_submit_button"),
                                shape = primaryButtonShape,
                                colors = ButtonDefaults.buttonColors(containerColor = SignalOrange, contentColor = Color.White)
                            ) {
                                if (isLoading) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                                else Text(if (otpSent) "Verify and continue" else "Send verification code", fontWeight = FontWeight.SemiBold)
                            }
                            if (otpSent) {
                                TextButton(onClick = { otpSent = false; otpCode = "" }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                                    Text("Change phone number")
                                }
                            }
                        }
                    }

                    if (!isSupabaseReady) {
                        Text(
                            "Sign-in is temporarily unavailable. Please try again later.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonAlert
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (isSignUp) "Already have an account?" else "New to D Delivery?",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CharcoalMuted
                        )
                        TextButton(onClick = { isSignUp = !isSignUp; otpSent = false }) {
                            Text(if (isSignUp) "Sign in" else "Create account", color = SignalOrangeDark, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            Text(
                "By continuing, you agree to our Terms of Service and Privacy Policy.",
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall,
                color = CharcoalMuted,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            TextButton(
                onClick = {
                    vm.createOrEnterLocalAccount("Guest", "", "")
                },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text("Continue in offline mode", color = CharcoalMuted)
            }
        }
    }
}

@Composable
private fun MethodButton(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    shape: RoundedCornerShape
) {
    val borderColor = if (selected) SignalOrange else SlateOutline
    Surface(
        modifier = Modifier.fillMaxWidth().testTag(testTag).clickable(onClick = onClick),
        shape = shape,
        color = if (selected) SignalOrangeSoft.copy(alpha = 0.55f) else PureSurface,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RadioButton(selected = selected, onClick = onClick, colors = RadioButtonDefaults.colors(selectedColor = SignalOrange))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = AsphaltCharcoal)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = CharcoalMuted)
            }
            Icon(Icons.Filled.ArrowForward, contentDescription = null, tint = if (selected) SignalOrangeDark else CharcoalMuted)
        }
    }
}
