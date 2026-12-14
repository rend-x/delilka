package com.example.delilka.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.delilka.component.AppBrandHeader
import com.example.delilka.component.LabeledTextField
import com.example.delilka.component.SimpleBlueButton

@Composable
fun RegistrationScreen(
    authError: String? = null,
    isLoading: Boolean = false,
    onRegisterClick: (name: String, phone: String, password: String) -> Unit = { _, _, _ -> },
    onLoginNavigateClick: () -> Unit = {}
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    RegistrationContent(
        name = name,
        onNameChange = { name = it },
        phone = phone,
        onPhoneChange = { phone = it },
        password = password,
        onPasswordChange = { password = it },
        authError = authError,
        isLoading = isLoading,
        onRegisterClick = {
            if (!isLoading) onRegisterClick(name.trim(), phone.trim(), password)
        },
        onLoginNavigateClick = {
            if (!isLoading) onLoginNavigateClick()
        }
    )
}

@Composable
private fun RegistrationContent(
    name: String,
    onNameChange: (String) -> Unit,
    phone: String,
    onPhoneChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    authError: String?,
    isLoading: Boolean,
    onRegisterClick: () -> Unit,
    onLoginNavigateClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(48.dp))

        AppBrandHeader()

        Spacer(modifier = Modifier.height(36.dp))

        LabeledTextField(
            label = "Имя",
            value = name,
            onValueChange = onNameChange,
            placeholder = "Как вас зовут?",
            keyboardType = KeyboardType.Text
        )

        Spacer(modifier = Modifier.height(16.dp))

        LabeledTextField(
            label = "Телефон",
            value = phone,
            onValueChange = onPhoneChange,
            placeholder = "+7 900 000-00-00",
            keyboardType = KeyboardType.Phone
        )

        Spacer(modifier = Modifier.height(16.dp))

        LabeledTextField(
            label = "Пароль",
            value = password,
            onValueChange = onPasswordChange,
            placeholder = "Придумайте пароль",
            keyboardType = KeyboardType.Password,
            isPassword = true
        )

        if (authError != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = authError,
                color = Color(0xFFEF4444),
                fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        SimpleBlueButton(
            text = if (isLoading) "Создаём аккаунт..." else "Зарегистрироваться",
            onClick = onRegisterClick
        )

        Spacer(modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Уже есть аккаунт? ",
                fontSize = 14.sp,
                color = Color(0xFF8A9099)
            )
            Text(
                text = "Войти",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF6B7280),
                modifier = Modifier.clickable(onClick = onLoginNavigateClick)
            )
        }
    }
}

@Preview(
    showBackground = true,
    showSystemUi = true,
    device = "spec:width=375dp,height=812dp,dpi=440"
)
@Composable
private fun RegistrationScreenPreview() {
    RegistrationScreen()
}