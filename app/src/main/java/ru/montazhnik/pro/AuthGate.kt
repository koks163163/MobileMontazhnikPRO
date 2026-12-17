package ru.montazhnik.pro

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

private val macroRegions = listOf(
    "Центр",
    "Северо - запад",
    "Волга",
    "Юг",
    "Урал",
    "Сибирь",
    "Дальний восток"
)

@Composable
fun AuthGate() {
    var sessionToken by remember { mutableStateOf<String?>(null) }

    if (sessionToken == null) {
        LoginScreen(onAuthenticated = { sessionToken = it })
    } else {
        SignedInNotice()
    }
}

@Composable
private fun SignedInNotice() {
    MaterialTheme(colorScheme = androidx.compose.material3.darkColorScheme()) {
        Surface(modifier = Modifier.fillMaxSize(), color = androidx.compose.ui.graphics.Color(0xFF0B1220)) {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Вход подтверждён", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(12.dp))
                Text("Подключение интерфейса ЕПД и загрузка рабочих данных — следующий этап. Пока реальные данные диагностики не отображаются.")
            }
        }
    }
}

@Composable
private fun LoginScreen(onAuthenticated: (String) -> Unit) {
    var login by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var selectedRegion by remember { mutableStateOf("Волга") }
    var regionMenuExpanded by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    MaterialTheme(colorScheme = androidx.compose.material3.darkColorScheme()) {
        Surface(modifier = Modifier.fillMaxSize(), color = androidx.compose.ui.graphics.Color(0xFF0B1220)) {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Мобильный монтажник PRO", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(8.dp))
                Text("Вход в рабочую учётную запись", color = androidx.compose.ui.graphics.Color(0xFF9EADC2))
                Spacer(Modifier.height(24.dp))
                OutlinedTextField(
                    value = login,
                    onValueChange = { login = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Логин") },
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Text)
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Пароль") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                Spacer(Modifier.height(12.dp))
                androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = selectedRegion,
                        onValueChange = {},
                        modifier = Modifier.fillMaxWidth().clickable { regionMenuExpanded = true },
                        label = { Text("Макрорегион") },
                        readOnly = true,
                        singleLine = true,
                        trailingIcon = { Text("⌄") }
                    )
                    DropdownMenu(
                        expanded = regionMenuExpanded,
                        onDismissRequest = { regionMenuExpanded = false },
                        modifier = Modifier.fillMaxWidth(0.86f)
                    ) {
                        macroRegions.forEach { region ->
                            DropdownMenuItem(
                                text = { Text(region) },
                                onClick = {
                                    selectedRegion = region
                                    regionMenuExpanded = false
                                    error = null
                                }
                            )
                        }
                    }
                }
                if (error != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(error!!, color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = {
                        if (login.isBlank() || password.isBlank()) {
                            error = "Введите логин и пароль."
                        } else {
                            loading = true
                            error = null
                            val enteredLogin = login.trim()
                            val enteredPassword = password
                            Thread {
                                // Region selection is displayed, but its API identifier/parameter
                                // must be confirmed from the original client before sending credentials.
                                val result = ApiAuth.login(enteredLogin, enteredPassword)
                                mainHandler.post {
                                    loading = false
                                    result.token?.let(onAuthenticated)
                                    if (result.token == null) error = result.message
                                }
                            }.start()
                        }
                    },
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (loading) CircularProgressIndicator()
                    else Text("Войти")
                }
                TextButton(onClick = { password = ""; error = null }, enabled = !loading) {
                    Text("Забыл пароль")
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Пароль не сохраняется. Передача данных выполняется по HTTPS.",
                    color = androidx.compose.ui.graphics.Color(0xFF9EADC2),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
