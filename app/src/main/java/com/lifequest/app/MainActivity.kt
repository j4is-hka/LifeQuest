package com.lifequest.app

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

// ---------------- Цвета и темы ----------------

data class AppPalette(
    val bg: Color,
    val surface: Color,
    val surfaceSoft: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val accentSoft: Color,
    val green: Color,
    val danger: Color,
    val divider: Color,
    val isDark: Boolean
)

private val LightPalette = AppPalette(
    bg = Color(0xFFF6F4FB),
    surface = Color(0xFFFFFFFF),
    surfaceSoft = Color(0xFFEDE7FF),
    ink = Color(0xFF211B35),
    muted = Color(0xFF79728C),
    accent = Color(0xFF7655D9),
    accentSoft = Color(0xFFE7DEFF),
    green = Color(0xFF3E946F),
    danger = Color(0xFFD6455D),
    divider = Color(0xFFECE8F4),
    isDark = false
)

private val DarkPalette = AppPalette(
    bg = Color(0xFF13101D),
    surface = Color(0xFF1D192B),
    surfaceSoft = Color(0xFF2A2242),
    ink = Color(0xFFF2EEFA),
    muted = Color(0xFFA29AB7),
    accent = Color(0xFF9E84F5),
    accentSoft = Color(0xFF302652),
    green = Color(0xFF5DC194),
    danger = Color(0xFFFF6B82),
    divider = Color(0xFF2B253E),
    isDark = true
)

private val LocalAppPalette = staticCompositionLocalOf { LightPalette }

// ---------------- Константы задач ----------------

private val TaskCategories = listOf("Учёба", "Языки", "Проект", "Спорт", "Быт", "Отдых")

private val TaskColorOptions = listOf(
    0xFF7655D9L, // Фиолетовый
    0xFF2FA48FL, // Бирюзовый
    0xFFE06D7EL, // Коралловый
    0xFFD9943AL, // Янтарный
    0xFF4A86D9L, // Синий
    0xFF6B9E5CL  // Шалфей
)

private val TaskDurations = listOf(5, 10, 15, 20, 25, 30, 45, 60)

private val TaskRewards = listOf(5, 10, 15, 20, 25, 35, 50)

data class FocusPreset(val minutes: Int, val bonusCoins: Int, val bonusXp: Int)

private val FocusPresets = listOf(
    FocusPreset(15, 10, 15),
    FocusPreset(25, 18, 25),
    FocusPreset(45, 35, 45)
)

// ---------------- Константы профиля ----------------

data class BannerPreset(
    val id: String,
    val name: String,
    val start: Color,
    val end: Color,
    val isNight: Boolean = false,
    val hasClouds: Boolean = false
)

private val BannerPresets = listOf(
    BannerPreset("lavender_sunset", "Лаванда", Color(0xFF7F5AF0), Color(0xFFE5A9F2), hasClouds = true),
    BannerPreset("night_sky", "Ночное небо", Color(0xFF16132B), Color(0xFF3E316A), isNight = true),
    BannerPreset("peach_dream", "Персик", Color(0xFFFFB28B), Color(0xFFFFDCE5), hasClouds = true),
    BannerPreset("mint_breeze", "Мята", Color(0xFF5DC19E), Color(0xFFCFF6E8), hasClouds = true),
    BannerPreset("rose_dawn", "Рассвет", Color(0xFFDC6E9A), Color(0xFF8E72E3)),
    BannerPreset("graphite", "Графит", Color(0xFF282436), Color(0xFF524A6B))
)

data class StatusOption(val id: String, val emoji: String, val label: String)

private val StatusOptions = listOf(
    StatusOption("focus", "🎯", "В фокусе"),
    StatusOption("study", "📚", "Учусь"),
    StatusOption("chill", "☕", "Чиллю"),
    StatusOption("dnd", "🌙", "Не беспокоить"),
    StatusOption("spark", "✨", "Вдохновение")
)

data class AvatarShapeOption(val id: String, val label: String)

private val AvatarShapes = listOf(
    AvatarShapeOption("circle", "Круг"),
    AvatarShapeOption("squircle", "Квадрат"),
    AvatarShapeOption("arch", "Арка")
)

data class AvatarFrameOption(val id: String, val label: String)

private val AvatarFrames = listOf(
    AvatarFrameOption("none", "Обычная"),
    AvatarFrameOption("solid", "Обводка"),
    AvatarFrameOption("neon", "Неон"),
    AvatarFrameOption("stars", "Звёзды"),
    AvatarFrameOption("petals", "Лепестки")
)

data class TitleOption(val id: String, val label: String, val condition: String)

private val TitleOptions = listOf(
    TitleOption("novice", "Новичок", "Доступен сразу"),
    TitleOption("night_explorer", "Ночной исследователь", "Доступен сразу"),
    TitleOption("dreamer", "Мечтатель", "Доступен сразу"),
    TitleOption("collector", "Коллекционер", "8+ вещей в комнате"),
    TitleOption("streak_keeper", "Хранитель серии", "Серия 3 дня подряд"),
    TitleOption("focus_master", "Мастер фокуса", "1 фокус-сессия")
)

data class BadgeItem(
    val id: String,
    val emoji: String,
    val title: String,
    val description: String,
    val unlocked: Boolean
)

data class LevelInfo(
    val level: Int,
    val xpInLevel: Int,
    val xpForNext: Int,
    val progress: Float
)

private fun calculateLevelInfo(totalXp: Int): LevelInfo {
    var remaining = totalXp.coerceAtLeast(0)
    var level = 1
    var needed = 100
    while (remaining >= needed) {
        remaining -= needed
        level++
        needed = 100 + (level - 1) * 50
    }
    return LevelInfo(
        level = level,
        xpInLevel = remaining,
        xpForNext = needed,
        progress = (remaining.toFloat() / needed.toFloat()).coerceIn(0f, 1f)
    )
}

private fun avatarShapeForId(id: String): Shape = when (id) {
    "squircle" -> RoundedCornerShape(24.dp)
    "arch" -> RoundedCornerShape(
        topStartPercent = 50,
        topEndPercent = 50,
        bottomStartPercent = 14,
        bottomEndPercent = 14
    )
    else -> CircleShape
}

// ---------------- Модели данных ----------------

data class TaskItem(
    val id: String,
    val title: String,
    val category: String,
    val colorHex: Long,
    val durationMin: Int,
    val reward: Int,
    val repeatType: String, // "once", "daily", "weekdays"
    val dateIso: String,    // для once — точная дата; для repeat — дата старта
    val completedDates: Set<String> = emptySet()
)

data class ChatLine(val text: String, val user: Boolean)

data class RoomItem(
    val id: String,
    val type: String, // "emoji" или "image"
    val value: String, // символ эмодзи или имя PNG-файла в filesDir/room_items
    val label: String,
    val xFraction: Float,
    val yFraction: Float,
    val scale: Float = 1f,
    val flipped: Boolean = false,
    val zIndex: Int = 0,
    val frameStyle: Int = 0 // 0 = без рамки, 1 = постер/рамка, 2 = круг (для картинок)
)

data class RoomWallpaper(
    val id: String,
    val name: String,
    val wallTop: Color,
    val wallBottom: Color,
    val floorTop: Color,
    val floorBottom: Color,
    val baseboard: Color,
    val rugOuter: Color,
    val rugInner: Color,
    val windowFrame: Color,
    val windowSky: Color,
    val isNight: Boolean
)

private val RoomWallpapers = listOf(
    RoomWallpaper(
        id = "lavender",
        name = "Лаванда",
        wallTop = Color(0xFFE6DCFF),
        wallBottom = Color(0xFFF5F0FF),
        floorTop = Color(0xFFCBB49D),
        floorBottom = Color(0xFFAE9379),
        baseboard = Color(0xFFFFFFFF),
        rugOuter = Color(0xFFD2C1FA),
        rugInner = Color(0xFFE8DFFE),
        windowFrame = Color(0xFFFFFFFF),
        windowSky = Color(0xFFC6E5FF),
        isNight = false
    ),
    RoomWallpaper(
        id = "cream",
        name = "Тёплый крем",
        wallTop = Color(0xFFF7EADA),
        wallBottom = Color(0xFFFFF8EF),
        floorTop = Color(0xFFCBA680),
        floorBottom = Color(0xFFAE8862),
        baseboard = Color(0xFFFFFAF4),
        rugOuter = Color(0xFFE8D0B5),
        rugInner = Color(0xFFF7EADB),
        windowFrame = Color(0xFFFFFCF7),
        windowSky = Color(0xFFC9E7FA),
        isNight = false
    ),
    RoomWallpaper(
        id = "mint",
        name = "Мятный сад",
        wallTop = Color(0xFFD5F0E4),
        wallBottom = Color(0xFFECF9F2),
        floorTop = Color(0xFFBFA188),
        floorBottom = Color(0xFF9F826A),
        baseboard = Color(0xFFFFFFFF),
        rugOuter = Color(0xFFAFE0CC),
        rugInner = Color(0xFFD7F2E7),
        windowFrame = Color(0xFFFFFFFF),
        windowSky = Color(0xFFC0ECFF),
        isNight = false
    ),
    RoomWallpaper(
        id = "night",
        name = "Ночной уют",
        wallTop = Color(0xFF211C33),
        wallBottom = Color(0xFF332A52),
        floorTop = Color(0xFF473830),
        floorBottom = Color(0xFF322722),
        baseboard = Color(0xFF564B73),
        rugOuter = Color(0xFF55427E),
        rugInner = Color(0xFF6B5698),
        windowFrame = Color(0xFF4D4369),
        windowSky = Color(0xFF101326),
        isNight = true
    )
)

data class CatalogProp(val emoji: String, val label: String, val category: String)

private val RoomCatalog = listOf(
    CatalogProp("🛏️", "Кровать", "Мебель"),
    CatalogProp("🛋️", "Диван", "Мебель"),
    CatalogProp("🪑", "Кресло", "Мебель"),
    CatalogProp("🪞", "Зеркало", "Мебель"),
    CatalogProp("🚪", "Дверь", "Мебель"),
    CatalogProp("🛁", "Ванна", "Мебель"),
    CatalogProp("🕰️", "Часы", "Мебель"),
    CatalogProp("📦", "Коробка", "Мебель"),
    CatalogProp("🪴", "Растение", "Декор"),
    CatalogProp("🌵", "Кактус", "Декор"),
    CatalogProp("🌸", "Цветы", "Декор"),
    CatalogProp("🕯️", "Свеча", "Декор"),
    CatalogProp("🖼️", "Картина", "Декор"),
    CatalogProp("🎀", "Бант", "Декор"),
    CatalogProp("✨", "Гирлянда", "Декор"),
    CatalogProp("🧸", "Мишка", "Декор"),
    CatalogProp("🎈", "Шарик", "Декор"),
    CatalogProp("🌙", "Ночник", "Декор"),
    CatalogProp("💻", "Ноутбук", "Хобби"),
    CatalogProp("🎧", "Наушники", "Хобби"),
    CatalogProp("📚", "Книги", "Хобби"),
    CatalogProp("🎸", "Гитара", "Хобби"),
    CatalogProp("🎨", "Палитра", "Хобби"),
    CatalogProp("📷", "Камера", "Хобби"),
    CatalogProp("🚗", "Машинка", "Хобби"),
    CatalogProp("🤖", "Робот", "Хобби"),
    CatalogProp("🎮", "Геймпад", "Хобби"),
    CatalogProp("📝", "Блокнот", "Хобби"),
    CatalogProp("☕", "Кофе", "Еда"),
    CatalogProp("🍵", "Чай", "Еда"),
    CatalogProp("🍰", "Торт", "Еда"),
    CatalogProp("🍕", "Пицца", "Еда"),
    CatalogProp("🍜", "Рамен", "Еда"),
    CatalogProp("🐈", "Кот", "Еда"),
    CatalogProp("🐕", "Пёс", "Еда"),
    CatalogProp("🐇", "Зайка", "Еда"),
    CatalogProp("🐟", "Рыбка", "Еда")
)

private fun defaultRoomItems(): List<RoomItem> = listOf(
    RoomItem("def_bed", "emoji", "🛏️", "Кровать", 0.25f, 0.72f, scale = 1.75f, zIndex = 1),
    RoomItem("def_plant", "emoji", "🪴", "Растение", 0.80f, 0.60f, scale = 1.25f, zIndex = 2),
    RoomItem("def_chair", "emoji", "🪑", "Кресло", 0.73f, 0.77f, scale = 1.3f, zIndex = 3),
    RoomItem("def_bear", "emoji", "🧸", "Мишка", 0.29f, 0.66f, scale = 0.88f, zIndex = 4),
    RoomItem("def_books", "emoji", "📚", "Книги", 0.54f, 0.79f, scale = 0.98f, zIndex = 5),
    RoomItem("def_cat", "emoji", "🐈", "Кот", 0.46f, 0.85f, scale = 0.98f, zIndex = 6)
)

private fun defaultTasks(today: LocalDate = LocalDate.now()): List<TaskItem> {
    val iso = today.toString()
    return listOf(
        TaskItem("def_jp", "Повторить японские слова", "Языки", 0xFF2FA48FL, 15, 15, "daily", iso),
        TaskItem("def_math", "Разобрать тему по математике", "Учёба", 0xFF7655D9L, 30, 25, "weekdays", iso),
        TaskItem("def_chaser", "Поработать над Chaser", "Проект", 0xFFE06D7EL, 20, 20, "daily", iso)
    )
}

private fun roomItemBaseDp(item: RoomItem): Float =
    if (item.type == "image") 104f * item.scale else 62f * item.scale

// ---------------- Логика задач и серии ----------------

private fun isTaskVisibleOnDate(task: TaskItem, date: LocalDate): Boolean {
    val dateStr = date.toString()
    if (dateStr in task.completedDates) return true
    val anchor = runCatching { LocalDate.parse(task.dateIso) }.getOrNull() ?: date
    return when (task.repeatType) {
        "daily" -> !date.isBefore(anchor)
        "weekdays" -> !date.isBefore(anchor) && date.dayOfWeek.value in 1..5
        else -> task.dateIso == dateStr
    }
}

private fun repeatShortLabel(repeatType: String): String = when (repeatType) {
    "daily" -> "Каждый день"
    "weekdays" -> "Пн–Пт"
    else -> "Разово"
}

private fun formatReadableDate(date: LocalDate): String {
    val monthName = date.month.getDisplayName(TextStyle.FULL, Locale("ru"))
    return "${date.dayOfMonth} $monthName ${date.year}"
}

private fun calculateStreak(tasks: List<TaskItem>, today: LocalDate = LocalDate.now()): Int {
    val doneDates = mutableSetOf<LocalDate>()
    tasks.forEach { task ->
        task.completedDates.forEach { ds ->
            runCatching { LocalDate.parse(ds) }.getOrNull()?.let { doneDates.add(it) }
        }
    }
    if (doneDates.isEmpty()) return 0
    var cursor = if (today in doneDates) today else today.minusDays(1)
    if (cursor !in doneDates) return 0
    var streak = 0
    while (cursor in doneDates) {
        streak++
        cursor = cursor.minusDays(1)
    }
    return streak
}

private fun computeBadges(
    totalCompleted: Int,
    streak: Int,
    roomCount: Int,
    hasGalleryItem: Boolean,
    focusSessions: Int,
    hasCustomTask: Boolean
): List<BadgeItem> = listOf(
    BadgeItem("first_task", "🏅", "Первые шаги", "Выполни первую задачу", totalCompleted >= 1),
    BadgeItem("five_tasks", "🔥", "Разогрев", "Закрой 5 задач", totalCompleted >= 5),
    BadgeItem("streak_3", "⚡", "В ритме", "Серия 3 дня подряд", streak >= 3),
    BadgeItem("streak_7", "👑", "Хранитель серии", "Серия 7 дней подряд", streak >= 7),
    BadgeItem("collector", "🛋️", "Коллекционер", "8+ вещей в комнате", roomCount >= 8),
    BadgeItem("gallery_item", "🖼️", "Дизайнер", "Добавь вещь из галереи", hasGalleryItem),
    BadgeItem("focus_hero", "⏱️", "В потоке", "Заверши таймер фокуса", focusSessions >= 1),
    BadgeItem("custom_task", "✍️", "Свои правила", "Создай свою задачу", hasCustomTask)
)

private fun isTitleUnlocked(
    id: String,
    roomCount: Int,
    streak: Int,
    focusSessions: Int
): Boolean = when (id) {
    "collector" -> roomCount >= 8
    "streak_keeper" -> streak >= 3
    "focus_master" -> focusSessions >= 1
    else -> true
}

// ---------------- Сохранение данных ----------------

private fun saveTasks(prefs: SharedPreferences, tasks: List<TaskItem>) {
    val arr = JSONArray()
    tasks.forEach { t ->
        val obj = JSONObject()
        obj.put("id", t.id)
        obj.put("title", t.title)
        obj.put("category", t.category)
        obj.put("color", t.colorHex)
        obj.put("duration", t.durationMin)
        obj.put("reward", t.reward)
        obj.put("repeat", t.repeatType)
        obj.put("date", t.dateIso)
        val doneArr = JSONArray()
        t.completedDates.forEach { doneArr.put(it) }
        obj.put("doneDates", doneArr)
        arr.put(obj)
    }
    prefs.edit().putString("tasks_json", arr.toString()).apply()
}

private fun loadTasks(prefs: SharedPreferences): List<TaskItem> {
    val raw = prefs.getString("tasks_json", null)
    if (raw == null) {
        // Мягкая миграция отметок из LifeQuest 0.2
        val defaults = defaultTasks()
        val legacyDone = prefs.getStringSet("completed_tasks", emptySet()) ?: emptySet()
        val todayStr = LocalDate.now().toString()
        val migrated = defaults.mapIndexed { idx, task ->
            if (legacyDone.contains(idx.toString())) task.copy(completedDates = setOf(todayStr)) else task
        }
        saveTasks(prefs, migrated)
        return migrated
    }
    return try {
        val arr = JSONArray(raw)
        val result = mutableListOf<TaskItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val doneSet = mutableSetOf<String>()
            val doneArr = obj.optJSONArray("doneDates")
            if (doneArr != null) {
                for (j in 0 until doneArr.length()) {
                    val s = doneArr.optString(j)
                    if (s.isNotBlank()) doneSet.add(s)
                }
            }
            result.add(
                TaskItem(
                    id = obj.getString("id"),
                    title = obj.getString("title"),
                    category = obj.optString("category", "Учёба"),
                    colorHex = obj.optLong("color", TaskColorOptions.first()),
                    durationMin = obj.optInt("duration", 15).coerceIn(5, 180),
                    reward = obj.optInt("reward", 15).coerceIn(5, 200),
                    repeatType = obj.optString("repeat", "once"),
                    dateIso = obj.optString("date", LocalDate.now().toString()),
                    completedDates = doneSet
                )
            )
        }
        result
    } catch (_: Exception) {
        defaultTasks()
    }
}

private fun savePinnedBadges(prefs: SharedPreferences, ids: List<String>) {
    val arr = JSONArray()
    ids.take(4).forEach { arr.put(it) }
    prefs.edit().putString("pinned_badges_json", arr.toString()).apply()
}

private fun loadPinnedBadges(prefs: SharedPreferences): List<String> {
    val raw = prefs.getString("pinned_badges_json", null) ?: return emptyList()
    return try {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val id = arr.optString(i)
                if (id.isNotBlank() && id !in this) add(id)
            }
        }.take(4)
    } catch (_: Exception) {
        emptyList()
    }
}

private fun saveRoomItems(prefs: SharedPreferences, items: List<RoomItem>) {
    val arr = JSONArray()
    items.forEach { item ->
        val obj = JSONObject()
        obj.put("id", item.id)
        obj.put("type", item.type)
        obj.put("value", item.value)
        obj.put("label", item.label)
        obj.put("x", item.xFraction.toDouble())
        obj.put("y", item.yFraction.toDouble())
        obj.put("scale", item.scale.toDouble())
        obj.put("flipped", item.flipped)
        obj.put("z", item.zIndex)
        obj.put("frame", item.frameStyle)
        arr.put(obj)
    }
    prefs.edit().putString("room_items_json", arr.toString()).apply()
}

private fun loadRoomItems(prefs: SharedPreferences): List<RoomItem> {
    val raw = prefs.getString("room_items_json", null) ?: return defaultRoomItems()
    return try {
        val arr = JSONArray(raw)
        val result = mutableListOf<RoomItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            result.add(
                RoomItem(
                    id = obj.getString("id"),
                    type = obj.getString("type"),
                    value = obj.getString("value"),
                    label = obj.optString("label", "Предмет"),
                    xFraction = obj.optDouble("x", 0.5).toFloat().coerceIn(0.05f, 0.95f),
                    yFraction = obj.optDouble("y", 0.6).toFloat().coerceIn(0.08f, 0.95f),
                    scale = obj.optDouble("scale", 1.0).toFloat().coerceIn(0.5f, 2.5f),
                    flipped = obj.optBoolean("flipped", false),
                    zIndex = obj.optInt("z", i),
                    frameStyle = obj.optInt("frame", 0).coerceIn(0, 2)
                )
            )
        }
        result
    } catch (_: Exception) {
        defaultRoomItems()
    }
}

// ---------------- Работа с картинками (комната + профиль) ----------------

private fun importBitmapToDir(
    context: Context,
    uri: Uri,
    dirName: String,
    prefix: String,
    maxSide: Int
): String? {
    return try {
        val bitmap: Bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                if (w > maxSide || h > maxSide) {
                    val ratio = maxSide.toFloat() / maxOf(w, h).toFloat()
                    decoder.setTargetSize(
                        (w * ratio).toInt().coerceAtLeast(1),
                        (h * ratio).toInt().coerceAtLeast(1)
                    )
                }
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var sampleSize = 1
            val longest = maxOf(bounds.outWidth, bounds.outHeight)
            while (longest > 0 && longest / sampleSize > maxSide * 2) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            } ?: return null
            val rw = raw.width
            val rh = raw.height
            if (rw > maxSide || rh > maxSide) {
                val ratio = maxSide.toFloat() / maxOf(rw, rh).toFloat()
                val scaled = Bitmap.createScaledBitmap(
                    raw,
                    (rw * ratio).toInt().coerceAtLeast(1),
                    (rh * ratio).toInt().coerceAtLeast(1),
                    true
                )
                if (scaled !== raw) raw.recycle()
                scaled
            } else {
                raw
            }
        }

        val dir = File(context.filesDir, dirName)
        if (!dir.exists()) dir.mkdirs()
        val fileName = "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.png"
        val outFile = File(dir, fileName)
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        bitmap.recycle()
        fileName
    } catch (_: Throwable) {
        null
    }
}

private fun loadBitmapFromDir(context: Context, dirName: String, fileName: String): ImageBitmap? {
    return try {
        val file = File(File(context.filesDir, dirName), fileName)
        if (!file.exists()) return null
        BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
    } catch (_: Throwable) {
        null
    }
}

private fun deleteFileFromDir(context: Context, dirName: String, fileName: String) {
    try {
        val file = File(File(context.filesDir, dirName), fileName)
        if (file.exists()) file.delete()
    } catch (_: Exception) { }
}

private fun clearAllFilesInDir(context: Context, dirName: String) {
    try {
        val dir = File(context.filesDir, dirName)
        if (dir.exists()) dir.listFiles()?.forEach { it.delete() }
    } catch (_: Exception) { }
}

private fun themeLabel(mode: String): String = when (mode) {
    "light" -> "Светлая"
    "dark" -> "Тёмная"
    else -> "Системная"
}

// ---------------- Точка входа ----------------

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { LifeQuestApp() }
    }
}

@Composable
fun LifeQuestApp() {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val prefs = remember { context.getSharedPreferences("lifequest_data", Context.MODE_PRIVATE) }

    var tab by remember { mutableIntStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }

    // Настройки и профиль
    var themeMode by remember { mutableStateOf(prefs.getString("theme_mode", "system") ?: "system") }
    var userName by remember { mutableStateOf(prefs.getString("user_name", "Ульяна") ?: "Ульяна") }
    var userHandle by remember { mutableStateOf(prefs.getString("user_handle", "lifequest") ?: "lifequest") }
    var userBio by remember { mutableStateOf(prefs.getString("user_bio", "Строю привычки и собираю уютный мир ✨") ?: "") }
    var userStatus by remember { mutableStateOf(prefs.getString("user_status", "focus") ?: "focus") }
    var userTitleId by remember { mutableStateOf(prefs.getString("user_title", "novice") ?: "novice") }
    var avatarFile by remember { mutableStateOf(prefs.getString("avatar_file", null)) }
    var avatarShape by remember { mutableStateOf(prefs.getString("avatar_shape", "circle") ?: "circle") }
    var avatarFrame by remember { mutableStateOf(prefs.getString("avatar_frame", "solid") ?: "solid") }
    var bannerFile by remember { mutableStateOf(prefs.getString("banner_file", null)) }
    var bannerPreset by remember { mutableStateOf(prefs.getString("banner_preset", "lavender_sunset") ?: "lavender_sunset") }
    val pinnedBadges = remember { mutableStateListOf<String>().apply { addAll(loadPinnedBadges(prefs)) } }

    var showHints by remember { mutableStateOf(prefs.getBoolean("show_hints", true)) }
    var hapticsEnabled by remember { mutableStateOf(prefs.getBoolean("haptics_enabled", true)) }
    var roomWallpaperId by remember { mutableStateOf(prefs.getString("room_wallpaper", "lavender") ?: "lavender") }

    // Прогресс и экономика
    var coins by remember { mutableIntStateOf(prefs.getInt("coins", 120)) }
    var totalXp by remember { mutableIntStateOf(prefs.getInt("total_xp", 0)) }
    var focusSessions by remember { mutableIntStateOf(prefs.getInt("focus_sessions", 0)) }
    var archivedCompleted by remember { mutableIntStateOf(prefs.getInt("archived_completed", 0)) }
    var hasGalleryFlag by remember { mutableStateOf(prefs.getBoolean("earned_gallery_flag", false)) }
    var hasCustomTaskFlag by remember { mutableStateOf(prefs.getBoolean("earned_custom_flag", false)) }

    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var activeFocusTask by remember { mutableStateOf<TaskItem?>(null) }
    var showFocusDialog by remember { mutableStateOf(false) }

    val tasks = remember { mutableStateListOf<TaskItem>().apply { addAll(loadTasks(prefs)) } }
    val roomItems = remember { mutableStateListOf<RoomItem>().apply { addAll(loadRoomItems(prefs)) } }
    var roomResetVersion by remember { mutableIntStateOf(0) }

    // Подсчёт статистики и наград
    val streak = remember(tasks.toList()) { calculateStreak(tasks) }
    val totalCompleted = archivedCompleted + tasks.sumOf { it.completedDates.size }
    val hasGalleryItem = hasGalleryFlag || roomItems.any { it.type == "image" }
    val hasCustomTask = hasCustomTaskFlag || tasks.any { !it.id.startsWith("def_") }
    val levelInfo = calculateLevelInfo(totalXp)
    val badges = computeBadges(
        totalCompleted = totalCompleted,
        streak = streak,
        roomCount = roomItems.size,
        hasGalleryItem = hasGalleryItem,
        focusSessions = focusSessions,
        hasCustomTask = hasCustomTask
    )

    val isDark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val palette = if (isDark) DarkPalette else LightPalette

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            background = palette.bg,
            onBackground = palette.ink,
            surface = palette.surface,
            onSurface = palette.ink,
            surfaceVariant = palette.surfaceSoft,
            onSurfaceVariant = palette.muted,
            error = palette.danger
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            background = palette.bg,
            onBackground = palette.ink,
            surface = palette.surface,
            onSurface = palette.ink,
            surfaceVariant = palette.surfaceSoft,
            onSurfaceVariant = palette.muted,
            error = palette.danger
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    fun toggleTaskOnDate(task: TaskItem, date: LocalDate) {
        val idx = tasks.indexOfFirst { it.id == task.id }
        if (idx == -1) return
        val dateStr = date.toString()
        val wasDone = dateStr in tasks[idx].completedDates
        val newDates = if (wasDone) tasks[idx].completedDates - dateStr else tasks[idx].completedDates + dateStr
        tasks[idx] = tasks[idx].copy(completedDates = newDates)
        if (!wasDone) {
            coins += task.reward
            totalXp += task.reward
        } else {
            coins = (coins - task.reward).coerceAtLeast(0)
            totalXp = (totalXp - task.reward).coerceAtLeast(0)
        }
        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        saveTasks(prefs, tasks)
        prefs.edit().putInt("coins", coins).putInt("total_xp", totalXp).apply()
    }

    CompositionLocalProvider(LocalAppPalette provides palette) {
        MaterialTheme(colorScheme = colorScheme) {
            Scaffold(
                containerColor = palette.bg,
                bottomBar = {
                    NavigationBar(containerColor = palette.surface) {
                        val labels = listOf("Главная", "ИИ", "Мир", "Прогресс", "Профиль")
                        val icons = listOf(
                            Icons.Default.CalendarMonth,
                            Icons.Default.AutoAwesome,
                            Icons.Default.Cottage,
                            Icons.Default.EmojiEvents,
                            Icons.Default.Person
                        )
                        labels.forEachIndexed { i, label ->
                            NavigationBarItem(
                                selected = tab == i,
                                onClick = {
                                    tab = i
                                    if (i != 4) showSettings = false
                                },
                                icon = { Icon(icons[i], null) },
                                label = { Text(label, fontSize = 10.sp) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = palette.accent,
                                    selectedTextColor = palette.accent,
                                    indicatorColor = palette.surfaceSoft,
                                    unselectedIconColor = palette.muted,
                                    unselectedTextColor = palette.muted
                                )
                            )
                        }
                    }
                }
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding)) {
                    when (tab) {
                        0 -> HomeScreen(
                            date = selectedDate,
                            onDate = { selectedDate = it },
                            tasks = tasks,
                            coins = coins,
                            levelInfo = levelInfo,
                            streak = streak,
                            showHints = showHints,
                            onToggleTask = { task -> toggleTaskOnDate(task, selectedDate) },
                            onSaveTask = { task, isNew ->
                                if (isNew) {
                                    tasks.add(0, task)
                                    hasCustomTaskFlag = true
                                    prefs.edit().putBoolean("earned_custom_flag", true).apply()
                                } else {
                                    val idx = tasks.indexOfFirst { it.id == task.id }
                                    if (idx != -1) tasks[idx] = task
                                }
                                saveTasks(prefs, tasks)
                                if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDeleteTask = { task ->
                                val idx = tasks.indexOfFirst { it.id == task.id }
                                if (idx != -1) {
                                    archivedCompleted += tasks[idx].completedDates.size
                                    tasks.removeAt(idx)
                                    saveTasks(prefs, tasks)
                                    prefs.edit().putInt("archived_completed", archivedCompleted).apply()
                                }
                            },
                            onStartFocus = { taskOrNull ->
                                activeFocusTask = taskOrNull
                                showFocusDialog = true
                            }
                        )

                        1 -> ChatScreen()

                        2 -> WorldScreen(
                            userName = userName,
                            coins = coins,
                            items = roomItems,
                            wallpaperId = roomWallpaperId,
                            showHints = showHints,
                            hapticsEnabled = hapticsEnabled,
                            resetVersion = roomResetVersion,
                            onWallpaperChange = { newId ->
                                roomWallpaperId = newId
                                prefs.edit().putString("room_wallpaper", newId).apply()
                            },
                            onGalleryItemAdded = {
                                hasGalleryFlag = true
                                prefs.edit().putBoolean("earned_gallery_flag", true).apply()
                            },
                            onPersistItems = {
                                saveRoomItems(prefs, roomItems)
                            }
                        )

                        3 -> ProgressScreen(
                            tasks = tasks,
                            selectedDate = selectedDate,
                            coins = coins,
                            levelInfo = levelInfo,
                            streak = streak,
                            totalCompleted = totalCompleted,
                            focusSessions = focusSessions,
                            badges = badges
                        )

                        else -> {
                            if (showSettings) {
                                SettingsScreen(
                                    themeMode = themeMode,
                                    onThemeChange = { mode ->
                                        themeMode = mode
                                        prefs.edit().putString("theme_mode", mode).apply()
                                    },
                                    userName = userName,
                                    onNameChange = { name ->
                                        val trimmed = name.trim().ifEmpty { "Ульяна" }
                                        userName = trimmed
                                        prefs.edit().putString("user_name", trimmed).apply()
                                    },
                                    wallpaperId = roomWallpaperId,
                                    onWallpaperChange = { id ->
                                        roomWallpaperId = id
                                        prefs.edit().putString("room_wallpaper", id).apply()
                                    },
                                    showHints = showHints,
                                    onShowHintsChange = { enabled ->
                                        showHints = enabled
                                        prefs.edit().putBoolean("show_hints", enabled).apply()
                                    },
                                    hapticsEnabled = hapticsEnabled,
                                    onHapticsChange = { enabled ->
                                        hapticsEnabled = enabled
                                        prefs.edit().putBoolean("haptics_enabled", enabled).apply()
                                    },
                                    onResetRoom = {
                                        clearAllFilesInDir(context, "room_items")
                                        roomItems.clear()
                                        roomItems.addAll(defaultRoomItems())
                                        saveRoomItems(prefs, roomItems)
                                        roomWallpaperId = "lavender"
                                        prefs.edit().putString("room_wallpaper", "lavender").apply()
                                        roomResetVersion++
                                        Toast.makeText(context, "Комната сброшена", Toast.LENGTH_SHORT).show()
                                    },
                                    onResetProgress = {
                                        coins = 120
                                        totalXp = 0
                                        focusSessions = 0
                                        archivedCompleted = 0
                                        hasGalleryFlag = false
                                        hasCustomTaskFlag = false
                                        for (i in tasks.indices) {
                                            tasks[i] = tasks[i].copy(completedDates = emptySet())
                                        }
                                        saveTasks(prefs, tasks)
                                        prefs.edit()
                                            .putInt("coins", 120)
                                            .putInt("total_xp", 0)
                                            .putInt("focus_sessions", 0)
                                            .putInt("archived_completed", 0)
                                            .putBoolean("earned_gallery_flag", false)
                                            .putBoolean("earned_custom_flag", false)
                                            .apply()
                                        Toast.makeText(context, "Прогресс сброшен", Toast.LENGTH_SHORT).show()
                                    },
                                    onBack = { showSettings = false }
                                )
                            } else {
                                ProfileScreen(
                                    userName = userName,
                                    userHandle = userHandle,
                                    userBio = userBio,
                                    userStatus = userStatus,
                                    userTitleId = userTitleId,
                                    avatarFile = avatarFile,
                                    avatarShape = avatarShape,
                                    avatarFrame = avatarFrame,
                                    bannerFile = bannerFile,
                                    bannerPreset = bannerPreset,
                                    coins = coins,
                                    levelInfo = levelInfo,
                                    streak = streak,
                                    totalCompleted = totalCompleted,
                                    roomItemsCount = roomItems.size,
                                    focusSessions = focusSessions,
                                    badges = badges,
                                    pinnedBadges = pinnedBadges,
                                    themeMode = themeMode,
                                    onOpenSettings = { showSettings = true },
                                    onUpdateInfo = { name, handle, bio, status, titleId ->
                                        val cleanName = name.trim().ifEmpty { "Ульяна" }
                                        val cleanHandle = handle.trim().removePrefix("@").replace(" ", "").ifEmpty { "lifequest" }
                                        val cleanBio = bio.trim()
                                        userName = cleanName
                                        userHandle = cleanHandle
                                        userBio = cleanBio
                                        userStatus = status
                                        userTitleId = titleId
                                        prefs.edit()
                                            .putString("user_name", cleanName)
                                            .putString("user_handle", cleanHandle)
                                            .putString("user_bio", cleanBio)
                                            .putString("user_status", status)
                                            .putString("user_title", titleId)
                                            .apply()
                                    },
                                    onStatusChange = { status ->
                                        userStatus = status
                                        prefs.edit().putString("user_status", status).apply()
                                    },
                                    onAvatarFileChange = { newFile ->
                                        avatarFile?.let { old -> if (old != newFile) deleteFileFromDir(context, "profile", old) }
                                        avatarFile = newFile
                                        prefs.edit().putString("avatar_file", newFile).apply()
                                    },
                                    onAvatarStyleChange = { shapeId, frameId ->
                                        avatarShape = shapeId
                                        avatarFrame = frameId
                                        prefs.edit()
                                            .putString("avatar_shape", shapeId)
                                            .putString("avatar_frame", frameId)
                                            .apply()
                                    },
                                    onBannerFileChange = { newFile ->
                                        bannerFile?.let { old -> if (old != newFile) deleteFileFromDir(context, "profile", old) }
                                        bannerFile = newFile
                                        prefs.edit().putString("banner_file", newFile).apply()
                                    },
                                    onBannerPresetChange = { presetId ->
                                        bannerPreset = presetId
                                        bannerFile?.let { old -> deleteFileFromDir(context, "profile", old) }
                                        bannerFile = null
                                        prefs.edit()
                                            .putString("banner_preset", presetId)
                                            .remove("banner_file")
                                            .apply()
                                    },
                                    onUpdatePinnedBadges = { newPinned ->
                                        pinnedBadges.clear()
                                        pinnedBadges.addAll(newPinned.take(4))
                                        savePinnedBadges(prefs, pinnedBadges)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (showFocusDialog) {
                FocusTimerDialog(
                    task = activeFocusTask,
                    isDoneToday = activeFocusTask?.let { selectedDate.toString() in it.completedDates } ?: false,
                    onDismiss = { showFocusDialog = false },
                    onAwardBonus = { bonusCoins, bonusXp ->
                        coins += bonusCoins
                        totalXp += bonusXp
                        focusSessions += 1
                        prefs.edit()
                            .putInt("coins", coins)
                            .putInt("total_xp", totalXp)
                            .putInt("focus_sessions", focusSessions)
                            .apply()
                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onMarkTaskDone = { task ->
                        if (selectedDate.toString() !in task.completedDates) {
                            toggleTaskOnDate(task, selectedDate)
                        }
                    }
                )
            }
        }
    }
}

// ---------------- Общие компоненты ----------------

@Composable
fun Header(title: String, subtitle: String? = null) {
    val palette = LocalAppPalette.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) {
        Text(title, fontSize = 27.sp, fontWeight = FontWeight.Bold, color = palette.ink)
        if (subtitle != null) Text(subtitle, color = palette.muted, fontSize = 13.sp)
    }
}

@Composable
fun Panel(content: @Composable ColumnScope.() -> Unit) {
    val palette = LocalAppPalette.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 7.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(palette.surface)
            .padding(16.dp),
        content = content
    )
}

// ---------------- Главная: календарь, свои задачи, фокус-таймер ----------------

@Composable
fun HomeScreen(
    date: LocalDate,
    onDate: (LocalDate) -> Unit,
    tasks: List<TaskItem>,
    coins: Int,
    levelInfo: LevelInfo,
    streak: Int,
    showHints: Boolean,
    onToggleTask: (TaskItem) -> Unit,
    onSaveTask: (TaskItem, Boolean) -> Unit,
    onDeleteTask: (TaskItem) -> Unit,
    onStartFocus: (TaskItem?) -> Unit
) {
    val palette = LocalAppPalette.current
    val today = LocalDate.now()
    val weekStart = date.minusDays((date.dayOfWeek.value - 1).toLong())
    val dateStr = date.toString()
    val dayTasks = tasks.filter { isTaskVisibleOnDate(it, date) }
    val doneCount = dayTasks.count { dateStr in it.completedDates }

    var editingTask by remember { mutableStateOf<TaskItem?>(null) }
    var showTaskDialog by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        // Шапка с монетами и уровнем
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("LifeQuest · Ур. ${levelInfo.level}", color = palette.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("Твой день под контролем", color = palette.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            Surface(color = palette.surfaceSoft, shape = RoundedCornerShape(16.dp)) {
                Text(
                    "✦ $coins",
                    Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                    color = palette.accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }

        // Недельная полоса календаря (Пн–Вс)
        Panel {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        date.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale("ru"))
                            .replaceFirstChar { it.uppercase() } + " ${date.year}",
                        color = palette.ink,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    if (date != today) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            onClick = { onDate(today) },
                            color = palette.surfaceSoft,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                "Сегодня",
                                color = palette.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onDate(date.minusWeeks(1)) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "Прошлая неделя", tint = palette.muted)
                    }
                    IconButton(onClick = { onDate(date.plusWeeks(1)) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "Следующая неделя", tint = palette.muted)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                (0..6).forEach { offset ->
                    val d = weekStart.plusDays(offset.toLong())
                    val dStr = d.toString()
                    val chosen = d == date
                    val isToday = d == today
                    val dTasks = tasks.filter { isTaskVisibleOnDate(it, d) }
                    val dDone = dTasks.count { dStr in it.completedDates }
                    val dotColor = when {
                        dTasks.isNotEmpty() && dDone == dTasks.size -> palette.green
                        dDone > 0 -> palette.accent
                        dTasks.isNotEmpty() -> palette.muted.copy(alpha = 0.5f)
                        else -> Color.Transparent
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (chosen) palette.accent else if (isToday) palette.surfaceSoft else Color.Transparent)
                            .clickable { onDate(d) }
                            .padding(vertical = 8.dp)
                    ) {
                        Text(
                            d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale("ru")).take(2),
                            color = if (chosen) Color.White else palette.muted,
                            fontSize = 11.sp
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${d.dayOfMonth}",
                            color = if (chosen) Color.White else palette.ink,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(if (chosen && dotColor != Color.Transparent) Color.White else dotColor)
                        )
                    }
                }
            }
        }

        // Карточка задач на выбранный день
        Panel {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (date == today) "Задачи на сегодня" else "Задачи · ${date.dayOfMonth} ${date.month.getDisplayName(TextStyle.FULL, Locale("ru"))}",
                        color = palette.ink,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (dayTasks.isEmpty()) "Свободный день" else "Выполнено $doneCount из ${dayTasks.size}",
                        color = palette.muted,
                        fontSize = 12.sp
                    )
                }
                FilledTonalButton(
                    onClick = {
                        editingTask = null
                        showTaskDialog = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = palette.surfaceSoft,
                        contentColor = palette.accent
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Задача", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(10.dp))

            if (dayTasks.isEmpty()) {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("На этот день задач пока нет", color = palette.muted, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Нажми «+ Задача», чтобы добавить разовое дело или привычку.",
                        color = palette.muted,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                dayTasks.forEach { task ->
                    val isDone = dateStr in task.completedDates
                    val accentColor = Color(task.colorHex)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                editingTask = task
                                showTaskDialog = true
                            }
                            .padding(vertical = 8.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Круглая отметка выполнения
                        Box(
                            Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { onToggleTask(task) },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                Modifier
                                    .size(25.dp)
                                    .clip(CircleShape)
                                    .background(if (isDone) palette.green else accentColor.copy(alpha = 0.16f))
                                    .border(
                                        width = if (isDone) 0.dp else 2.dp,
                                        color = if (isDone) Color.Transparent else accentColor,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isDone) {
                                    Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        // Цветная полоска + текст
                        Column(Modifier.weight(1f).padding(start = 6.dp, end = 6.dp)) {
                            Text(
                                text = task.title,
                                color = if (isDone) palette.muted else palette.ink,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(Modifier.size(7.dp).clip(CircleShape).background(accentColor))
                                Text(
                                    "${task.category} · ${task.durationMin} мин",
                                    color = palette.muted,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                                if (task.repeatType != "once") {
                                    Text(
                                        "· ${repeatShortLabel(task.repeatType)}",
                                        color = palette.accent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // Награда + кнопка запуска таймера фокуса
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "+${task.reward} ✦",
                                color = if (isDone) palette.green else palette.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Surface(
                                onClick = { onStartFocus(task) },
                                color = palette.surfaceSoft,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.PlayArrow, null, tint = palette.accent, modifier = Modifier.size(13.dp))
                                    Text("Фокус", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = palette.divider)
                }
            }

            if (showHints) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "Кружок — отметить (+монеты и XP). Нажатие на задачу — изменить или удалить. Кнопка «Фокус» — запустить таймер.",
                    color = palette.muted,
                    fontSize = 11.sp
                )
            }
        }

        // Блок быстрого фокуса и серии
        Panel {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(end = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Timer, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Твой фокус", fontWeight = FontWeight.Bold, color = palette.ink, fontSize = 16.sp)
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (streak > 0) "Серия: $streak дн. подряд. Запусти таймер на 15–45 мин за бонус монет и XP."
                        else "Запусти таймер фокуса (15 / 25 / 45 мин) и получи бонус монет и XP.",
                        color = palette.muted,
                        fontSize = 12.sp
                    )
                }
                Button(
                    onClick = { onStartFocus(null) },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Старт", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    if (showTaskDialog) {
        TaskEditorDialog(
            initialTask = editingTask,
            selectedDate = date,
            onDismiss = { showTaskDialog = false },
            onSave = { task, isNew ->
                onSaveTask(task, isNew)
                showTaskDialog = false
            },
            onDelete = { task ->
                onDeleteTask(task)
                showTaskDialog = false
            }
        )
    }
}

@Composable
private fun TaskEditorDialog(
    initialTask: TaskItem?,
    selectedDate: LocalDate,
    onDismiss: () -> Unit,
    onSave: (TaskItem, Boolean) -> Unit,
    onDelete: (TaskItem) -> Unit
) {
    val palette = LocalAppPalette.current
    val isNew = initialTask == null

    var title by remember { mutableStateOf(initialTask?.title ?: "") }
    var category by remember { mutableStateOf(initialTask?.category ?: TaskCategories.first()) }
    var colorHex by remember { mutableLongStateOf(initialTask?.colorHex ?: TaskColorOptions.first()) }
    var durationMin by remember { mutableIntStateOf(initialTask?.durationMin ?: 20) }
    var reward by remember { mutableIntStateOf(initialTask?.reward ?: 20) }
    var repeatType by remember { mutableStateOf(initialTask?.repeatType ?: "once") }
    var targetDate by remember {
        mutableStateOf(
            initialTask?.dateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: selectedDate
        )
    }
    var showConfirmDelete by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (isNew) "Новая задача" else "Редактировать задачу",
                        color = palette.ink,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, null, tint = palette.muted)
                    }
                }

                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 60) title = it },
                    label = { Text("Название") },
                    placeholder = { Text("Например: Почитать 15 страниц") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.divider,
                        focusedTextColor = palette.ink,
                        unfocusedTextColor = palette.ink,
                        cursorColor = palette.accent,
                        focusedLabelColor = palette.accent,
                        unfocusedLabelColor = palette.muted
                    )
                )

                Spacer(Modifier.height(14.dp))
                Text("Категория", color = palette.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TaskCategories.forEach { cat ->
                        val active = cat == category
                        Surface(
                            onClick = { category = cat },
                            color = if (active) palette.accent else palette.bg,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (active) palette.accent else palette.divider)
                        ) {
                            Text(
                                cat,
                                color = if (active) Color.White else palette.ink,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text("Цвет", color = palette.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TaskColorOptions.forEach { hex ->
                        val selected = hex == colorHex
                        Box(
                            Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(
                                    width = if (selected) 3.dp else 0.dp,
                                    color = if (selected) palette.ink else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { colorHex = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text("Длительность: $durationMin мин", color = palette.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TaskDurations.forEach { min ->
                        val active = min == durationMin
                        Surface(
                            onClick = { durationMin = min },
                            color = if (active) palette.accent else palette.bg,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                "$min м",
                                color = if (active) Color.White else palette.ink,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text("Награда: +$reward ✦ и +$reward XP", color = palette.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TaskRewards.forEach { r ->
                        val active = r == reward
                        Surface(
                            onClick = { reward = r },
                            color = if (active) palette.accent else palette.bg,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                "+$r",
                                color = if (active) Color.White else palette.ink,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text("Повторение", color = palette.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("once" to "Разово", "daily" to "Каждый день", "weekdays" to "По будням").forEach { (id, lbl) ->
                        val active = repeatType == id
                        Surface(
                            onClick = { repeatType = id },
                            color = if (active) palette.accent else palette.bg,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                lbl,
                                color = if (active) Color.White else palette.ink,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.bg)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { targetDate = targetDate.minusDays(1) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.ChevronLeft, null, tint = palette.ink)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (repeatType == "once") "Дата задачи" else "Начинать с даты",
                            color = palette.muted,
                            fontSize = 10.sp
                        )
                        Text(
                            formatReadableDate(targetDate),
                            color = palette.ink,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                    IconButton(onClick = { targetDate = targetDate.plusDays(1) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.ChevronRight, null, tint = palette.ink)
                    }
                }

                Spacer(Modifier.height(18.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isNew && initialTask != null) {
                        OutlinedButton(
                            onClick = { showConfirmDelete = true },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.6f))
                        ) {
                            Icon(Icons.Default.Delete, null, tint = palette.danger, modifier = Modifier.size(18.dp))
                        }
                    }
                    Button(
                        onClick = {
                            val trimmed = title.trim()
                            if (trimmed.isNotEmpty()) {
                                val updated = TaskItem(
                                    id = initialTask?.id ?: "task_${UUID.randomUUID().toString().take(8)}",
                                    title = trimmed,
                                    category = category,
                                    colorHex = colorHex,
                                    durationMin = durationMin,
                                    reward = reward,
                                    repeatType = repeatType,
                                    dateIso = targetDate.toString(),
                                    completedDates = initialTask?.completedDates ?: emptySet()
                                )
                                onSave(updated, isNew)
                            }
                        },
                        enabled = title.trim().isNotEmpty(),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = Color.White
                        )
                    ) {
                        Text(if (isNew) "Создать задачу" else "Сохранить", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showConfirmDelete && initialTask != null) {
        AlertDialog(
            onDismissRequest = { showConfirmDelete = false },
            containerColor = palette.surface,
            titleContentColor = palette.ink,
            textContentColor = palette.muted,
            title = { Text("Удалить задачу?") },
            text = { Text("«${initialTask.title}» будет удалена из расписания. Счётчик выполненных задач сохранится.") },
            confirmButton = {
                TextButton(onClick = {
                    showConfirmDelete = false
                    onDelete(initialTask)
                }) { Text("Удалить", color = palette.danger, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDelete = false }) { Text("Отмена", color = palette.muted) }
            }
        )
    }
}

@Composable
private fun FocusTimerDialog(
    task: TaskItem?,
    isDoneToday: Boolean,
    onDismiss: () -> Unit,
    onAwardBonus: (bonusCoins: Int, bonusXp: Int) -> Unit,
    onMarkTaskDone: (TaskItem) -> Unit
) {
    val palette = LocalAppPalette.current
    val initialPreset = remember(task) {
        when {
            task == null -> FocusPresets[1]
            task.durationMin >= 40 -> FocusPresets[2]
            task.durationMin >= 22 -> FocusPresets[1]
            else -> FocusPresets[0]
        }
    }

    var selectedPreset by remember { mutableStateOf(initialPreset) }
    var remainingSeconds by remember { mutableIntStateOf(initialPreset.minutes * 60) }
    var endTimeMs by remember { mutableLongStateOf(0L) }
    var isRunning by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var bonusAwarded by remember { mutableStateOf(false) }
    var askExit by remember { mutableStateOf(false) }

    val totalSeconds = selectedPreset.minutes * 60
    val progress = if (totalSeconds <= 0) 0f else (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    val minsText = (remainingSeconds / 60).toString().padStart(2, '0')
    val secsText = (remainingSeconds % 60).toString().padStart(2, '0')
    val ringColor = task?.let { Color(it.colorHex) } ?: palette.accent

    LaunchedEffect(isRunning, endTimeMs) {
        if (isRunning && !finished) {
            while (isRunning && remainingSeconds > 0) {
                val leftMs = endTimeMs - System.currentTimeMillis()
                val leftSec = ((leftMs + 999L) / 1000L).toInt().coerceAtLeast(0)
                remainingSeconds = leftSec
                if (leftSec <= 0) {
                    isRunning = false
                    finished = true
                    if (!bonusAwarded) {
                        bonusAwarded = true
                        onAwardBonus(selectedPreset.bonusCoins, selectedPreset.bonusXp)
                    }
                    break
                }
                delay(250L)
            }
        }
    }

    Dialog(
        onDismissRequest = {
            if (isRunning || (remainingSeconds < totalSeconds && !finished)) askExit = true
            else onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = !isRunning)
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Таймер фокуса", color = palette.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    IconButton(onClick = {
                        if (isRunning || (remainingSeconds < totalSeconds && !finished)) askExit = true
                        else onDismiss()
                    }) {
                        Icon(Icons.Default.Close, null, tint = palette.muted)
                    }
                }

                Text(
                    task?.title ?: "Свободная сессия фокуса",
                    color = palette.muted,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(14.dp))

                // Выбор длительности до старта
                if (!finished && remainingSeconds == totalSeconds && !isRunning) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FocusPresets.forEach { preset ->
                            val active = preset == selectedPreset
                            Surface(
                                onClick = {
                                    selectedPreset = preset
                                    remainingSeconds = preset.minutes * 60
                                },
                                color = if (active) ringColor else palette.bg,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    Modifier.padding(vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        "${preset.minutes} мин",
                                        color = if (active) Color.White else palette.ink,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        "+${preset.bonusCoins} ✦",
                                        color = if (active) Color.White.copy(alpha = 0.9f) else palette.muted,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Surface(color = palette.surfaceSoft, shape = RoundedCornerShape(12.dp)) {
                        Text(
                            if (finished) "Бонус получен: +${selectedPreset.bonusCoins} ✦ · +${selectedPreset.bonusXp} XP"
                            else "Бонус за завершение: +${selectedPreset.bonusCoins} ✦ · +${selectedPreset.bonusXp} XP",
                            color = palette.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))

                // Кольцо прогресса и обратный отсчёт
                Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
                    val trackColor = palette.surfaceSoft
                    Canvas(Modifier.fillMaxSize()) {
                        val strokeW = 14.dp.toPx()
                        val pad = strokeW / 2f
                        val arcSize = Size(size.width - strokeW, size.height - strokeW)
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = if (finished) Color(0xFF3E946F) else ringColor,
                            startAngle = -90f,
                            sweepAngle = 360f * (if (finished) 1f else progress),
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (finished) {
                            Text("🎉", fontSize = 36.sp)
                            Text("Готово!", color = palette.green, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        } else {
                            Text(
                                "$minsText:$secsText",
                                color = palette.ink,
                                fontSize = 42.sp,
                                fontWeight = FontWeight.Bold,
                                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                            )
                            Text(
                                if (isRunning) "В процессе..." else if (remainingSeconds < totalSeconds) "На паузе" else "Готов к старту",
                                color = palette.muted,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                Spacer(Modifier.height(22.dp))

                if (finished) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (task != null && !isDoneToday) {
                            Button(
                                onClick = {
                                    onMarkTaskDone(task)
                                    onDismiss()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.green, contentColor = Color.White)
                            ) {
                                Icon(Icons.Default.Check, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Отметить задачу выполненной", fontWeight = FontWeight.Bold)
                            }
                        }
                        FilledTonalButton(
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = palette.surfaceSoft,
                                contentColor = palette.ink
                            )
                        ) {
                            Text("Закрыть", fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilledTonalButton(
                            onClick = {
                                isRunning = false
                                remainingSeconds = totalSeconds
                            },
                            enabled = remainingSeconds < totalSeconds || isRunning,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = palette.surfaceSoft,
                                contentColor = palette.ink
                            )
                        ) {
                            Icon(Icons.Default.Replay, null, modifier = Modifier.size(18.dp))
                        }
                        Button(
                            onClick = {
                                if (isRunning) {
                                    val leftMs = endTimeMs - System.currentTimeMillis()
                                    remainingSeconds = ((leftMs + 999L) / 1000L).toInt().coerceAtLeast(1)
                                    isRunning = false
                                } else {
                                    endTimeMs = System.currentTimeMillis() + remainingSeconds * 1000L
                                    isRunning = true
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ringColor, contentColor = Color.White)
                        ) {
                            Icon(
                                if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (isRunning) "Пауза" else if (remainingSeconds < totalSeconds) "Продолжить" else "Старт",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    if (askExit) {
        AlertDialog(
            onDismissRequest = { askExit = false },
            containerColor = palette.surface,
            titleContentColor = palette.ink,
            textContentColor = palette.muted,
            title = { Text("Остановить таймер?") },
            text = { Text("Если выйти сейчас, текущая сессия сбросится без начисления бонусных монет и XP.") },
            confirmButton = {
                TextButton(onClick = {
                    askExit = false
                    isRunning = false
                    onDismiss()
                }) { Text("Выйти", color = palette.danger, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { askExit = false }) { Text("Остаться", color = palette.accent, fontWeight = FontWeight.Bold) }
            }
        )
    }
}

// ---------------- Чат (заглушка) ----------------

@Composable
fun ChatScreen() {
    val palette = LocalAppPalette.current
    val messages = remember {
        mutableStateListOf(
            ChatLine(
                "Привет! Я буду твоим ИИ-наставником. Пока я здесь как макет чата: подключение настоящей модели добавим позже.",
                false
            )
        )
    }
    var input by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().imePadding()) {
        Header("ИИ-наставник", "Твой личный помощник · пока без подключения модели")
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages) { msg ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.user) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        color = if (msg.user) palette.surfaceSoft else palette.surface,
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text(msg.text, Modifier.widthIn(max = 290.dp).padding(14.dp), color = palette.ink, fontSize = 14.sp)
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().background(palette.surface).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(palette.bg)
                    .padding(horizontal = 15.dp, vertical = 13.dp)
            ) {
                if (input.isEmpty()) Text("Напиши сообщение...", color = palette.muted)
                BasicTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    cursorBrush = SolidColor(palette.accent),
                    textStyle = androidx.compose.ui.text.TextStyle(color = palette.ink, fontSize = 14.sp)
                )
            }
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = {
                if (input.isNotBlank()) {
                    messages.add(ChatLine(input.trim(), true))
                    messages.add(
                        ChatLine(
                            "Сообщение сохранено в макете. Когда подключим ИИ, здесь появятся настоящие ответы.",
                            false
                        )
                    )
                    input = ""
                }
            }) {
                Icon(Icons.AutoMirrored.Filled.Send, null, tint = palette.accent)
            }
        }
    }
}

// ---------------- Интерактивная комната (Мир) ----------------

@Composable
fun WorldScreen(
    userName: String,
    coins: Int,
    items: MutableList<RoomItem>,
    wallpaperId: String,
    showHints: Boolean,
    hapticsEnabled: Boolean,
    resetVersion: Int,
    onWallpaperChange: (String) -> Unit,
    onGalleryItemAdded: () -> Unit,
    onPersistItems: () -> Unit
) {
    val palette = LocalAppPalette.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var selectedId by remember { mutableStateOf<String?>(null) }
    var locked by remember { mutableStateOf(false) }
    var showCatalog by remember { mutableStateOf(false) }
    var showWallpapers by remember { mutableStateOf(false) }

    val bitmapCache = remember { mutableStateMapOf<String, ImageBitmap>() }

    LaunchedEffect(resetVersion) {
        if (resetVersion > 0) {
            selectedId = null
            bitmapCache.clear()
        }
    }

    val imageFileNames = items.filter { it.type == "image" }.map { it.value }.distinct()
    LaunchedEffect(imageFileNames, resetVersion) {
        imageFileNames.forEach { fileName ->
            if (!bitmapCache.containsKey(fileName)) {
                val loaded = withContext(Dispatchers.IO) { loadBitmapFromDir(context, "room_items", fileName) }
                if (loaded != null) {
                    bitmapCache[fileName] = loaded
                }
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val fileName = withContext(Dispatchers.IO) {
                    importBitmapToDir(context, uri, "room_items", "item", 600)
                }
                if (fileName != null) {
                    val bmp = withContext(Dispatchers.IO) { loadBitmapFromDir(context, "room_items", fileName) }
                    if (bmp != null) bitmapCache[fileName] = bmp
                    val nextZ = (items.maxOfOrNull { it.zIndex } ?: 0) + 1
                    val jitter = ((items.size % 5) - 2) * 0.04f
                    val newItem = RoomItem(
                        id = "img_${UUID.randomUUID().toString().take(8)}",
                        type = "image",
                        value = fileName,
                        label = "Фото-вещь",
                        xFraction = (0.50f + jitter).coerceIn(0.2f, 0.8f),
                        yFraction = 0.56f,
                        scale = 1.0f,
                        zIndex = nextZ,
                        frameStyle = 0
                    )
                    items.add(newItem)
                    selectedId = newItem.id
                    onGalleryItemAdded()
                    onPersistItems()
                    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    Toast.makeText(context, "Вещь добавлена в комнату", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Не удалось загрузить картинку", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val wallpaper = RoomWallpapers.find { it.id == wallpaperId } ?: RoomWallpapers.first()
    val selectedItem = items.find { it.id == selectedId }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Комната: $userName",
                    color = palette.ink,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text("Вещей: ${items.size} · Баланс: $coins ✦", color = palette.muted, fontSize = 12.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showWallpapers = true }) {
                    Icon(Icons.Default.Wallpaper, contentDescription = "Фон комнаты", tint = palette.accent)
                }
                IconButton(onClick = {
                    locked = !locked
                    if (locked) selectedId = null
                    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }) {
                    Icon(
                        imageVector = if (locked) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = if (locked) "Разблокировать" else "Заблокировать",
                        tint = if (locked) palette.danger else palette.muted
                    )
                }
            }
        }

        if (showHints && !locked && selectedItem == null) {
            Text(
                text = "Перетаскивай предметы пальцем. Нажми на вещь, чтобы менять размер, отразить или удалить.",
                color = palette.muted,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 6.dp)
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(24.dp))
                .border(1.5.dp, palette.divider, RoundedCornerShape(24.dp))
        ) {
            val roomW = constraints.maxWidth.toFloat()
            val roomH = constraints.maxHeight.toFloat()

            val currentItems by rememberUpdatedState(items)
            val currentLocked by rememberUpdatedState(locked)
            val currentOnPersist by rememberUpdatedState(onPersistItems)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(roomW, roomH) {
                        detectTapGestures { pos ->
                            if (currentLocked) return@detectTapGestures
                            val hit = currentItems
                                .sortedByDescending { it.zIndex }
                                .firstOrNull { item ->
                                    val cx = item.xFraction * roomW
                                    val cy = item.yFraction * roomH
                                    val half = maxOf(
                                        with(density) { roomItemBaseDp(item).dp.toPx() } / 2f,
                                        with(density) { 28.dp.toPx() }
                                    )
                                    abs(pos.x - cx) <= half && abs(pos.y - cy) <= half
                                }
                            selectedId = hit?.id
                        }
                    }
                    .pointerInput(roomW, roomH) {
                        var draggingId: String? = null
                        detectDragGestures(
                            onDragStart = { pos ->
                                if (currentLocked) {
                                    draggingId = null
                                    return@detectDragGestures
                                }
                                val hit = currentItems
                                    .sortedByDescending { it.zIndex }
                                    .firstOrNull { item ->
                                        val cx = item.xFraction * roomW
                                        val cy = item.yFraction * roomH
                                        val half = maxOf(
                                            with(density) { roomItemBaseDp(item).dp.toPx() } / 2f,
                                            with(density) { 28.dp.toPx() }
                                        )
                                        abs(pos.x - cx) <= half && abs(pos.y - cy) <= half
                                    }
                                draggingId = hit?.id
                                if (hit != null) {
                                    selectedId = hit.id
                                }
                            },
                            onDrag = { change, dragAmount ->
                                val id = draggingId ?: return@detectDragGestures
                                if (roomW <= 0f || roomH <= 0f) return@detectDragGestures
                                change.consume()
                                val idx = currentItems.indexOfFirst { it.id == id }
                                if (idx != -1) {
                                    val item = currentItems[idx]
                                    val nx = (item.xFraction + dragAmount.x / roomW).coerceIn(0.05f, 0.95f)
                                    val ny = (item.yFraction + dragAmount.y / roomH).coerceIn(0.08f, 0.95f)
                                    currentItems[idx] = item.copy(xFraction = nx, yFraction = ny)
                                }
                            },
                            onDragEnd = {
                                if (draggingId != null) {
                                    currentOnPersist()
                                    draggingId = null
                                }
                            },
                            onDragCancel = {
                                if (draggingId != null) {
                                    currentOnPersist()
                                    draggingId = null
                                }
                            }
                        )
                    }
            ) {
                RoomBackdropCanvas(wallpaper = wallpaper, modifier = Modifier.fillMaxSize())

                items.sortedBy { it.zIndex }.forEach { item ->
                    val isSelected = item.id == selectedId && !locked
                    val itemSizeDp = roomItemBaseDp(item).dp
                    val itemSizePx = with(density) { itemSizeDp.toPx() }
                    val centerX = (item.xFraction * roomW).roundToInt()
                    val centerY = (item.yFraction * roomH).roundToInt()

                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = centerX - (itemSizePx / 2f).roundToInt(),
                                    y = centerY - (itemSizePx / 2f).roundToInt()
                                )
                            }
                            .size(itemSizeDp)
                            .then(
                                if (isSelected) {
                                    Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(palette.accent.copy(alpha = 0.16f))
                                        .border(2.dp, palette.accent, RoundedCornerShape(14.dp))
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (item.type == "emoji") {
                            val emojiFontSp = with(density) { (44.dp * item.scale).toSp() }
                            Text(
                                text = item.value,
                                fontSize = emojiFontSp,
                                modifier = Modifier.graphicsLayer {
                                    scaleX = if (item.flipped) -1f else 1f
                                }
                            )
                        } else {
                            val bmp = bitmapCache[item.value]
                            val imgModifier = Modifier
                                .fillMaxSize()
                                .padding(if (item.frameStyle == 0) 2.dp else 6.dp)
                                .let { m ->
                                    when (item.frameStyle) {
                                        1 -> m
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color.White)
                                            .border(3.dp, Color.White, RoundedCornerShape(10.dp))
                                        2 -> m
                                            .clip(CircleShape)
                                            .background(Color.White)
                                            .border(3.dp, Color.White, CircleShape)
                                        else -> m
                                    }
                                }
                                .graphicsLayer {
                                    scaleX = if (item.flipped) -1f else 1f
                                }
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = item.label,
                                    contentScale = if (item.frameStyle == 0) ContentScale.Fit else ContentScale.Crop,
                                    modifier = imgModifier
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.AddPhotoAlternate,
                                    contentDescription = null,
                                    tint = palette.muted,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                }

                if (locked) {
                    Surface(
                        color = palette.surface.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp)
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Lock, null, tint = palette.danger, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Комната закреплена", color = palette.ink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }

        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (selectedItem != null && !locked) {
                val idx = items.indexOfFirst { it.id == selectedItem.id }
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedItem.label} · ${(selectedItem.scale * 100).roundToInt()}%",
                            color = palette.ink,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { selectedId = null },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Готово", color = palette.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ToolChip(Icons.Default.Remove, "Меньше") {
                            if (idx != -1) {
                                items[idx] = items[idx].copy(scale = (items[idx].scale - 0.15f).coerceAtLeast(0.5f))
                                onPersistItems()
                            }
                        }
                        ToolChip(Icons.Default.Add, "Больше") {
                            if (idx != -1) {
                                items[idx] = items[idx].copy(scale = (items[idx].scale + 0.15f).coerceAtMost(2.5f))
                                onPersistItems()
                            }
                        }
                        ToolChip(Icons.Default.Flip, "Отразить") {
                            if (idx != -1) {
                                items[idx] = items[idx].copy(flipped = !items[idx].flipped)
                                onPersistItems()
                            }
                        }
                        ToolChip(Icons.Default.FlipToFront, "Выше") {
                            if (idx != -1) {
                                val maxZ = items.maxOfOrNull { it.zIndex } ?: 0
                                items[idx] = items[idx].copy(zIndex = maxZ + 1)
                                onPersistItems()
                            }
                        }
                        ToolChip(Icons.Default.FlipToBack, "Ниже") {
                            if (idx != -1) {
                                val minZ = items.minOfOrNull { it.zIndex } ?: 0
                                items[idx] = items[idx].copy(zIndex = minZ - 1)
                                onPersistItems()
                            }
                        }
                        if (selectedItem.type == "image") {
                            val frameName = when (selectedItem.frameStyle) {
                                1 -> "Постер"
                                2 -> "Круг"
                                else -> "Без рамки"
                            }
                            ToolChip(Icons.Default.CropOriginal, frameName) {
                                if (idx != -1) {
                                    items[idx] = items[idx].copy(frameStyle = (items[idx].frameStyle + 1) % 3)
                                    onPersistItems()
                                }
                            }
                        }
                        ToolChip(Icons.Default.Delete, "Удалить", tint = palette.danger) {
                            if (idx != -1) {
                                val removed = items.removeAt(idx)
                                if (removed.type == "image") {
                                    deleteFileFromDir(context, "room_items", removed.value)
                                    bitmapCache.remove(removed.value)
                                }
                                selectedId = null
                                onPersistItems()
                            }
                        }
                    }
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1.25f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 11.dp)
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Из галереи", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = { showCatalog = true },
                        modifier = Modifier.weight(1.1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = palette.surfaceSoft,
                            contentColor = palette.ink
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 11.dp)
                    ) {
                        Icon(Icons.Default.Chair, null, modifier = Modifier.size(18.dp), tint = palette.accent)
                        Spacer(Modifier.width(5.dp))
                        Text("Предмет", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = { showWallpapers = true },
                        modifier = Modifier.weight(0.75f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = palette.surfaceSoft,
                            contentColor = palette.ink
                        ),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 11.dp)
                    ) {
                        Icon(Icons.Default.Wallpaper, null, modifier = Modifier.size(18.dp), tint = palette.accent)
                        Spacer(Modifier.width(4.dp))
                        Text("Фон", fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }
    }

    if (showCatalog) {
        CatalogDialog(
            onDismiss = { showCatalog = false },
            onPickProp = { prop ->
                val nextZ = (items.maxOfOrNull { it.zIndex } ?: 0) + 1
                val jitter = ((items.size % 5) - 2) * 0.045f
                val created = RoomItem(
                    id = "prop_${UUID.randomUUID().toString().take(8)}",
                    type = "emoji",
                    value = prop.emoji,
                    label = prop.label,
                    xFraction = (0.50f + jitter).coerceIn(0.2f, 0.8f),
                    yFraction = 0.65f,
                    scale = 1.25f,
                    zIndex = nextZ
                )
                items.add(created)
                selectedId = created.id
                locked = false
                onPersistItems()
                showCatalog = false
            }
        )
    }

    if (showWallpapers) {
        WallpaperDialog(
            currentId = wallpaperId,
            onDismiss = { showWallpapers = false },
            onSelect = { id ->
                onWallpaperChange(id)
                showWallpapers = false
            }
        )
    }
}

@Composable
private fun RoomBackdropCanvas(wallpaper: RoomWallpaper, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val wallBottom = h * 0.60f

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(wallpaper.wallTop, wallpaper.wallBottom),
                startY = 0f,
                endY = wallBottom
            ),
            topLeft = Offset.Zero,
            size = Size(w, wallBottom)
        )

        val winW = w * 0.34f
        val winH = wallBottom * 0.44f
        val winLeft = (w - winW) / 2f
        val winTop = wallBottom * 0.20f
        val framePad = 8.dp.toPx()

        drawRoundRect(
            color = wallpaper.windowFrame,
            topLeft = Offset(winLeft - framePad, winTop - framePad),
            size = Size(winW + framePad * 2, winH + framePad * 2),
            cornerRadius = CornerRadius(12.dp.toPx())
        )
        drawRoundRect(
            color = wallpaper.windowSky,
            topLeft = Offset(winLeft, winTop),
            size = Size(winW, winH),
            cornerRadius = CornerRadius(6.dp.toPx())
        )

        if (wallpaper.isNight) {
            drawCircle(
                color = Color(0xFFFFF0B8),
                radius = winW * 0.12f,
                center = Offset(winLeft + winW * 0.72f, winTop + winH * 0.28f)
            )
            drawCircle(
                color = wallpaper.windowSky,
                radius = winW * 0.10f,
                center = Offset(winLeft + winW * 0.67f, winTop + winH * 0.25f)
            )
            val stars = listOf(
                Offset(winLeft + winW * 0.22f, winTop + winH * 0.24f),
                Offset(winLeft + winW * 0.36f, winTop + winH * 0.62f),
                Offset(winLeft + winW * 0.80f, winTop + winH * 0.70f),
                Offset(winLeft + winW * 0.18f, winTop + winH * 0.74f),
                Offset(winLeft + winW * 0.56f, winTop + winH * 0.40f)
            )
            stars.forEach { pt ->
                drawCircle(color = Color.White.copy(alpha = 0.85f), radius = 2.dp.toPx(), center = pt)
            }
        } else {
            drawCircle(
                color = Color.White.copy(alpha = 0.88f),
                radius = winW * 0.13f,
                center = Offset(winLeft + winW * 0.30f, winTop + winH * 0.36f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.88f),
                radius = winW * 0.16f,
                center = Offset(winLeft + winW * 0.44f, winTop + winH * 0.34f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.88f),
                radius = winW * 0.11f,
                center = Offset(winLeft + winW * 0.57f, winTop + winH * 0.38f)
            )
        }

        val barThickness = 4.dp.toPx()
        drawRect(
            color = wallpaper.windowFrame,
            topLeft = Offset(winLeft + winW / 2f - barThickness / 2f, winTop),
            size = Size(barThickness, winH)
        )
        drawRect(
            color = wallpaper.windowFrame,
            topLeft = Offset(winLeft, winTop + winH * 0.52f - barThickness / 2f),
            size = Size(winW, barThickness)
        )
        drawRoundRect(
            color = wallpaper.windowFrame,
            topLeft = Offset(winLeft - framePad * 1.6f, winTop + winH + framePad * 0.4f),
            size = Size(winW + framePad * 3.2f, 9.dp.toPx()),
            cornerRadius = CornerRadius(4.dp.toPx())
        )

        val baseH = 12.dp.toPx()
        drawRect(
            color = wallpaper.baseboard,
            topLeft = Offset(0f, wallBottom - baseH),
            size = Size(w, baseH)
        )

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(wallpaper.floorTop, wallpaper.floorBottom),
                startY = wallBottom,
                endY = h
            ),
            topLeft = Offset(0f, wallBottom),
            size = Size(w, h - wallBottom)
        )

        val lineColor = Color.Black.copy(alpha = if (wallpaper.isNight) 0.18f else 0.08f)
        listOf(0.18f, 0.38f, 0.62f, 0.84f).forEach { frac ->
            val y = wallBottom + (h - wallBottom) * frac
            drawLine(lineColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
        }

        val rugW = w * 0.68f
        val rugH = (h - wallBottom) * 0.44f
        val rugLeft = (w - rugW) / 2f
        val rugTop = wallBottom + (h - wallBottom) * 0.30f
        drawRoundRect(
            color = wallpaper.rugOuter,
            topLeft = Offset(rugLeft, rugTop),
            size = Size(rugW, rugH),
            cornerRadius = CornerRadius(24.dp.toPx())
        )
        val inset = 10.dp.toPx()
        drawRoundRect(
            color = wallpaper.rugInner,
            topLeft = Offset(rugLeft + inset, rugTop + inset),
            size = Size((rugW - inset * 2).coerceAtLeast(1f), (rugH - inset * 2).coerceAtLeast(1f)),
            cornerRadius = CornerRadius(18.dp.toPx())
        )
    }
}

@Composable
private fun ToolChip(
    icon: ImageVector,
    label: String,
    tint: Color? = null,
    onClick: () -> Unit
) {
    val palette = LocalAppPalette.current
    val fg = tint ?: palette.ink
    Surface(
        onClick = onClick,
        color = palette.bg,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}

@Composable
private fun CatalogDialog(
    onDismiss: () -> Unit,
    onPickProp: (CatalogProp) -> Unit
) {
    val palette = LocalAppPalette.current
    val categories = listOf("Все", "Мебель", "Декор", "Хобби", "Еда")
    var selectedCat by remember { mutableStateOf("Все") }
    val filtered = if (selectedCat == "Все") RoomCatalog else RoomCatalog.filter { it.category == selectedCat }

    Dialog(onDismissRequest = onDismiss) {
        Surface(color = palette.surface, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Каталог предметов", color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, null, tint = palette.muted)
                    }
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        val active = cat == selectedCat
                        Surface(
                            onClick = { selectedCat = cat },
                            color = if (active) palette.accent else palette.surfaceSoft,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                cat,
                                color = if (active) Color.White else palette.ink,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered) { prop ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.bg)
                                .clickable { onPickProp(prop) }
                                .padding(vertical = 10.dp, horizontal = 4.dp)
                        ) {
                            Text(prop.emoji, fontSize = 28.sp)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                prop.label,
                                color = palette.muted,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WallpaperDialog(
    currentId: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val palette = LocalAppPalette.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(color = palette.surface, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Фон комнаты", color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                RoomWallpapers.forEach { wp ->
                    val active = wp.id == currentId
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (active) palette.surfaceSoft else palette.bg)
                            .border(
                                width = if (active) 2.dp else 0.dp,
                                color = if (active) palette.accent else Color.Transparent,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { onSelect(wp.id) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(Modifier.size(width = 48.dp, height = 34.dp).clip(RoundedCornerShape(8.dp))) {
                            Box(Modifier.weight(1f).fillMaxHeight().background(wp.wallTop))
                            Box(Modifier.weight(1f).fillMaxHeight().background(wp.floorTop))
                            Box(Modifier.weight(0.6f).fillMaxHeight().background(wp.rugOuter))
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(wp.name, color = palette.ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        if (active) Icon(Icons.Default.Check, null, tint = palette.accent)
                    }
                }
            }
        }
    }
}

// ---------------- Прогресс ----------------

@Composable
fun ProgressScreen(
    tasks: List<TaskItem>,
    selectedDate: LocalDate,
    coins: Int,
    levelInfo: LevelInfo,
    streak: Int,
    totalCompleted: Int,
    focusSessions: Int,
    badges: List<BadgeItem>
) {
    val palette = LocalAppPalette.current
    val dayStr = selectedDate.toString()
    val dayTasks = tasks.filter { isTaskVisibleOnDate(it, selectedDate) }
    val doneToday = dayTasks.count { dayStr in it.completedDates }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header("Прогресс", "Маленькие шаги складываются в результат")
        Panel {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                Column {
                    Text("Уровень ${levelInfo.level}", color = palette.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("${levelInfo.xpInLevel} / ${levelInfo.xpForNext} XP до следующего уровня", color = palette.muted, fontSize = 12.sp)
                }
                Text("✦ $coins", color = palette.accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            LinearProgressIndicator(
                progress = { levelInfo.progress },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(8.dp).clip(RoundedCornerShape(4.dp)),
                color = palette.accent,
                trackColor = palette.surfaceSoft
            )
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniStatCard("Серия", "$streak дн.", palette.accent, Modifier.weight(1f))
            MiniStatCard("Закрыто", "$totalCompleted", palette.green, Modifier.weight(1f))
            MiniStatCard("Фокус", "$focusSessions", Color(0xFFD9943A), Modifier.weight(1f))
        }
        Panel {
            Text("Выбранный день", color = palette.ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            LinearProgressIndicator(
                progress = { if (dayTasks.isEmpty()) 0f else doneToday.toFloat() / dayTasks.size },
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).height(7.dp).clip(RoundedCornerShape(4.dp)),
                color = palette.green,
                trackColor = palette.surfaceSoft
            )
            Text(
                if (dayTasks.isEmpty()) "На этот день задач нет" else "Выполнено $doneToday из ${dayTasks.size} задач",
                color = palette.muted,
                fontSize = 13.sp
            )
        }
        Panel {
            Text(
                "Достижения (${badges.count { it.unlocked }}/${badges.size})",
                color = palette.ink,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
            Spacer(Modifier.height(8.dp))
            badges.forEach { badge ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (badge.unlocked) palette.surfaceSoft else palette.bg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            badge.emoji,
                            fontSize = 20.sp,
                            modifier = Modifier.graphicsLayer { alpha = if (badge.unlocked) 1f else 0.35f }
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            badge.title,
                            color = if (badge.unlocked) palette.ink else palette.muted,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(badge.description, color = palette.muted, fontSize = 12.sp)
                    }
                    if (badge.unlocked) {
                        Icon(Icons.Default.CheckCircle, null, tint = palette.green, modifier = Modifier.size(18.dp))
                    }
                }
                HorizontalDivider(color = palette.divider)
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun MiniStatCard(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    val palette = LocalAppPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(palette.surface)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = valueColor, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(label, color = palette.muted, fontSize = 11.sp, maxLines = 1)
    }
}

// ---------------- Профиль: обложка, аватар, рамки, био, XP, витрина ----------------

@Composable
fun ProfileScreen(
    userName: String,
    userHandle: String,
    userBio: String,
    userStatus: String,
    userTitleId: String,
    avatarFile: String?,
    avatarShape: String,
    avatarFrame: String,
    bannerFile: String?,
    bannerPreset: String,
    coins: Int,
    levelInfo: LevelInfo,
    streak: Int,
    totalCompleted: Int,
    roomItemsCount: Int,
    focusSessions: Int,
    badges: List<BadgeItem>,
    pinnedBadges: List<String>,
    themeMode: String,
    onOpenSettings: () -> Unit,
    onUpdateInfo: (name: String, handle: String, bio: String, status: String, titleId: String) -> Unit,
    onStatusChange: (String) -> Unit,
    onAvatarFileChange: (String?) -> Unit,
    onAvatarStyleChange: (shape: String, frame: String) -> Unit,
    onBannerFileChange: (String?) -> Unit,
    onBannerPresetChange: (String) -> Unit,
    onUpdatePinnedBadges: (List<String>) -> Unit
) {
    val palette = LocalAppPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var avatarBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var bannerBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(avatarFile) {
        avatarBitmap = if (avatarFile != null) {
            withContext(Dispatchers.IO) { loadBitmapFromDir(context, "profile", avatarFile) }
        } else null
    }
    LaunchedEffect(bannerFile) {
        bannerBitmap = if (bannerFile != null) {
            withContext(Dispatchers.IO) { loadBitmapFromDir(context, "profile", bannerFile) }
        } else null
    }

    var showBannerDialog by remember { mutableStateOf(false) }
    var showAvatarDialog by remember { mutableStateOf(false) }
    var showEditInfoDialog by remember { mutableStateOf(false) }
    var showBadgesDialog by remember { mutableStateOf(false) }
    var showStatusDialog by remember { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val file = withContext(Dispatchers.IO) {
                    importBitmapToDir(context, uri, "profile", "avatar", 512)
                }
                if (file != null) {
                    onAvatarFileChange(file)
                    Toast.makeText(context, "Аватарка обновлена", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Не удалось загрузить фото", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val bannerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val file = withContext(Dispatchers.IO) {
                    importBitmapToDir(context, uri, "profile", "banner", 1080)
                }
                if (file != null) {
                    onBannerFileChange(file)
                    Toast.makeText(context, "Обложка обновлена", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Не удалось загрузить фото", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val currentStatus = StatusOptions.find { it.id == userStatus } ?: StatusOptions.first()
    val currentTitle = TitleOptions.find { it.id == userTitleId } ?: TitleOptions.first()
    val preset = BannerPresets.find { it.id == bannerPreset } ?: BannerPresets.first()

    val pinnedBadgeObjects = pinnedBadges.mapNotNull { id -> badges.find { it.id == id && it.unlocked } }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        // Верхняя панель
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 12.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Профиль", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = palette.ink)
            Row {
                IconButton(onClick = { showEditInfoDialog = true }) {
                    Icon(Icons.Default.Edit, contentDescription = "Редактировать профиль", tint = palette.accent)
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Default.Settings, contentDescription = "Настройки", tint = palette.accent)
                }
            }
        }

        // Карточка визитки с обложкой и перекрывающей аватаркой
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(216.dp)
        ) {
            // Обложка (баннер)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(164.dp)
                    .align(Alignment.TopCenter)
                    .clip(RoundedCornerShape(24.dp))
                    .clickable { showBannerDialog = true }
            ) {
                if (bannerBitmap != null) {
                    Image(
                        bitmap = bannerBitmap!!,
                        contentDescription = "Обложка профиля",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    BannerPresetCanvas(preset = preset, modifier = Modifier.fillMaxSize())
                }
                // Лёгкое затемнение снизу для глубины и контраста
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.42f))
                            )
                        )
                )
                // Кнопка смены обложки
                Surface(
                    onClick = { showBannerDialog = true },
                    color = Color.Black.copy(alpha = 0.36f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Image, null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Обложка", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            // Аватарка с формой и рамкой
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 14.dp)
                    .clickable { showAvatarDialog = true }
            ) {
                ProfileAvatarView(
                    bitmap = avatarBitmap,
                    initial = userName.take(1).uppercase(),
                    shapeId = avatarShape,
                    frameId = avatarFrame,
                    size = 98.dp
                )
                Surface(
                    color = palette.accent,
                    shape = CircleShape,
                    border = BorderStroke(2.dp, palette.bg),
                    modifier = Modifier.size(26.dp).align(Alignment.BottomEnd).offset(x = (-2).dp, y = (-2).dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Edit, null, tint = Color.White, modifier = Modifier.size(13.dp))
                    }
                }
            }

            // Бейдж статуса справа под обложкой
            Surface(
                onClick = { showStatusDialog = true },
                color = palette.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, palette.divider),
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 2.dp, bottom = 8.dp)
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(currentStatus.emoji, fontSize = 13.sp)
                    Spacer(Modifier.width(6.dp))
                    Text(currentStatus.label, color = palette.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Имя, @ник, титул, био и XP-бар
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(userName, color = palette.ink, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Surface(color = palette.surfaceSoft, shape = RoundedCornerShape(10.dp)) {
                    Text(
                        currentTitle.label,
                        color = palette.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text("@$userHandle", color = palette.muted, fontSize = 13.sp)
            if (userBio.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(userBio, color = palette.ink, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }

        // Реальная шкала уровня (XP)
        Panel {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Уровень ${levelInfo.level}", color = palette.ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(
                    "${levelInfo.xpInLevel} / ${levelInfo.xpForNext} XP · $coins ✦",
                    color = palette.accent,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                )
            }
            LinearProgressIndicator(
                progress = { levelInfo.progress },
                modifier = Modifier.fillMaxWidth().padding(top = 9.dp).height(8.dp).clip(RoundedCornerShape(4.dp)),
                color = palette.accent,
                trackColor = palette.surfaceSoft
            )
        }

        // Мини-сводка в 3 плитках
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MiniStatCard("Серия", "$streak дн.", palette.accent, Modifier.weight(1f))
            MiniStatCard("Задач", "$totalCompleted", palette.green, Modifier.weight(1f))
            MiniStatCard("Вещей", "$roomItemsCount", Color(0xFFD9943A), Modifier.weight(1f))
        }

        // Витрина значков (4 слота)
        Panel {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Витрина значков", color = palette.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                TextButton(
                    onClick = { showBadgesDialog = true },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text("Настроить", color = palette.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (slot in 0 until 4) {
                    val badge = pinnedBadgeObjects.getOrNull(slot)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (badge != null) palette.surfaceSoft else palette.bg)
                            .border(
                                width = 1.dp,
                                color = if (badge != null) palette.accent.copy(alpha = 0.3f) else palette.divider,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { showBadgesDialog = true }
                            .padding(vertical = 10.dp, horizontal = 4.dp)
                    ) {
                        if (badge != null) {
                            Text(badge.emoji, fontSize = 24.sp)
                            Spacer(Modifier.height(3.dp))
                            Text(
                                badge.title.split(" ").first(),
                                color = palette.ink,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Icon(Icons.Default.Add, null, tint = palette.muted, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.height(4.dp))
                            Text("Слот", color = palette.muted, fontSize = 10.sp)
                        }
                    }
                }
            }
        }

        // Быстрый вход в настройки
        Panel {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onOpenSettings() }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(palette.surfaceSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Settings, null, tint = palette.accent, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Настройки приложения", color = palette.ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text("Тема: ${themeLabel(themeMode)} · комната · сброс", color = palette.muted, fontSize = 12.sp)
                }
                Icon(Icons.Default.ChevronRight, null, tint = palette.muted)
            }
        }

        // Подключения (заглушки)
        Panel {
            Text("Подключения", color = palette.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(4.dp))
            SettingRow("Дневник.ру", "Не подключён")
            SettingRow("УМСКУЛ", "Не подключён")
            SettingRow("Локальный ИИ на ноутбуке", "Не подключён")
        }
        Spacer(Modifier.height(12.dp))
    }

    if (showBannerDialog) {
        BannerDialog(
            currentPreset = bannerPreset,
            hasCustomImage = bannerBitmap != null,
            onDismiss = { showBannerDialog = false },
            onPickGallery = {
                showBannerDialog = false
                bannerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onSelectPreset = { presetId ->
                onBannerPresetChange(presetId)
                showBannerDialog = false
            }
        )
    }

    if (showAvatarDialog) {
        AvatarStyleDialog(
            bitmap = avatarBitmap,
            initial = userName.take(1).uppercase(),
            currentShape = avatarShape,
            currentFrame = avatarFrame,
            onDismiss = { showAvatarDialog = false },
            onPickGallery = {
                avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onRemovePhoto = { onAvatarFileChange(null) },
            onSaveStyle = { shape, frame ->
                onAvatarStyleChange(shape, frame)
                showAvatarDialog = false
            }
        )
    }

    if (showEditInfoDialog) {
        EditProfileInfoDialog(
            initialName = userName,
            initialHandle = userHandle,
            initialBio = userBio,
            initialStatus = userStatus,
            initialTitleId = userTitleId,
            roomItemsCount = roomItemsCount,
            streak = streak,
            focusSessions = focusSessions,
            onDismiss = { showEditInfoDialog = false },
            onSave = { name, handle, bio, status, title ->
                onUpdateInfo(name, handle, bio, status, title)
                showEditInfoDialog = false
            }
        )
    }

    if (showBadgesDialog) {
        BadgesShowcaseDialog(
            badges = badges,
            initialPinned = pinnedBadges,
            onDismiss = { showBadgesDialog = false },
            onSave = { newIds ->
                onUpdatePinnedBadges(newIds)
                showBadgesDialog = false
            }
        )
    }

    if (showStatusDialog) {
        Dialog(onDismissRequest = { showStatusDialog = false }) {
            Surface(color = palette.surface, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Выбери статус", color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    StatusOptions.forEach { st ->
                        val active = st.id == userStatus
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) palette.surfaceSoft else palette.bg)
                                .clickable {
                                    onStatusChange(st.id)
                                    showStatusDialog = false
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(st.emoji, fontSize = 18.sp)
                            Spacer(Modifier.width(12.dp))
                            Text(st.label, color = palette.ink, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                            if (active) Icon(Icons.Default.Check, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BannerPresetCanvas(preset: BannerPreset, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(preset.start, preset.end),
                start = Offset.Zero,
                end = Offset(w, h)
            )
        )
        if (preset.isNight) {
            drawCircle(
                color = Color(0xFFFFF2B8),
                radius = h * 0.14f,
                center = Offset(w * 0.78f, h * 0.30f)
            )
            drawCircle(
                color = preset.start,
                radius = h * 0.12f,
                center = Offset(w * 0.74f, h * 0.26f)
            )
            listOf(
                Offset(0.14f, 0.24f),
                Offset(0.28f, 0.42f),
                Offset(0.45f, 0.20f),
                Offset(0.60f, 0.50f),
                Offset(0.88f, 0.58f),
                Offset(0.36f, 0.68f)
            ).forEach { pt ->
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = 2.2.dp.toPx(),
                    center = Offset(w * pt.x, h * pt.y)
                )
            }
        } else if (preset.hasClouds) {
            drawCircle(Color.White.copy(alpha = 0.22f), h * 0.24f, Offset(w * 0.72f, h * 0.34f))
            drawCircle(Color.White.copy(alpha = 0.22f), h * 0.18f, Offset(w * 0.82f, h * 0.40f))
            drawCircle(Color.White.copy(alpha = 0.18f), h * 0.20f, Offset(w * 0.22f, h * 0.28f))
        }
    }
}

@Composable
private fun ProfileAvatarView(
    bitmap: ImageBitmap?,
    initial: String,
    shapeId: String,
    frameId: String,
    size: Dp
) {
    val palette = LocalAppPalette.current
    val shape = avatarShapeForId(shapeId)
    val innerSize = size - 12.dp

    val borderBrush: Brush = when (frameId) {
        "solid" -> SolidColor(palette.accent)
        "neon" -> Brush.sweepGradient(listOf(Color(0xFFFF6EC7), Color(0xFF9E84F5), Color(0xFF4AE3E8), Color(0xFFFF6EC7)))
        "stars" -> Brush.linearGradient(listOf(Color(0xFFFFD56B), Color(0xFF9E84F5), Color(0xFFFFD56B)))
        "petals" -> Brush.linearGradient(listOf(Color(0xFFFFA8CE), Color(0xFFE7DEFF), Color(0xFFFF90BC)))
        else -> SolidColor(palette.surface)
    }
    val borderWidth = if (frameId == "none") 3.dp else 4.dp

    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        // Неоновое свечение сзади
        if (frameId == "neon") {
            Box(
                Modifier
                    .size(innerSize + 6.dp)
                    .border(6.dp, Color(0xFF9E84F5).copy(alpha = 0.32f), shape)
            )
        }

        // Основа аватарки
        Box(
            Modifier
                .size(innerSize)
                .clip(shape)
                .background(Brush.linearGradient(listOf(palette.accent, palette.surfaceSoft)))
                .border(borderWidth, borderBrush, shape),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "Аватарка",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    initial,
                    color = Color.White,
                    fontSize = (innerSize.value * 0.40f).sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Декоративные звёздочки или лепестки для соответствующих рамок
        if (frameId == "stars") {
            Canvas(Modifier.fillMaxSize()) {
                drawSparkle(Offset(size.toPx() * 0.14f, size.toPx() * 0.16f), 6.dp.toPx(), Color(0xFFFFD56B))
                drawSparkle(Offset(size.toPx() * 0.87f, size.toPx() * 0.18f), 5.dp.toPx(), Color(0xFFFFF0A8))
                drawSparkle(Offset(size.toPx() * 0.16f, size.toPx() * 0.84f), 4.5.dp.toPx(), Color(0xFFB5A0FF))
                drawSparkle(Offset(size.toPx() * 0.86f, size.toPx() * 0.82f), 5.5.dp.toPx(), Color(0xFFFFD56B))
            }
        } else if (frameId == "petals") {
            Canvas(Modifier.fillMaxSize()) {
                drawPetalDot(Offset(size.toPx() * 0.14f, size.toPx() * 0.22f), 5.5.dp.toPx(), Color(0xFFFFB2D1))
                drawPetalDot(Offset(size.toPx() * 0.86f, size.toPx() * 0.18f), 5.dp.toPx(), Color(0xFFFFCEE2))
                drawPetalDot(Offset(size.toPx() * 0.88f, size.toPx() * 0.78f), 5.5.dp.toPx(), Color(0xFFFFA0C6))
                drawPetalDot(Offset(size.toPx() * 0.14f, size.toPx() * 0.80f), 4.5.dp.toPx(), Color(0xFFE7DEFF))
            }
        }
    }
}

private fun DrawScope.drawSparkle(center: Offset, r: Float, color: Color) {
    val inner = r * 0.30f
    val path = Path().apply {
        moveTo(center.x, center.y - r)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + r, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + r)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - r, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path, color = color)
}

private fun DrawScope.drawPetalDot(center: Offset, r: Float, color: Color) {
    drawCircle(color = color, radius = r * 0.45f, center = Offset(center.x - r * 0.42f, center.y))
    drawCircle(color = color, radius = r * 0.45f, center = Offset(center.x + r * 0.42f, center.y))
    drawCircle(color = color, radius = r * 0.45f, center = Offset(center.x, center.y - r * 0.42f))
    drawCircle(color = color, radius = r * 0.45f, center = Offset(center.x, center.y + r * 0.42f))
    drawCircle(color = Color(0xFFFFF3B0), radius = r * 0.28f, center = center)
}

@Composable
private fun BannerDialog(
    currentPreset: String,
    hasCustomImage: Boolean,
    onDismiss: () -> Unit,
    onPickGallery: () -> Unit,
    onSelectPreset: (String) -> Unit
) {
    val palette = LocalAppPalette.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(color = palette.surface, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Обложка профиля", color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onPickGallery,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White)
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Загрузить фото из галереи", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(12.dp))
                Text("Готовые фоны", color = palette.muted, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.height(210.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(BannerPresets) { preset ->
                        val active = !hasCustomImage && preset.id == currentPreset
                        Box(
                            Modifier
                                .height(62.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = if (active) 2.5.dp else 0.dp,
                                    color = if (active) palette.accent else Color.Transparent,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { onSelectPreset(preset.id) }
                        ) {
                            BannerPresetCanvas(preset = preset, modifier = Modifier.fillMaxSize())
                            Box(
                                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(preset.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AvatarStyleDialog(
    bitmap: ImageBitmap?,
    initial: String,
    currentShape: String,
    currentFrame: String,
    onDismiss: () -> Unit,
    onPickGallery: () -> Unit,
    onRemovePhoto: () -> Unit,
    onSaveStyle: (shape: String, frame: String) -> Unit
) {
    val palette = LocalAppPalette.current
    var shape by remember { mutableStateOf(currentShape) }
    var frame by remember { mutableStateOf(currentFrame) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(color = palette.surface, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Аватарка и рамка", color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))

                ProfileAvatarView(bitmap = bitmap, initial = initial, shapeId = shape, frameId = frame, size = 112.dp)

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = onPickGallery,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = palette.surfaceSoft,
                            contentColor = palette.accent
                        )
                    ) {
                        Icon(Icons.Default.PhotoCamera, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Из галереи", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    if (bitmap != null) {
                        TextButton(onClick = onRemovePhoto) {
                            Text("Убрать фото", color = palette.danger, fontSize = 12.sp)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text("Форма", color = palette.muted, fontSize = 12.sp, modifier = Modifier.align(Alignment.Start))
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AvatarShapes.forEach { s ->
                        val active = shape == s.id
                        Surface(
                            onClick = { shape = s.id },
                            color = if (active) palette.accent else palette.bg,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                s.label,
                                color = if (active) Color.White else palette.ink,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text("Рамка", color = palette.muted, fontSize = 12.sp, modifier = Modifier.align(Alignment.Start))
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AvatarFrames.forEach { f ->
                        val active = frame == f.id
                        Surface(
                            onClick = { frame = f.id },
                            color = if (active) palette.accent else palette.bg,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                f.label,
                                color = if (active) Color.White else palette.ink,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("Отмена", color = palette.muted)
                    }
                    Button(
                        onClick = { onSaveStyle(shape, frame) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White)
                    ) {
                        Text("Сохранить", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun EditProfileInfoDialog(
    initialName: String,
    initialHandle: String,
    initialBio: String,
    initialStatus: String,
    initialTitleId: String,
    roomItemsCount: Int,
    streak: Int,
    focusSessions: Int,
    onDismiss: () -> Unit,
    onSave: (name: String, handle: String, bio: String, status: String, titleId: String) -> Unit
) {
    val palette = LocalAppPalette.current
    var name by remember { mutableStateOf(initialName) }
    var handle by remember { mutableStateOf(initialHandle) }
    var bio by remember { mutableStateOf(initialBio) }
    var status by remember { mutableStateOf(initialStatus) }
    var titleId by remember { mutableStateOf(initialTitleId) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(18.dp)) {
                Text("Редактировать профиль", color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 24) name = it },
                    label = { Text("Имя") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.divider,
                        focusedTextColor = palette.ink,
                        unfocusedTextColor = palette.ink,
                        cursorColor = palette.accent
                    )
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = handle,
                    onValueChange = { if (it.length <= 20) handle = it.filter { ch -> ch != ' ' && ch != '@' } },
                    label = { Text("Ник (@...)") },
                    prefix = { Text("@", color = palette.muted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.divider,
                        focusedTextColor = palette.ink,
                        unfocusedTextColor = palette.ink,
                        cursorColor = palette.accent
                    )
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = bio,
                    onValueChange = { if (it.length <= 120) bio = it },
                    label = { Text("О себе / девиз") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.divider,
                        focusedTextColor = palette.ink,
                        unfocusedTextColor = palette.ink,
                        cursorColor = palette.accent
                    )
                )

                Spacer(Modifier.height(12.dp))
                Text("Статус", color = palette.muted, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusOptions.forEach { st ->
                        val active = st.id == status
                        Surface(
                            onClick = { status = st.id },
                            color = if (active) palette.accent else palette.bg,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                "${st.emoji} ${st.label}",
                                color = if (active) Color.White else palette.ink,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text("Титул", color = palette.muted, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                TitleOptions.forEach { t ->
                    val unlocked = isTitleUnlocked(t.id, roomItemsCount, streak, focusSessions)
                    val active = titleId == t.id
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) palette.surfaceSoft else palette.bg)
                            .clickable(enabled = unlocked) { titleId = t.id }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                t.label,
                                color = if (unlocked) palette.ink else palette.muted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(t.condition, color = palette.muted, fontSize = 10.sp)
                        }
                        if (active) {
                            Icon(Icons.Default.Check, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        } else if (!unlocked) {
                            Icon(Icons.Default.Lock, null, tint = palette.muted, modifier = Modifier.size(15.dp))
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("Отмена", color = palette.muted)
                    }
                    Button(
                        onClick = { onSave(name, handle, bio, status, titleId) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White)
                    ) {
                        Text("Сохранить", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgesShowcaseDialog(
    badges: List<BadgeItem>,
    initialPinned: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    val palette = LocalAppPalette.current
    val selected = remember { mutableStateListOf<String>().apply { addAll(initialPinned) } }

    Dialog(onDismissRequest = onDismiss) {
        Surface(color = palette.surface, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Витрина значков (${selected.size}/4)", color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("Выбери до 4 полученных достижений", color = palette.muted, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    badges.forEach { badge ->
                        val pinned = badge.id in selected
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (pinned) palette.surfaceSoft else palette.bg)
                                .clickable(enabled = badge.unlocked) {
                                    if (pinned) selected.remove(badge.id)
                                    else if (selected.size < 4) selected.add(badge.id)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                badge.emoji,
                                fontSize = 22.sp,
                                modifier = Modifier.graphicsLayer { alpha = if (badge.unlocked) 1f else 0.35f }
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    badge.title,
                                    color = if (badge.unlocked) palette.ink else palette.muted,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                                Text(badge.description, color = palette.muted, fontSize = 11.sp)
                            }
                            if (!badge.unlocked) {
                                Icon(Icons.Default.Lock, null, tint = palette.muted, modifier = Modifier.size(16.dp))
                            } else if (pinned) {
                                Icon(Icons.Default.CheckCircle, null, tint = palette.accent, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("Отмена", color = palette.muted)
                    }
                    Button(
                        onClick = { onSave(selected.toList()) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White)
                    ) {
                        Text("Сохранить", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ---------------- Полноценные настройки ----------------

@Composable
fun SettingsScreen(
    themeMode: String,
    onThemeChange: (String) -> Unit,
    userName: String,
    onNameChange: (String) -> Unit,
    wallpaperId: String,
    onWallpaperChange: (String) -> Unit,
    showHints: Boolean,
    onShowHintsChange: (Boolean) -> Unit,
    hapticsEnabled: Boolean,
    onHapticsChange: (Boolean) -> Unit,
    onResetRoom: () -> Unit,
    onResetProgress: () -> Unit,
    onBack: () -> Unit
) {
    val palette = LocalAppPalette.current
    var showNameDialog by remember { mutableStateOf(false) }
    var showResetRoomDialog by remember { mutableStateOf(false) }
    var showResetProgressDialog by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = palette.ink)
            }
            Text("Настройки", fontSize = 23.sp, fontWeight = FontWeight.Bold, color = palette.ink)
        }

        Panel {
            Text("Оформление", color = palette.ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Spacer(Modifier.height(10.dp))
            Text("Тема приложения", color = palette.muted, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeOptionCard(
                    label = "Системная",
                    icon = Icons.Default.BrightnessAuto,
                    selected = themeMode == "system",
                    modifier = Modifier.weight(1f),
                    onClick = { onThemeChange("system") }
                )
                ThemeOptionCard(
                    label = "Светлая",
                    icon = Icons.Default.LightMode,
                    selected = themeMode == "light",
                    modifier = Modifier.weight(1f),
                    onClick = { onThemeChange("light") }
                )
                ThemeOptionCard(
                    label = "Тёмная",
                    icon = Icons.Default.DarkMode,
                    selected = themeMode == "dark",
                    modifier = Modifier.weight(1f),
                    onClick = { onThemeChange("dark") }
                )
            }

            Spacer(Modifier.height(16.dp))
            Text("Фон комнаты", color = palette.muted, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RoomWallpapers.forEach { wp ->
                    val active = wp.id == wallpaperId
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.bg)
                            .border(
                                width = if (active) 2.dp else 1.dp,
                                color = if (active) palette.accent else palette.divider,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onWallpaperChange(wp.id) }
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                    ) {
                        Box(
                            Modifier.size(28.dp).clip(CircleShape)
                                .background(Brush.verticalGradient(listOf(wp.wallTop, wp.floorTop)))
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            wp.name.split(" ").first(),
                            color = palette.ink,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Panel {
            Text("Профиль", color = palette.ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth().clickable { showNameDialog = true }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Имя", color = palette.ink, fontWeight = FontWeight.Medium)
                    Text(userName, color = palette.muted, fontSize = 13.sp)
                }
                Icon(Icons.Default.Edit, null, tint = palette.accent, modifier = Modifier.size(20.dp))
            }
        }

        Panel {
            Text("Интерфейс", color = palette.ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Spacer(Modifier.height(6.dp))
            SwitchSettingRow(
                title = "Подсказки в приложении",
                subtitle = "Показывать короткие пояснения на главной и в комнате",
                checked = showHints,
                onCheckedChange = onShowHintsChange
            )
            HorizontalDivider(color = palette.divider)
            SwitchSettingRow(
                title = "Виброотклик",
                subtitle = "Лёгкая вибрация при отметке задач, таймере и действиях в комнате",
                checked = hapticsEnabled,
                onCheckedChange = onHapticsChange
            )
        }

        Panel {
            Text("Данные", color = palette.ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth().clickable { showResetRoomDialog = true }.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.RestartAlt, null, tint = palette.danger, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Сбросить комнату", color = palette.danger, fontWeight = FontWeight.Medium)
                    Text("Удалит вещи из галереи и вернёт стартовую мебель (профиль не тронет)", color = palette.muted, fontSize = 12.sp)
                }
            }
            HorizontalDivider(color = palette.divider)
            Row(
                Modifier.fillMaxWidth().clickable { showResetProgressDialog = true }.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Delete, null, tint = palette.danger, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Сбросить прогресс", color = palette.danger, fontWeight = FontWeight.Medium)
                    Text("Вернёт 120 монет, 0 XP, снимет отметки и обнулит серию", color = palette.muted, fontSize = 12.sp)
                }
            }
        }

        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Info, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("LifeQuest 0.3", color = palette.ink, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Все задачи, опыт, фото профиля, настройки и предметы комнаты хранятся локально на телефоне.",
                color = palette.muted,
                fontSize = 12.sp
            )
        }
        Spacer(Modifier.height(12.dp))
    }

    if (showNameDialog) {
        var draft by remember { mutableStateOf(userName) }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.ink,
            title = { Text("Изменить имя") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 24) draft = it },
                    singleLine = true,
                    placeholder = { Text("Введи имя") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.divider,
                        focusedTextColor = palette.ink,
                        unfocusedTextColor = palette.ink,
                        cursorColor = palette.accent
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onNameChange(draft)
                    showNameDialog = false
                }) { Text("Сохранить", color = palette.accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) { Text("Отмена", color = palette.muted) }
            }
        )
    }

    if (showResetRoomDialog) {
        AlertDialog(
            onDismissRequest = { showResetRoomDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.ink,
            textContentColor = palette.muted,
            title = { Text("Сбросить комнату?") },
            text = { Text("Все импортированные из галереи вещи и текущая расстановка будут удалены. Аватарка и обложка профиля останутся.") },
            confirmButton = {
                TextButton(onClick = {
                    onResetRoom()
                    showResetRoomDialog = false
                }) { Text("Сбросить", color = palette.danger, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showResetRoomDialog = false }) { Text("Отмена", color = palette.muted) }
            }
        )
    }

    if (showResetProgressDialog) {
        AlertDialog(
            onDismissRequest = { showResetProgressDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.ink,
            textContentColor = palette.muted,
            title = { Text("Сбросить прогресс?") },
            text = { Text("Баланс станет 120 монет, опыт, фокус-сессии, серия и отметки на всех задачах обнулятся. Сами задачи останутся.") },
            confirmButton = {
                TextButton(onClick = {
                    onResetProgress()
                    showResetProgressDialog = false
                }) { Text("Сбросить", color = palette.danger, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showResetProgressDialog = false }) { Text("Отмена", color = palette.muted) }
            }
        )
    }
}

@Composable
private fun ThemeOptionCard(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalAppPalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) palette.accent else palette.bg,
        border = BorderStroke(1.dp, if (selected) palette.accent else palette.divider),
        modifier = modifier
    ) {
        Column(
            Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) Color.White else palette.ink,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                label,
                color = if (selected) Color.White else palette.ink,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SwitchSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalAppPalette.current
    Row(
        Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = palette.ink, fontWeight = FontWeight.Medium)
            Text(subtitle, color = palette.muted, fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = palette.accent,
                uncheckedThumbColor = palette.muted,
                uncheckedTrackColor = palette.bg,
                uncheckedBorderColor = palette.divider
            )
        )
    }
}

@Composable
fun SettingRow(name: String, status: String) {
    val palette = LocalAppPalette.current
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(name, color = palette.ink)
        Text(status, color = palette.muted, fontSize = 12.sp)
    }
    HorizontalDivider(color = palette.divider)
}
