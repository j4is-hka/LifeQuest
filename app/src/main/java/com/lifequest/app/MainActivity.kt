package com.lifequest.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private val Ink = Color(0xFF211B35)
private val Purple = Color(0xFF7655D9)
private val Lilac = Color(0xFFEDE7FF)
private val Pink = Color(0xFFFFDCEB)
private val Paper = Color(0xFFF8F6FC)
private val Muted = Color(0xFF817A91)
private val Green = Color(0xFF4D9B7A)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { LifeQuestApp() }
    }
}

data class Quest(val title: String, val detail: String, val reward: Int, val done: Boolean = false)

@Composable
fun LifeQuestApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("lifequest_data", Context.MODE_PRIVATE) }
    var tab by remember { mutableIntStateOf(0) }
    var coins by remember { mutableIntStateOf(prefs.getInt("coins", 120)) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    val tasks = remember {
        val defaults = listOf(
            Quest("Повторить японские слова", "Японский · 15 минут", 15),
            Quest("Разобрать тему по математике", "Школа · 30 минут", 25),
            Quest("Поработать над Chaser", "Робототехника · 20 минут", 20)
        )
        val saved = prefs.getStringSet("completed_tasks", emptySet()) ?: emptySet()
        mutableStateListOf<Quest>().apply {
            defaults.forEachIndexed { index, task -> add(task.copy(done = saved.contains(index.toString()))) }
        }
    }
    Scaffold(
        containerColor = Paper,
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                val labels = listOf("Главная", "ИИ", "Мир", "Прогресс", "Профиль")
                val icons = listOf(Icons.Default.CalendarMonth, Icons.Default.AutoAwesome, Icons.Default.Cottage, Icons.Default.EmojiEvents, Icons.Default.Person)
                labels.forEachIndexed { i, label ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Icon(icons[i], null) },
                        label = { Text(label, fontSize = 10.sp) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Purple, indicatorColor = Lilac, selectedTextColor = Purple)
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                0 -> HomeScreen(selectedDate, { selectedDate = it }, tasks, coins) { q ->
                    val idx = tasks.indexOf(q)
                    if (idx != -1) {
                        val updated = q.copy(done = !q.done)
                        tasks[idx] = updated
                        coins = if (updated.done) coins + q.reward else (coins - q.reward).coerceAtLeast(0)
                        prefs.edit()
                            .putInt("coins", coins)
                            .putStringSet("completed_tasks", tasks.mapIndexedNotNull { i, task -> if (task.done) i.toString() else null }.toSet())
                            .apply()
                    }
                }
                1 -> ChatScreen()
                2 -> WorldScreen(coins)
                3 -> ProgressScreen(tasks, coins)
                else -> ProfileScreen()
            }
        }
    }
}

@Composable
fun Header(title: String, subtitle: String? = null) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) {
        Text(title, fontSize = 27.sp, fontWeight = FontWeight.Bold, color = Ink)
        if (subtitle != null) Text(subtitle, color = Muted, fontSize = 13.sp)
    }
}

@Composable
fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 7.dp)
        .clip(RoundedCornerShape(22.dp)).background(Color.White).padding(16.dp), content = content)
}

@Composable
fun HomeScreen(date: LocalDate, onDate: (LocalDate) -> Unit, tasks: List<Quest>, coins: Int, onToggle: (Quest) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("LifeQuest", color = Purple, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Твой день под контролем", color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            Surface(color = Lilac, shape = RoundedCornerShape(16.dp)) {
                Text("✦ $coins", Modifier.padding(horizontal = 13.dp, vertical = 9.dp), color = Purple, fontWeight = FontWeight.Bold)
            }
        }
        Panel {
            Text(date.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale("ru")).replaceFirstChar { it.uppercase() } + " ${date.year}", color = Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                (-3..3).forEach { offset ->
                    val d = date.plusDays(offset.toLong())
                    val chosen = d == date
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clip(RoundedCornerShape(14.dp))
                        .background(if (chosen) Purple else Color.Transparent).clickable { onDate(d) }.padding(horizontal = 9.dp, vertical = 8.dp)) {
                        Text(d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale("ru")).take(2), color = if (chosen) Color.White else Muted, fontSize = 11.sp)
                        Text("${d.dayOfMonth}", color = if (chosen) Color.White else Ink, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Panel {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Задачи на день", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("${tasks.count { it.done }}/${tasks.size}", color = Purple, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            tasks.forEach { q ->
                Row(Modifier.fillMaxWidth().clickable { onToggle(q) }.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(25.dp).clip(CircleShape).background(if (q.done) Green else Lilac), contentAlignment = Alignment.Center) {
                        if (q.done) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(17.dp))
                    }
                    Column(Modifier.weight(1f).padding(start = 11.dp)) {
                        Text(q.title, color = if (q.done) Muted else Ink, fontWeight = FontWeight.SemiBold)
                        Text(q.detail, color = Muted, fontSize = 12.sp)
                    }
                    Text("+${q.reward}", color = Purple, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                HorizontalDivider(color = Paper)
            }
            Text("Нажми на задачу, чтобы отметить выполнение и получить монеты.", color = Muted, fontSize = 11.sp)
        }
        Panel {
            Text("Твой фокус", fontWeight = FontWeight.Bold, color = Ink, fontSize = 17.sp)
            Text("Пока расписание заполняется вручную. Позже его сможет составлять ИИ-агент.", color = Muted, fontSize = 13.sp)
        }
    }
}

data class ChatLine(val text: String, val user: Boolean)

@Composable
fun ChatScreen() {
    val messages = remember { mutableStateListOf(ChatLine("Привет! Я буду твоим ИИ-наставником. Пока я здесь как макет чата: подключение настоящей модели добавим позже.", false)) }
    var input by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        Header("ИИ-наставник", "Твой личный помощник · пока без подключения модели")
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(messages) { msg ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (msg.user) Arrangement.End else Arrangement.Start) {
                    Surface(color = if (msg.user) Lilac else Color.White, shape = RoundedCornerShape(18.dp)) {
                        Text(msg.text, Modifier.widthIn(max = 290.dp).padding(14.dp), color = Ink, fontSize = 14.sp)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(Color.White).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(Paper).padding(horizontal = 15.dp, vertical = 13.dp)) {
                if (input.isEmpty()) Text("Напиши сообщение...", color = Muted)
                BasicTextField(input, { input = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, textStyle = androidx.compose.ui.text.TextStyle(color = Ink, fontSize = 14.sp))
            }
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = { if (input.isNotBlank()) { messages.add(ChatLine(input.trim(), true)); messages.add(ChatLine("Сообщение сохранено в макете. Когда подключим ИИ, здесь появятся настоящие ответы.", false)); input = "" } }) {
                Icon(Icons.Default.Send, null, tint = Purple)
            }
        }
    }
}

@Composable
fun WorldScreen(coins: Int) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header("Мой мир", "Персонаж и уютное пространство")
        Panel {
            Box(Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFFE9E0FF)), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("☁️     ✨      ☁️", fontSize = 22.sp)
                    Text("🧑🏻‍🎤", fontSize = 76.sp)
                    Text("Комната Ульяны", color = Ink, fontWeight = FontWeight.Bold)
                    Text("Твой персонаж · уровень 1", color = Muted, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Монеты: $coins ✦", color = Purple, fontWeight = FontWeight.Bold)
                Text("Магазин скоро", color = Muted, fontSize = 12.sp)
            }
        }
        Panel {
            Text("Комната", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
            Text("Позже здесь появятся мебель, одежда, питомцы и настройка внешности в стиле Gacha Life.", color = Muted, fontSize = 13.sp)
        }
    }
}

@Composable
fun ProgressScreen(tasks: List<Quest>, coins: Int) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header("Прогресс", "Маленькие шаги складываются в результат")
        Panel {
            Text("✦ $coins", color = Purple, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Текущий баланс монет", color = Muted)
        }
        Panel {
            Text("Сегодня", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            val done = tasks.count { it.done }
            LinearProgressIndicator(progress = { if (tasks.isEmpty()) 0f else done.toFloat() / tasks.size }, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), color = Purple, trackColor = Lilac)
            Text("Выполнено $done из ${tasks.size} задач", color = Muted)
        }
        Panel {
            Text("Достижения", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("🏅 Первые шаги — появится после выполнения первой задачи", color = Muted, fontSize = 13.sp)
        }
    }
}

@Composable
fun ProfileScreen() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header("Профиль", "Настройки LifeQuest")
        Panel {
            Text("Ульяна", color = Ink, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Text("Уровень 1 · Начинающий исследователь", color = Muted)
        }
        Panel {
            Text("Подключения", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            SettingRow("Дневник.ру", "Не подключён")
            SettingRow("УМСКУЛ", "Не подключён")
            SettingRow("Локальный ИИ на ноутбуке", "Не подключён")
        }
        Panel {
            Text("О приложении", fontWeight = FontWeight.Bold)
            Text("LifeQuest 0.1 · ранний прототип. Отметки задач и баланс монет сохраняются на устройстве.", color = Muted, fontSize = 13.sp)
        }
    }
}

@Composable
fun SettingRow(name: String, status: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(name, color = Ink)
        Text(status, color = Muted, fontSize = 12.sp)
    }
    HorizontalDivider(color = Paper)
}
