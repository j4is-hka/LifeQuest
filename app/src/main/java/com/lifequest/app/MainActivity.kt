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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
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

// ---------------- Модели данных ----------------

data class Quest(val title: String, val detail: String, val reward: Int, val done: Boolean = false)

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

private fun roomItemBaseDp(item: RoomItem): Float =
    if (item.type == "image") 104f * item.scale else 62f * item.scale

// ---------------- Сохранение комнаты и работа с картинками ----------------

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

private fun importGalleryImage(context: Context, uri: Uri): String? {
    return try {
        val maxSide = 600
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

        val dir = File(context.filesDir, "room_items")
        if (!dir.exists()) dir.mkdirs()
        val fileName = "item_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.png"
        val outFile = File(dir, fileName)
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        bitmap.recycle()
        fileName
    } catch (_: Exception) {
        null
    }
}

private fun loadRoomBitmap(context: Context, fileName: String): ImageBitmap? {
    return try {
        val file = File(File(context.filesDir, "room_items"), fileName)
        if (!file.exists()) return null
        BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}

private fun deleteRoomImageFile(context: Context, fileName: String) {
    try {
        val file = File(File(context.filesDir, "room_items"), fileName)
        if (file.exists()) file.delete()
    } catch (_: Exception) { }
}

private fun clearAllRoomImages(context: Context) {
    try {
        val dir = File(context.filesDir, "room_items")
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

    var themeMode by remember { mutableStateOf(prefs.getString("theme_mode", "system") ?: "system") }
    var userName by remember { mutableStateOf(prefs.getString("user_name", "Ульяна") ?: "Ульяна") }
    var showHints by remember { mutableStateOf(prefs.getBoolean("show_hints", true)) }
    var hapticsEnabled by remember { mutableStateOf(prefs.getBoolean("haptics_enabled", true)) }
    var roomWallpaperId by remember { mutableStateOf(prefs.getString("room_wallpaper", "lavender") ?: "lavender") }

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

    val roomItems = remember {
        mutableStateListOf<RoomItem>().apply { addAll(loadRoomItems(prefs)) }
    }
    var roomResetVersion by remember { mutableIntStateOf(0) }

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
                            showHints = showHints
                        ) { q ->
                            val idx = tasks.indexOf(q)
                            if (idx != -1) {
                                val updated = q.copy(done = !q.done)
                                tasks[idx] = updated
                                coins = if (updated.done) coins + q.reward else (coins - q.reward).coerceAtLeast(0)
                                if (hapticsEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                                prefs.edit()
                                    .putInt("coins", coins)
                                    .putStringSet(
                                        "completed_tasks",
                                        tasks.mapIndexedNotNull { i, task -> if (task.done) i.toString() else null }.toSet()
                                    )
                                    .apply()
                            }
                        }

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
                            onPersistItems = {
                                saveRoomItems(prefs, roomItems)
                            }
                        )

                        3 -> ProgressScreen(tasks, coins)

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
                                        clearAllRoomImages(context)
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
                                        for (i in tasks.indices) {
                                            tasks[i] = tasks[i].copy(done = false)
                                        }
                                        prefs.edit()
                                            .putInt("coins", 120)
                                            .putStringSet("completed_tasks", emptySet())
                                            .apply()
                                        Toast.makeText(context, "Прогресс сброшен", Toast.LENGTH_SHORT).show()
                                    },
                                    onBack = { showSettings = false }
                                )
                            } else {
                                ProfileScreen(
                                    userName = userName,
                                    coins = coins,
                                    themeMode = themeMode,
                                    onOpenSettings = { showSettings = true }
                                )
                            }
                        }
                    }
                }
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

// ---------------- Главная ----------------

@Composable
fun HomeScreen(
    date: LocalDate,
    onDate: (LocalDate) -> Unit,
    tasks: List<Quest>,
    coins: Int,
    showHints: Boolean,
    onToggle: (Quest) -> Unit
) {
    val palette = LocalAppPalette.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("LifeQuest", color = palette.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Твой день под контролем", color = palette.ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            Surface(color = palette.surfaceSoft, shape = RoundedCornerShape(16.dp)) {
                Text("✦ $coins", Modifier.padding(horizontal = 13.dp, vertical = 9.dp), color = palette.accent, fontWeight = FontWeight.Bold)
            }
        }
        Panel {
            Text(
                date.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale("ru"))
                    .replaceFirstChar { it.uppercase() } + " ${date.year}",
                color = palette.ink,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                (-3..3).forEach { offset ->
                    val d = date.plusDays(offset.toLong())
                    val chosen = d == date
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (chosen) palette.accent else Color.Transparent)
                            .clickable { onDate(d) }
                            .padding(horizontal = 9.dp, vertical = 8.dp)
                    ) {
                        Text(
                            d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale("ru")).take(2),
                            color = if (chosen) Color.White else palette.muted,
                            fontSize = 11.sp
                        )
                        Text(
                            "${d.dayOfMonth}",
                            color = if (chosen) Color.White else palette.ink,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        Panel {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Задачи на день", color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("${tasks.count { it.done }}/${tasks.size}", color = palette.accent, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            tasks.forEach { q ->
                Row(
                    Modifier.fillMaxWidth().clickable { onToggle(q) }.padding(vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(25.dp).clip(CircleShape)
                            .background(if (q.done) palette.green else palette.surfaceSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        if (q.done) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(17.dp))
                    }
                    Column(Modifier.weight(1f).padding(start = 11.dp)) {
                        Text(q.title, color = if (q.done) palette.muted else palette.ink, fontWeight = FontWeight.SemiBold)
                        Text(q.detail, color = palette.muted, fontSize = 12.sp)
                    }
                    Text("+${q.reward}", color = palette.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                HorizontalDivider(color = palette.divider)
            }
            if (showHints) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "Нажми на задачу, чтобы отметить выполнение и получить монеты.",
                    color = palette.muted,
                    fontSize = 11.sp
                )
            }
        }
        Panel {
            Text("Твой фокус", fontWeight = FontWeight.Bold, color = palette.ink, fontSize = 17.sp)
            Text(
                "Пока расписание заполняется вручную. Позже его сможет составлять ИИ-агент.",
                color = palette.muted,
                fontSize = 13.sp
            )
        }
        Spacer(Modifier.height(10.dp))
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

    // Подгружаем сохранённые PNG-файлы из памяти устройства
    val imageFileNames = items.filter { it.type == "image" }.map { it.value }.distinct()
    LaunchedEffect(imageFileNames, resetVersion) {
        imageFileNames.forEach { fileName ->
            if (!bitmapCache.containsKey(fileName)) {
                val loaded = withContext(Dispatchers.IO) { loadRoomBitmap(context, fileName) }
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
                val fileName = withContext(Dispatchers.IO) { importGalleryImage(context, uri) }
                if (fileName != null) {
                    val bmp = withContext(Dispatchers.IO) { loadRoomBitmap(context, fileName) }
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
        // Компактная шапка комнаты
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Комната: $userName", color = palette.ink, fontSize = 21.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

        // Интерактивное полотно комнаты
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
                // Фон комнаты: стены, окно, плинтус, пол, ковёр
                RoomBackdropCanvas(wallpaper = wallpaper, modifier = Modifier.fillMaxSize())

                // Все предметы в порядке слоёв (zIndex)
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

                // Небольшой бейдж при включённой блокировке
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

        // Нижняя панель действий / управления выбранным предметом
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
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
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
                                    deleteRoomImageFile(context, removed.value)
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

        // Стена
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(wallpaper.wallTop, wallpaper.wallBottom),
                startY = 0f,
                endY = wallBottom
            ),
            topLeft = Offset.Zero,
            size = Size(w, wallBottom)
        )

        // Окно по центру стены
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
            // Луна и звёзды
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
                drawCircle(color = Color(0xFFFFFFFF).copy(alpha = 0.85f), radius = 2.dp.toPx(), center = pt)
            }
        } else {
            // Мягкое облако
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

        // Переплёт окна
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
        // Подоконник
        drawRoundRect(
            color = wallpaper.windowFrame,
            topLeft = Offset(winLeft - framePad * 1.6f, winTop + winH + framePad * 0.4f),
            size = Size(winW + framePad * 3.2f, 9.dp.toPx()),
            cornerRadius = CornerRadius(4.dp.toPx())
        )

        // Плинтус
        val baseH = 12.dp.toPx()
        drawRect(
            color = wallpaper.baseboard,
            topLeft = Offset(0f, wallBottom - baseH),
            size = Size(w, baseH)
        )

        // Пол
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(wallpaper.floorTop, wallpaper.floorBottom),
                startY = wallBottom,
                endY = h
            ),
            topLeft = Offset(0f, wallBottom),
            size = Size(w, h - wallBottom)
        )

        // Лёгкие линии досок на полу
        val lineColor = Color.Black.copy(alpha = if (wallpaper.isNight) 0.18f else 0.08f)
        listOf(0.18f, 0.38f, 0.62f, 0.84f).forEach { frac ->
            val y = wallBottom + (h - wallBottom) * frac
            drawLine(lineColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
        }

        // Уютный ковёр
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
                        Row(
                            Modifier.size(width = 48.dp, height = 34.dp).clip(RoundedCornerShape(8.dp))
                        ) {
                            Box(Modifier.weight(1f).fillMaxHeight().background(wp.wallTop))
                            Box(Modifier.weight(1f).fillMaxHeight().background(wp.floorTop))
                            Box(Modifier.weight(0.6f).fillMaxHeight().background(wp.rugOuter))
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(wp.name, color = palette.ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        if (active) {
                            Icon(Icons.Default.Check, null, tint = palette.accent)
                        }
                    }
                }
            }
        }
    }
}

// ---------------- Прогресс ----------------

@Composable
fun ProgressScreen(tasks: List<Quest>, coins: Int) {
    val palette = LocalAppPalette.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header("Прогресс", "Маленькие шаги складываются в результат")
        Panel {
            Text("✦ $coins", color = palette.accent, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Текущий баланс монет", color = palette.muted)
        }
        Panel {
            Text("Сегодня", color = palette.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            val done = tasks.count { it.done }
            LinearProgressIndicator(
                progress = { if (tasks.isEmpty()) 0f else done.toFloat() / tasks.size },
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                color = palette.accent,
                trackColor = palette.surfaceSoft
            )
            Text("Выполнено $done из ${tasks.size} задач", color = palette.muted)
        }
        Panel {
            Text("Достижения", color = palette.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            val firstDone = tasks.any { it.done }
            Text(
                if (firstDone) "🏅 Первые шаги — получено!"
                else "🏅 Первые шаги — появится после выполнения первой задачи",
                color = if (firstDone) palette.green else palette.muted,
                fontSize = 13.sp
            )
        }
        Spacer(Modifier.height(10.dp))
    }
}

// ---------------- Профиль ----------------

@Composable
fun ProfileScreen(
    userName: String,
    coins: Int,
    themeMode: String,
    onOpenSettings: () -> Unit
) {
    val palette = LocalAppPalette.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Профиль", fontSize = 27.sp, fontWeight = FontWeight.Bold, color = palette.ink)
                Text("Аккаунт и подключения", color = palette.muted, fontSize = 13.sp)
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Default.Settings, contentDescription = "Настройки", tint = palette.accent)
            }
        }
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(54.dp).clip(CircleShape).background(palette.surfaceSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        userName.take(1).uppercase(),
                        color = palette.accent,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(userName, color = palette.ink, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Text("Уровень 1 · Баланс $coins ✦", color = palette.muted, fontSize = 13.sp)
                }
            }
        }
        Panel {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onOpenSettings() }
                    .padding(vertical = 4.dp),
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
                    Text("Тема: ${themeLabel(themeMode)} · имя · комната · сброс", color = palette.muted, fontSize = 12.sp)
                }
                Icon(Icons.Default.ChevronRight, null, tint = palette.muted)
            }
        }
        Panel {
            Text("Подключения", color = palette.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(Modifier.height(4.dp))
            SettingRow("Дневник.ру", "Не подключён")
            SettingRow("УМСКУЛ", "Не подключён")
            SettingRow("Локальный ИИ на ноутбуке", "Не подключён")
        }
        Panel {
            Text("О приложении", color = palette.ink, fontWeight = FontWeight.Bold)
            Text(
                "LifeQuest 0.2 · все задачи, монеты, настройки темы и предметы комнаты сохраняются локально на устройстве.",
                color = palette.muted,
                fontSize = 13.sp
            )
        }
        Spacer(Modifier.height(10.dp))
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
        // Шапка с кнопкой «Назад»
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = palette.ink)
            }
            Text("Настройки", fontSize = 23.sp, fontWeight = FontWeight.Bold, color = palette.ink)
        }

        // Оформление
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

        // Профиль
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

        // Поведение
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
                subtitle = "Лёгкая вибрация при отметке задач и действиях в комнате",
                checked = hapticsEnabled,
                onCheckedChange = onHapticsChange
            )
        }

        // Управление данными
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
                    Text("Удалит загруженные из галереи вещи и вернёт стартовую мебель", color = palette.muted, fontSize = 12.sp)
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
                    Text("Сбросить задачи и монеты", color = palette.danger, fontWeight = FontWeight.Medium)
                    Text("Вернёт 120 монет и снимет все отметки выполнения", color = palette.muted, fontSize = 12.sp)
                }
            }
        }

        // О версии
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Info, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("LifeQuest 0.2", color = palette.ink, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Данные приложения хранятся только на этом телефоне.",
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
            text = { Text("Все импортированные из галереи картинки и текущая расстановка будут удалены. Вернётся стартовая мебель.") },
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
            text = { Text("Баланс станет 120 монет, а все отметки с задач на сегодня будут сняты.") },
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
