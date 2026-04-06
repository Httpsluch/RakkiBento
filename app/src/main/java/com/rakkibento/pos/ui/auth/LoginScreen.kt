package com.rakkibento.pos.ui.auth

import android.app.Activity
import android.content.ContextWrapper
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakkibento.pos.ui.theme.*
import kotlinx.coroutines.delay



fun Context.getActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.getActivity()
    else -> null
}

@Composable 
fun LoginScreen(
    viewModel: LoginViewModel,
    onLoginSuccess: (String) -> Unit
) {
    val loginState by viewModel.loginState.collectAsState()

    LaunchedEffect(loginState) {
        if (loginState is LoginState.Success) {
            onLoginSuccess((loginState as LoginState.Success).userId)
            viewModel.resetState()
        } else if (loginState is LoginState.Error) {
            delay(3000) // show error for 3 seconds
            viewModel.resetState()
        }
    }

    LoginContent(
        loginState = loginState,
        onLoginClick = { username, password -> viewModel.login(username, password) },
    )
}

@Composable
fun LoginContent(
    loginState: LoginState,
    onLoginClick: (String, String) -> Unit,
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    // Colors based on the provided image
    val backgroundGradient = Brush.radialGradient(
        colors = listOf(
            Color(0xFFFF751F), // center
            Color(0xFFFFBD59), // middle
            Color(0xFFFFFFFF)  // outer
        ),
        radius = 1650f
    )
    val brandOrange = Color(0xFFFF751F)
    val brandRed = Color(0xFFE21A22)
    val textFieldBackground = Color(0xFFE9ECEF)
    val shadowColor = Color(0xFFFFBD59).copy(alpha = 0.6f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundGradient)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center

        ) {
            Card(
                modifier = Modifier
                    .widthIn(max = 400.dp)
                    .fillMaxWidth()
                    .padding(14.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 30.dp, vertical = 20.dp)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Welcome!",
                        color = brandOrange,
                        fontSize = 46.sp,
                        fontFamily = InterBold,
                        fontWeight = FontWeight.Black,
                        style = TextStyle(
                            shadow = Shadow(
                                color = shadowColor,
                                offset = Offset(4f, 2f),
                                blurRadius = 0f
                            )
                        )
                    )

                    Text(
                        text = "Log in to begin today's sales.",
                        color = Color.Black,
                        fontSize = 18.sp,
                        fontFamily = DMSansRegular,
                        fontWeight = FontWeight.Normal
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    TextField(
                        value = username,
                        onValueChange = { if (it.length <= 30) username = it.lowercase() },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Username", fontFamily = DMSansRegular) },
                        textStyle = LocalTextStyle.current.copy(fontFamily = DMSansRegular),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = textFieldBackground,
                            unfocusedContainerColor = textFieldBackground,
                            disabledContainerColor = textFieldBackground,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent,
                            focusedTextColor = Color.Black,
                            unfocusedTextColor = Color.Black,
                            disabledTextColor = Color.Black,
                            cursorColor = Color.Black,
                            errorCursorColor = Color.Red,
                            errorIndicatorColor = Color.Red,
                            errorLabelColor = Color.Red,
                            errorLeadingIconColor = Color.Red,
                            errorTrailingIconColor = Color.Red,
                            errorSupportingTextColor = Color.Red,
                            errorTextColor = Color.Red
                        ),
                        shape = RoundedCornerShape(8.dp),
                        singleLine = true,
                        enabled = loginState !is LoginState.Loading
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    TextField(
                        value = password,
                        onValueChange = { if (it.length <= 30) password = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Password", fontFamily = DMSansRegular) },
                        textStyle = LocalTextStyle.current.copy(fontFamily = DMSansRegular),
                        visualTransformation = PasswordVisualTransformation(),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = textFieldBackground,
                            unfocusedContainerColor = textFieldBackground,
                            disabledContainerColor = textFieldBackground,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent,
                            focusedTextColor = Color.Black,
                            unfocusedTextColor = Color.Black,
                            disabledTextColor = Color.Black,
                            cursorColor = Color.Black,
                            errorCursorColor = Color.Red,
                            errorIndicatorColor = Color.Red,
                            errorLabelColor = Color.Red,
                            errorLeadingIconColor = Color.Red,
                            errorTrailingIconColor = Color.Red,
                            errorSupportingTextColor = Color.Red,
                            errorTextColor = Color.Red
                        ),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        enabled = loginState !is LoginState.Loading
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = { onLoginClick(username, password) },
                        modifier = Modifier
                            .fillMaxWidth(0.7f)
                            .height(40.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = brandRed,
                            contentColor = Color.White,
                            disabledContainerColor = brandRed,
                            disabledContentColor = Color.White
                        ),
                        shape = RoundedCornerShape(20.dp),
                        enabled = loginState !is LoginState.Loading
                    ) {
                        if (loginState is LoginState.Loading) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = "LOG IN",
                                color = Color.White,
                                fontFamily = InterBold,
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    if (loginState is LoginState.Error) {
                        Text(
                            text = loginState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(bottom = 2.dp, top = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
