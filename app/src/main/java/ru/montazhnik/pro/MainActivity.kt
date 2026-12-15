package ru.montazhnik.pro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Bg = Color(0xFF0B1220)
private val Panel = Color(0xFF172338)
private val Accent = Color(0xFF2998FF)
private val Muted = Color(0xFF9EADC2)
private val Green = Color(0xFF35D47A)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ProApp() }
    }
}

data class Port(val number: Int, val status: String, val mac: String, val length: String, val last: String)

@Composable
fun ProApp() {
    var tab by remember { mutableStateOf("ЕПД") }
    var selectedPort by remember { mutableIntStateOf(15) }
    var showNotice by remember { mutableStateOf(false) }
    val ports = remember {
        listOf(
            Port(14, "Данные не получены", "—", "—", "—"),
            Port(15, "Данные не получены", "—", "—", "—"),
            Port(16, "Данные не получены", "—", "—", "—"),
            Port(17, "Данные не получены", "—", "—", "—")
        )
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Accent, background = Bg, surface = Panel,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(
            containerColor = Bg,
            bottomBar = {
                NavigationBar(containerColor = Panel, contentColor = Color.White) {
                    listOf("Главная", "Заказы", "ЕПД", "Wi‑Fi", "Ещё").forEach { name ->
                        NavigationBarItem(
                            selected = tab == name,
                            onClick = { tab = name },
                            icon = {
                                Icon(
                                    when (name) {
                                        "Главная" -> Icons.Default.Home
                                        "Заказы" -> Icons.Default.Assignment
                                        "ЕПД" -> Icons.Default.SettingsEthernet
                                        "Wi‑Fi" -> Icons.Default.Wifi
                                        else -> Icons.Default.Menu
                                    }, contentDescription = name
                                )
                            },
                            label = { Text(name) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Accent, selectedTextColor = Accent,
                                indicatorColor = Accent.copy(alpha = .16f),
                                unselectedIconColor = Muted, unselectedTextColor = Muted
                            )
                        )
                    }
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(color = Accent, shape = RoundedCornerShape(16.dp)) {
                        Icon(Icons.Default.Build, null, Modifier.padding(12.dp), tint = Color.White)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Мобильный монтажник PRO", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text("Прототип • версия 0.1", color = Muted, fontSize = 12.sp)
                    }
                    Icon(Icons.Default.DarkMode, null, tint = Accent)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    listOf("Заказы", "Измерен.", "ЕПД", "Wi‑Fi", "Журнал").forEach {
                        Text(it, color = if ((tab == "ЕПД" && it == "ЕПД") || tab == it) Accent else Muted,
                            modifier = Modifier.clickable { tab = if (it == "Измерен.") "Ещё" else it }
                                .padding(vertical = 10.dp), fontWeight = FontWeight.SemiBold)
                    }
                }
                if (tab == "ЕПД") {
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Text("ЕПД — расширенная диагностика", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Text("Рабочее место монтажника", color = Muted)
                        }
                        item {
                            ProCard {
                                Text("Коммутатор", color = Muted)
                                Text("Модель и адрес появятся после подключения источника данных", fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(6.dp))
                                Text("Поддерживаемые семейства:", color = Muted, fontSize = 12.sp)
                                Text("Huawei S2326/S2328 • Eltex MES2428\nQTECH 2850/4610/2800 • SNR 2982", fontSize = 13.sp)
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MetricCard("Длина кабеля", "—", "Нет измерения", Modifier.weight(1f))
                                MetricCard("Скорость", "—", "Нет данных", Modifier.weight(1f))
                                MetricCard("Последняя активность", "—", "Нет данных", Modifier.weight(1f))
                            }
                        }
                        item {
                            ProCard {
                                Text("Физическая диагностика порта", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                Text("Выберите порт для просмотра доступных проверок.", color = Muted, fontSize = 13.sp)
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = selectedPort.toString(),
                                    onValueChange = { it.toIntOrNull()?.let { n -> selectedPort = n } },
                                    label = { Text("Номер порта") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Accent, unfocusedBorderColor = Muted,
                                        focusedLabelColor = Accent, cursorColor = Accent
                                    )
                                )
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = { showNotice = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Icon(Icons.Default.Cable, null); Spacer(Modifier.width(8.dp)); Text("Запустить кабельный тест") }
                                OutlinedButton(
                                    onClick = { showNotice = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Обновить диагностику") }
                            }
                        }
                        item {
                            Text("Порты коммутатора", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("Текущие значения не загружены — подключение ещё не настроено.", color = Muted, fontSize = 12.sp)
                        }
                        items(ports) { p ->
                            ProCard {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Порт ${p.number}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Text("Нет данных", color = Muted, fontSize = 12.sp)
                                }
                                Text("MAC: ${p.mac}    Кабель: ${p.length}", color = Muted, fontSize = 12.sp)
                                Text("Последняя активность: ${p.last}", color = Muted, fontSize = 12.sp)
                            }
                        }
                        item {
                            ProCard {
                                Text("Важно", color = Accent, fontWeight = FontWeight.Bold)
                                Text("Приложение пока показывает только интерфейс прототипа. Для реального TDR/VCT, состояния Link и истории портов нужен доступный источник данных коммутатора или серверный API. Фиктивные результаты не подставляются.", color = Muted, fontSize = 13.sp)
                            }
                        }
                    }
                } else {
                    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(tab, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        ProCard { Text("Раздел подготовлен для следующего этапа разработки.", color = Muted) }
                    }
                }
            }
        }
        if (showNotice) {
            AlertDialog(
                onDismissRequest = { showNotice = false },
                confirmButton = { TextButton(onClick = { showNotice = false }) { Text("Понятно") } },
                title = { Text("Источник данных не подключён") },
                text = { Text("Реальный кабельный тест нельзя выполнить только интерфейсом приложения. Сначала нужно реализовать безопасное подключение к серверу ЕПД или коммутатору.") },
                containerColor = Panel,
                titleContentColor = Color.White,
                textContentColor = Muted
            )
        }
    }
}

@Composable
fun ProCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Panel),
        content = { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content) }
    )
}

@Composable
fun MetricCard(title: String, value: String, foot: String, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = Muted, fontSize = 11.sp)
            Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(foot, color = Muted, fontSize = 10.sp)
        }
    }
}
