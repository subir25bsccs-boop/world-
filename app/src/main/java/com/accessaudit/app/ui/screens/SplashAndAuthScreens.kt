package com.accessaudit.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.accessaudit.app.R
import com.accessaudit.app.data.AccessAuditState
import com.accessaudit.app.ui.theme.CyanAccent
import com.accessaudit.app.ui.theme.NavyBg
import com.accessaudit.app.ui.theme.RoyalBlue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(800), label = "splashAlpha")

    LaunchedEffect(Unit) {
        visible = true
        delay(1400)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(NavyBg, RoyalBlue.copy(alpha = 0.25f), NavyBg))),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .alpha(alpha)
                .padding(24.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_accessaudit_logo),
                contentDescription = "AccessAudit logo",
                modifier = Modifier
                    .size(96.dp)
                    .clip(RoundedCornerShape(24.dp)),
            )
            Spacer(Modifier.height(20.dp))
            Text(
                text = "AccessAudit",
                fontSize = 32.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Web Accessibility Checker for Developers",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(28.dp))
            LinearProgressIndicator(
                color = CyanAccent,
                modifier = Modifier
                    .width(160.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
            )
        }
    }
}

@Composable
fun AuthScreen(
    state: AccessAuditState,
    onAuthenticated: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var isRegister by remember { mutableStateOf(false) }
    var showForgot by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_accessaudit_logo),
                    contentDescription = "AccessAudit logo",
                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)),
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = when {
                        showForgot -> "Reset Password"
                        isRegister -> "Create Account"
                        else -> "Welcome to AccessAudit"
                    },
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = when {
                        showForgot -> "Enter your registered email to receive reset steps."
                        isRegister -> "Register to save scans and track WCAG scores."
                        else -> "Sign in with your email and password."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(20.dp))

                if (isRegister && !showForgot) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Full Name") },
                        leadingIcon = { Icon(Icons.Outlined.Person, null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email Address") },
                    leadingIcon = { Icon(Icons.Outlined.Email, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (!showForgot) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        leadingIcon = { Icon(Icons.Outlined.Lock, null) },
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = "Toggle password",
                                )
                            }
                        },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (message != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = message!!,
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                }

                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = {
                        message = null
                        if (!email.contains("@") || !email.contains(".")) {
                            message = "Please enter a valid email address."
                            return@Button
                        }
                        if (!showForgot && password.length < 8) {
                            message = "Password must be at least 8 characters."
                            return@Button
                        }
                        busy = true
                        scope.launch {
                            try {
                                when {
                                    showForgot -> {
                                        message = state.api.forgotPassword(state.apiBaseUrl, email.trim())
                                    }
                                    isRegister -> {
                                        val session = state.api.register(state.apiBaseUrl, name.trim(), email.trim(), password)
                                        state.saveSession(session.token, session.user)
                                        onAuthenticated()
                                    }
                                    else -> {
                                        val session = state.api.login(state.apiBaseUrl, email.trim(), password)
                                        state.saveSession(session.token, session.user)
                                        onAuthenticated()
                                    }
                                }
                            } catch (e: Exception) {
                                message = e.message ?: "Request failed. Check your backend URL."
                            } finally {
                                busy = false
                            }
                        }
                    },
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text(
                            when {
                                showForgot -> "Send Reset Link"
                                isRegister -> "Create Account"
                                else -> "Sign In"
                            },
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                if (!showForgot && !isRegister) {
                    TextButton(onClick = { showForgot = true; message = null }) {
                        Text("Forgot password?")
                    }
                }
                TextButton(onClick = {
                    if (showForgot) {
                        showForgot = false
                    } else {
                        isRegister = !isRegister
                    }
                    message = null
                }) {
                    Text(
                        when {
                            showForgot -> "Back to Sign In"
                            isRegister -> "Already have an account? Sign In"
                            else -> "New here? Create an account"
                        },
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                OutlinedButton(
                    onClick = {
                        state.continueAsGuest()
                        onAuthenticated()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Continue as Guest")
                }
            }
        }
    }
}
