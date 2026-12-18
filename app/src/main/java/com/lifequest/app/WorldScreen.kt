package com.lifequest.app

import android.content.Context
import android.content.SharedPreferences
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalTime
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

// ---------------- Модели 2.5D-мира ----------------

data class RoomItem(
    val id: String,
    val type: String, // "emoji", "image", "note"
    val value: String,
    val label: String,
    val xFraction: Float,
    val yFraction: Float,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val flipped: Boolean = false,
    val zIndex: Int = 0,
    val frameStyle: Int = 0, // 0=нет, 1=постер, 2=круг, 3=сердце, 4=облако, 5=арка, 6=поляроид
    val caption: String = "",
    val noteColorHex: Long = 0xFFFFF3B0L
)

data class RoomMeta(val id: String, val name: String, val emoji: String, val defaultWallpaper: String)

internal val RoomList = listOf(
    RoomMeta("bedroom", "Лофт", "🏙️", "dark_loft"),
    RoomMeta("workshop", "Студия", "🛠️", "glass_studio"),
    RoomMeta("kitchen", "Улица", "🌃", "sunset_city")
)

data class RoomState(
    val id: String,
    val wallpaperId: String,
    val lightsDimmed: Boolean,
    val items: List<RoomItem>,
    val customBgFile: String? = null,
    val bgOffsetX: Float = 0f,
    val bgOffsetY: Float = 0f,
    val bgScale: Float = 1.08f,
    val bgRotation: Float = 0f
)

data class RoomWallpaper(
    val id: String,
    val name: String,
    val wallTop: Color,
    val wallBottom: Color,
    val floorTop: Color,
    val floorBottom: Color,
    val accentTrim: Color,
    val rugOuter: Color,
    val rugInner: Color,
    val style: String
)

internal val RoomWallpapers = listOf(
    RoomWallpaper(
        id = "dark_loft",
        name = "Тёмный лофт",
        wallTop = Color(0xFF1A1822),
        wallBottom = Color(0xFF282433),
        floorTop = Color(0xFF3A2D26),
        floorBottom = Color(0xFF231A16),
        accentTrim = Color(0xFF121017),
        rugOuter = Color(0xFF3E3845),
        rugInner = Color(0xFF4B4554),
        style = "dark_loft"
    ),
    RoomWallpaper(
        id = "glass_studio",
        name = "Стеклянная студия",
        wallTop = Color(0xFF242126),
        wallBottom = Color(0xFF332E36),
        floorTop = Color(0xFF4E3D31),
        floorBottom = Color(0xFF31261E),
        accentTrim = Color(0xFF17151A),
        rugOuter = Color(0xFFCEC6BC),
        rugInner = Color(0xFFDDD6CD),
        style = "glass_studio"
    ),
    RoomWallpaper(
        id = "sunset_city",
        name = "Закат в городе",
        wallTop = Color(0xFFFFB76B),
        wallBottom = Color(0xFFFFE29A),
        floorTop = Color(0xFFC87D44),
        floorBottom = Color(0xFF8C4A27),
        accentTrim = Color(0xFF4A2516),
        rugOuter = Color(0xFF6B351D),
        rugInner = Color(0xFF874627),
        style = "sunset_city"
    ),
    RoomWallpaper(
        id = "night_street",
        name = "Ночной проспект",
        wallTop = Color(0xFF0E1324),
        wallBottom = Color(0xFF1D243B),
        floorTop = Color(0xFF2C232A),
        floorBottom = Color(0xFF191318),
        accentTrim = Color(0xFF0B0E18),
        rugOuter = Color(0xFF283148),
        rugInner = Color(0xFF384463),
        style = "night_street"
    )
)

data class CatalogProp(val emoji: String, val label: String, val category: String)

private val RoomCatalog = listOf(
    CatalogProp("🛏️", "Кровать", "Мебель"),
    CatalogProp("🛋️", "Диван", "Мебель"),
    CatalogProp("🪑", "Кресло", "Мебель"),
    CatalogProp("🪞", "Зеркало", "Мебель"),
    CatalogProp("🚪", "Дверь", "Мебель"),
    CatalogProp("🕰️", "Часы", "Мебель"),
    CatalogProp("📦", "Коробка", "Мебель"),
    CatalogProp("💡", "Лампа", "Свет"),
    CatalogProp("✨", "Гирлянда", "Свет"),
    CatalogProp("🌙", "Ночник", "Свет"),
    CatalogProp("🕯️", "Свеча", "Свет"),
    CatalogProp("🪴", "Растение", "Декор"),
    CatalogProp("🌵", "Кактус", "Декор"),
    CatalogProp("🌸", "Цветы", "Декор"),
    CatalogProp("🖼️", "Картина", "Декор"),
    CatalogProp("🎀", "Бант", "Декор"),
    CatalogProp("🧸", "Мишка", "Декор"),
    CatalogProp("💻", "Ноутбук", "Хобби"),
    CatalogProp("🎧", "Наушники", "Хобби"),
    CatalogProp("📚", "Книги", "Хобби"),
    CatalogProp("🎸", "Гитара", "Хобби"),
    CatalogProp("🎨", "Палитра", "Хобби"),
    CatalogProp("📷", "Камера", "Хобби"),
    CatalogProp("🚗", "Машинка", "Хобби"),
    CatalogProp("🤖", "Робот", "Хобби"),
    CatalogProp("🎮", "Геймпад", "Хобби"),
    CatalogProp("🔧", "Инструмент", "Хобби"),
    CatalogProp("☕", "Кофе", "Еда"),
    CatalogProp("🍵", "Чай", "Еда"),
    CatalogProp("🍰", "Торт", "Еда"),
    CatalogProp("🍕", "Пицца", "Еда"),
    CatalogProp("🍜", "Рамен", "Еда"),
    CatalogProp("🥐", "Круассан", "Еда"),
    CatalogProp("🐈", "Кот", "Питомцы"),
    CatalogProp("🐕", "Пёс", "Питомцы"),
    CatalogProp("🐇", "Зайка", "Питомцы"),
    CatalogProp("🐟", "Рыбка", "Питомцы"),
    CatalogProp("🐹", "Хомяк", "Питомцы")
)

private val LightEmojis = setOf("💡", "✨", "🌙", "🕯️", "🪔")

private val PetReactions = mapOf(
    "🐈" to listOf("Мур~ ❤️", "Мяу! ✨", "Погладь ещё~"),
    "🐕" to listOf("Гав! ❤️", "Хвост виляет!", "Друг! ✨"),
    "🐇" to listOf("Прыг-скок! 🥕", "Фыр-фыр ❤️", "Ушки вверх!"),
    "🐟" to listOf("Бульк~ 🫧", "Плюх! ✨", "Блеск!"),
    "🐹" to listOf("Хрум-хрум 🌻", "Пи-пи! ❤️", "Щёчки полны!")
)

private val NoteColors = listOf(
    0xFFFFF3B0L,
    0xFFFFD6E8L,
    0xFFD3F4E2L,
    0xFFE5DCFFL,
    0xFFD4ECFFL
)

// ---------------- Фигурные формы для фото ----------------

private val HeartShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    moveTo(w * 0.5f, h * 0.92f)
    cubicTo(w * 0.08f, h * 0.65f, w * 0.02f, h * 0.25f, w * 0.28f, h * 0.14f)
    cubicTo(w * 0.42f, h * 0.08f, w * 0.5f, h * 0.20f, w * 0.5f, h * 0.28f)
    cubicTo(w * 0.5f, h * 0.20f, w * 0.58f, h * 0.08f, w * 0.72f, h * 0.14f)
    cubicTo(w * 0.98f, h * 0.25f, w * 0.92f, h * 0.65f, w * 0.5f, h * 0.92f)
    close()
}

private val CloudShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    addOval(Rect(w * 0.06f, h * 0.36f, w * 0.46f, h * 0.84f))
    addOval(Rect(w * 0.24f, h * 0.14f, w * 0.74f, h * 0.72f))
    addOval(Rect(w * 0.52f, h * 0.34f, w * 0.94f, h * 0.84f))
    addRect(Rect(w * 0.22f, h * 0.52f, w * 0.78f, h * 0.84f))
}

private val ArchPhotoShape = RoundedCornerShape(
    topStartPercent = 50,
    topEndPercent = 50,
    bottomStartPercent = 10,
    bottomEndPercent = 10
)

private fun frameStyleLabel(style: Int): String = when (style) {
    1 -> "Постер"
    2 -> "Круг"
    3 -> "Сердце"
    4 -> "Облако"
    5 -> "Арка"
    6 -> "Поляроид"
    else -> "Без рамки"
}

// ---------------- Стартовые сцены и сохранение ----------------

internal fun defaultRoomItemsFor(roomId: String): List<RoomItem> = when (roomId) {
    "workshop" -> listOf(
        RoomItem("ws_lamp", "emoji", "💡", "Лампа", 0.50f, 0.22f, scale = 1.0f, zIndex = 1),
        RoomItem("ws_laptop", "emoji", "💻", "Ноутбук", 0.32f, 0.72f, scale = 1.25f, zIndex = 2),
        RoomItem("ws_robot", "emoji", "🤖", "Робот", 0.74f, 0.74f, scale = 1.15f, zIndex = 3),
        RoomItem("ws_car", "emoji", "🚗", "Машинка", 0.53f, 0.84f, scale = 1.15f, zIndex = 4)
    )
    "kitchen" -> listOf(
        RoomItem("kt_light", "emoji", "✨", "Гирлянда", 0.50f, 0.24f, scale = 1.2f, zIndex = 1),
        RoomItem("kt_coffee", "emoji", "☕", "Кофе", 0.28f, 0.76f, scale = 1.1f, zIndex = 2),
        RoomItem("kt_cat", "emoji", "🐈", "Кот", 0.68f, 0.84f, scale = 1.0f, zIndex = 3)
    )
    else -> listOf(
        RoomItem("def_sofa", "emoji", "🛋️", "Диван", 0.44f, 0.72f, scale = 1.65f, zIndex = 1),
        RoomItem("def_plant", "emoji", "🪴", "Растение", 0.14f, 0.68f, scale = 1.35f, zIndex = 2),
        RoomItem("def_books", "emoji", "📚", "Книги", 0.82f, 0.74f, scale = 1.1f, zIndex = 3),
        RoomItem("def_cat", "emoji", "🐈", "Кот", 0.62f, 0.86f, scale = 0.95f, zIndex = 4)
    )
}

internal fun defaultRoomStates(): Map<String, RoomState> = RoomList.associate { meta ->
    meta.id to RoomState(
        id = meta.id,
        wallpaperId = meta.defaultWallpaper,
        lightsDimmed = false,
        items = defaultRoomItemsFor(meta.id)
    )
}

private fun roomItemToJson(item: RoomItem): JSONObject = JSONObject().apply {
    put("id", item.id)
    put("type", item.type)
    put("value", item.value)
    put("label", item.label)
    put("x", item.xFraction.toDouble())
    put("y", item.yFraction.toDouble())
    put("scale", item.scale.toDouble())
    put("rot", item.rotation.toDouble())
    put("flipped", item.flipped)
    put("z", item.zIndex)
    put("frame", item.frameStyle)
    put("caption", item.caption)
    put("noteColor", item.noteColorHex)
}

private fun roomItemFromJson(obj: JSONObject, fallbackZ: Int): RoomItem? {
    val type = obj.optString("type", "emoji")
    if (type !in setOf("emoji", "image", "note")) return null
    return RoomItem(
        id = obj.optString("id", UUID.randomUUID().toString().take(8)),
        type = type,
        value = obj.optString("value", "✨"),
        label = obj.optString("label", "Предмет"),
        xFraction = obj.optDouble("x", 0.5).toFloat().coerceIn(0.05f, 0.95f),
        yFraction = obj.optDouble("y", 0.65).toFloat().coerceIn(0.06f, 0.95f),
        scale = obj.optDouble("scale", 1.0).toFloat().coerceIn(0.4f, 2.8f),
        rotation = obj.optDouble("rot", 0.0).toFloat(),
        flipped = obj.optBoolean("flipped", false),
        zIndex = obj.optInt("z", fallbackZ),
        frameStyle = obj.optInt("frame", 0).coerceIn(0, 6),
        caption = obj.optString("caption", ""),
        noteColorHex = obj.optLong("noteColor", 0xFFFFF3B0L)
    )
}

internal fun saveRoomStates(prefs: SharedPreferences, states: Map<String, RoomState>) {
    val root = JSONObject()
    states.forEach { (roomId, state) ->
        val roomObj = JSONObject()
        roomObj.put("wallpaper", state.wallpaperId)
        roomObj.put("dimmed", state.lightsDimmed)
        if (state.customBgFile != null) roomObj.put("customBg", state.customBgFile)
        roomObj.put("bgX", state.bgOffsetX.toDouble())
        roomObj.put("bgY", state.bgOffsetY.toDouble())
        roomObj.put("bgScale", state.bgScale.toDouble())
        roomObj.put("bgRot", state.bgRotation.toDouble())
        val arr = JSONArray()
        state.items.forEach { arr.put(roomItemToJson(it)) }
        roomObj.put("items", arr)
        root.put(roomId, roomObj)
    }
    prefs.edit().putString("room_states_25d_json", root.toString()).apply()
}

internal fun loadRoomStates(prefs: SharedPreferences): Map<String, RoomState> {
    val raw = prefs.getString("room_states_25d_json", null)
    if (raw == null) {
        val defaults = defaultRoomStates()
        saveRoomStates(prefs, defaults)
        return defaults
    }
    return try {
        val root = JSONObject(raw)
        val result = mutableMapOf<String, RoomState>()
        RoomList.forEach { meta ->
            val roomObj = root.optJSONObject(meta.id)
            if (roomObj != null) {
                val rawWp = roomObj.optString("wallpaper", meta.defaultWallpaper)
                val wp = if (RoomWallpapers.any { it.id == rawWp }) rawWp else meta.defaultWallpaper
                val dimmed = roomObj.optBoolean("dimmed", false)
                val customBg = roomObj.optString("customBg", "").takeIf { it.isNotBlank() }
                val bgX = roomObj.optDouble("bgX", 0.0).toFloat().coerceIn(-0.6f, 0.6f)
                val bgY = roomObj.optDouble("bgY", 0.0).toFloat().coerceIn(-0.6f, 0.6f)
                val bgScale = roomObj.optDouble("bgScale", 1.08).toFloat().coerceIn(0.8f, 3.0f)
                val bgRot = roomObj.optDouble("bgRot", 0.0).toFloat()
                val arr = roomObj.optJSONArray("items")
                val list = mutableListOf<RoomItem>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        roomItemFromJson(arr.getJSONObject(i), i)?.let { list.add(it) }
                    }
                }
                result[meta.id] = RoomState(meta.id, wp, dimmed, list, customBg, bgX, bgY, bgScale, bgRot)
            } else {
                result[meta.id] = RoomState(meta.id, meta.defaultWallpaper, false, defaultRoomItemsFor(meta.id))
            }
        }
        result
    } catch (_: Exception) {
        defaultRoomStates()
    }
}

private fun loadBgLibrary(prefs: SharedPreferences): List<String> {
    val raw = prefs.getString("bg_library_json", null) ?: return emptyList()
    return try {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val s = arr.optString(i)
                if (s.isNotBlank() && s !in this) add(s)
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun saveBgLibrary(prefs: SharedPreferences, files: List<String>) {
    val arr = JSONArray()
    files.distinct().forEach { arr.put(it) }
    prefs.edit().putString("bg_library_json", arr.toString()).apply()
}

// Расчёт 2.5D-перспективы: чем ниже предмет на экране, тем он ближе к камере
private fun depthScaleFor(yFraction: Float, depthEnabled: Boolean): Float {
    if (!depthEnabled) return 1f
    val t = ((yFraction - 0.25f) / 0.70f).coerceIn(0f, 1f)
    return 0.76f + t * 0.42f // от 0.76x вдали до 1.18x на переднем плане
}

private fun roomItemBaseDp(item: RoomItem, depthEnabled: Boolean): Float {
    val base = when (item.type) {
        "image" -> if (item.frameStyle == 6) 104f * item.scale else 92f * item.scale
        "note" -> 86f * item.scale
        else -> 54f * item.scale
    }
    return base * depthScaleFor(item.yFraction, depthEnabled)
}

// ---------------- Экран 2.5D-мира (параллакс, глубина, редактор фона как в ChibiChu) ----------------

@Composable
fun WorldScreen(
    userName: String,
    diamondsHundredths: Int,
    roomStates: MutableMap<String, RoomState>,
    currentRoomId: String,
    onSelectRoom: (String) -> Unit,
    liveWindowEnabled: Boolean,
    onToggleLiveWindow: (Boolean) -> Unit,
    showHints: Boolean,
    hapticsEnabled: Boolean,
    resetVersion: Int,
    onGalleryItemAdded: () -> Unit,
    onPersistRooms: () -> Unit
) {
    val palette = LocalAppPalette.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("lifequest_data", Context.MODE_PRIVATE) }

    val currentRoom = roomStates[currentRoomId]
        ?: RoomState(currentRoomId, "dark_loft", false, defaultRoomItemsFor(currentRoomId))
    val items = currentRoom.items

    var selectedId by remember(currentRoomId) { mutableStateOf<String?>(null) }
    var locked by remember { mutableStateOf(false) }
    var editBgMode by remember(currentRoomId) { mutableStateOf(false) }
    var parallaxEnabled by remember { mutableStateOf(true) }
    var depthEnabled by remember { mutableStateOf(true) }

    var showCatalog by remember { mutableStateOf(false) }
    var showWallpapers by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var editingNoteItem by remember { mutableStateOf<RoomItem?>(null) }
    var editingCaptionItem by remember { mutableStateOf<RoomItem?>(null) }

    val bgLibrary = remember { mutableStateListOf<String>().apply { addAll(loadBgLibrary(prefs)) } }

    // Плавный наклон телефона (акселерометр) для 2.5D-параллакса
    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }

    DisposableEffect(parallaxEnabled) {
        if (!parallaxEnabled) {
            tiltX = 0f
            tiltY = 0f
            onDispose { }
        } else {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val sensor = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY)
                ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            if (sm != null && sensor != null) {
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        // Нормализуем наклон в диапазон [-1, 1] и сглаживаем
                        val rawX = (event.values[0] / 5.5f).coerceIn(-1f, 1f)
                        val rawY = ((event.values[1] - 5.5f) / 5.5f).coerceIn(-1f, 1f)
                        tiltX += (rawX - tiltX) * 0.14f
                        tiltY += (rawY - tiltY) * 0.14f
                    }
                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
                }
                sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
                onDispose { sm.unregisterListener(listener) }
            } else {
                onDispose { }
            }
        }
    }

    var petBubble by remember(currentRoomId) { mutableStateOf<Pair<String, String>?>(null) }
    var petBubbleTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(petBubbleTick) {
        if (petBubble != null) {
            delay(1800L)
            petBubble = null
        }
    }

    val bitmapCache = remember { mutableStateMapOf<String, ImageBitmap>() }
    val bgBitmapCache = remember { mutableStateMapOf<String, ImageBitmap>() }

    LaunchedEffect(resetVersion) {
        if (resetVersion > 0) {
            selectedId = null
            editBgMode = false
            petBubble = null
            bitmapCache.clear()
            bgBitmapCache.clear()
        }
    }

    val allImageNames = roomStates.values.flatMap { it.items }.filter { it.type == "image" }.map { it.value }.distinct()
    LaunchedEffect(allImageNames, resetVersion) {
        allImageNames.forEach { fileName ->
            if (!bitmapCache.containsKey(fileName)) {
                val loaded = withContext(Dispatchers.IO) { loadBitmapFromDir(context, "room_items", fileName) }
                if (loaded != null) bitmapCache[fileName] = loaded
            }
        }
    }

    val allBgNames = (roomStates.values.mapNotNull { it.customBgFile } + bgLibrary).distinct()
    LaunchedEffect(allBgNames, resetVersion) {
        allBgNames.forEach { fileName ->
            if (!bgBitmapCache.containsKey(fileName)) {
                val loaded = withContext(Dispatchers.IO) { loadBitmapFromDir(context, "room_items", fileName) }
                if (loaded != null) bgBitmapCache[fileName] = loaded
            }
        }
    }

    fun updateCurrentRoom(transform: (RoomState) -> RoomState, persist: Boolean = true) {
        val base = roomStates[currentRoomId] ?: currentRoom
        roomStates[currentRoomId] = transform(base)
        if (persist) onPersistRooms()
    }

    // Загрузка вещи из галереи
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
                        yFraction = 0.65f,
                        scale = 1.0f,
                        zIndex = nextZ,
                        frameStyle = 0
                    )
                    updateCurrentRoom({ it.copy(items = it.items + newItem) })
                    selectedId = newItem.id
                    editBgMode = false
                    locked = false
                    onGalleryItemAdded()
                    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    Toast.makeText(context, "Вещь добавлена в сцену", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Не удалось загрузить картинку", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Загрузка фона в библиотеку фонов (как в ChibiChu)
    val bgPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val fileName = withContext(Dispatchers.IO) {
                    importBitmapToDir(context, uri, "room_items", "bg", 1440)
                }
                if (fileName != null) {
                    val bmp = withContext(Dispatchers.IO) { loadBitmapFromDir(context, "room_items", fileName) }
                    if (bmp != null) bgBitmapCache[fileName] = bmp
                    if (fileName !in bgLibrary) {
                        bgLibrary.add(0, fileName)
                        saveBgLibrary(prefs, bgLibrary)
                    }
                    updateCurrentRoom({
                        it.copy(
                            customBgFile = fileName,
                            bgOffsetX = 0f,
                            bgOffsetY = 0f,
                            bgScale = 1.08f,
                            bgRotation = 0f
                        )
                    })
                    selectedId = null
                    editBgMode = true
                    locked = false
                    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    Toast.makeText(context, "Фон сохранён! Подгони его пальцами и нажми «Готово»", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Не удалось загрузить фон", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val wallpaper = RoomWallpapers.find { it.id == currentRoom.wallpaperId } ?: RoomWallpapers.first()
    val customBgBitmap = currentRoom.customBgFile?.let { bgBitmapCache[it] }
    val selectedItem = items.find { it.id == selectedId }
    val totalThingsCount = roomStates.values.sumOf { it.items.size }
    val currentHour = remember { LocalTime.now().hour }

    Column(Modifier.fillMaxSize()) {
        // Шапка
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "2.5D-Мир: $userName",
                    color = palette.ink,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Вещей: $totalThingsCount · ${formatDiamonds(diamondsHundredths)} 💎",
                    color = palette.muted,
                    fontSize = 11.sp
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Вкл/выкл 2.5D-параллакс
                IconButton(
                    onClick = {
                        parallaxEnabled = !parallaxEnabled
                        Toast.makeText(
                            context,
                            if (parallaxEnabled) "2.5D-параллакс включён" else "Параллакс выключен",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ViewInAr,
                        contentDescription = "2.5D параллакс",
                        tint = if (parallaxEnabled) palette.accent else palette.muted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = {
                        onToggleLiveWindow(!liveWindowEnabled)
                        Toast.makeText(
                            context,
                            if (!liveWindowEnabled) "Живое небо включено" else "Небо по стилю локации",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (liveWindowEnabled) Icons.Default.WbSunny else Icons.Default.NightsStay,
                        contentDescription = "Живое небо",
                        tint = if (liveWindowEnabled) palette.accent else palette.muted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = {
                        updateCurrentRoom({ it.copy(lightsDimmed = !it.lightsDimmed) })
                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lightbulb,
                        contentDescription = "Свет",
                        tint = if (currentRoom.lightsDimmed) Color(0xFFFFD56B) else palette.muted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = {
                        locked = !locked
                        if (locked) {
                            selectedId = null
                            editBgMode = false
                        }
                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (locked) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = if (locked) "Разблокировать" else "Заблокировать",
                        tint = if (locked) palette.danger else palette.muted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Переключатель локаций
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RoomList.forEach { meta ->
                val active = meta.id == currentRoomId
                Surface(
                    onClick = { onSelectRoom(meta.id) },
                    color = if (active) palette.accent else palette.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (active) palette.accent else palette.divider),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        Modifier.padding(vertical = 7.dp, horizontal = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(meta.emoji, fontSize = 13.sp)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            meta.name,
                            color = if (active) Color.White else palette.ink,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (showHints && !locked && selectedItem == null && !editBgMode) {
            Text(
                text = "Наклоняй телефон для 2.5D-объёма · ближе к низу — крупнее · в «Фон» можно настроить свою картинку.",
                color = palette.muted,
                fontSize = 10.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
            )
        }

        // Горизонтальная 2.5D-сцена 4:3
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            val targetW = minOf(maxWidth, maxHeight * 4f / 3f)
            val targetH = targetW * 3f / 4f
            val roomWPx = with(density) { targetW.toPx() }
            val roomHPx = with(density) { targetH.toPx() }

            val latestItems by rememberUpdatedState(items)
            val latestLocked by rememberUpdatedState(locked)
            val latestEditBg by rememberUpdatedState(editBgMode)
            val latestSelectedId by rememberUpdatedState(selectedId)
            val latestHapticsEnabled by rememberUpdatedState(hapticsEnabled)
            val latestDepthEnabled by rememberUpdatedState(depthEnabled)

            fun hitTest(pos: Offset): RoomItem? {
                return latestItems
                    .sortedByDescending { it.zIndex }
                    .firstOrNull { item ->
                        val cx = item.xFraction * roomWPx
                        val cy = item.yFraction * roomHPx
                        val half = maxOf(
                            with(density) { roomItemBaseDp(item, latestDepthEnabled).dp.toPx() } / 2f,
                            with(density) { 26.dp.toPx() }
                        )
                        abs(pos.x - cx) <= half && abs(pos.y - cy) <= half
                    }
            }

            Box(
                modifier = Modifier
                    .size(width = targetW, height = targetH)
                    .graphicsLayer {
                        if (parallaxEnabled && !editBgMode) {
                            rotationY = tiltX * 4.5f
                            rotationX = -tiltY * 3.5f
                            cameraDistance = 14f * density.density
                        }
                    }
                    .clip(RoundedCornerShape(22.dp))
                    .border(
                        width = if (editBgMode) 2.5.dp else 1.5.dp,
                        color = if (editBgMode) palette.accent else palette.divider,
                        shape = RoundedCornerShape(22.dp)
                    )
                    .pointerInput(currentRoomId, roomWPx, roomHPx) {
                        awaitEachGesture {
                            val firstDown = awaitFirstDown(requireUnconsumed = false)
                            val downPos = firstDown.position

                            // Режим настройки фона (как в ChibiChu): 1 или 2 пальца двигают/зумят/крутят фон
                            if (latestEditBg && !latestLocked) {
                                var bgChanged = false
                                do {
                                    val event = awaitPointerEvent()
                                    val pressedCount = event.changes.count { it.pressed }
                                    if (pressedCount >= 1) {
                                        val pan = event.calculatePan()
                                        val zoom = if (pressedCount >= 2) event.calculateZoom() else 1f
                                        val rot = if (pressedCount >= 2) event.calculateRotation() else 0f
                                        if (pan != Offset.Zero || zoom != 1f || rot != 0f) {
                                            bgChanged = true
                                            updateCurrentRoom({ st ->
                                                st.copy(
                                                    bgOffsetX = (st.bgOffsetX + pan.x / roomWPx).coerceIn(-0.6f, 0.6f),
                                                    bgOffsetY = (st.bgOffsetY + pan.y / roomHPx).coerceIn(-0.6f, 0.6f),
                                                    bgScale = (st.bgScale * zoom).coerceIn(0.8f, 3.0f),
                                                    bgRotation = (st.bgRotation + rot) % 360f
                                                )
                                            }, persist = false)
                                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                                if (bgChanged) onPersistRooms()
                                return@awaitEachGesture
                            }

                            val hitOnDown = hitTest(downPos)
                            var activeId: String? = if (!latestLocked) (hitOnDown?.id ?: latestSelectedId) else null
                            var moved = false
                            var usedMultiTouch = false
                            var totalMove = 0f

                            do {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount >= 2 && !latestLocked) {
                                    usedMultiTouch = true
                                    moved = true
                                    val centroid = event.calculateCentroid(useCurrent = false)
                                    val targetId = latestSelectedId ?: hitTest(centroid)?.id ?: activeId
                                    if (targetId != null) {
                                        selectedId = targetId
                                        activeId = targetId
                                        val zoom = event.calculateZoom()
                                        val rot = event.calculateRotation()
                                        val pan = event.calculatePan()
                                        if (zoom != 1f || rot != 0f || pan != Offset.Zero) {
                                            updateCurrentRoom({ state ->
                                                val list = state.items.toMutableList()
                                                val idx = list.indexOfFirst { it.id == targetId }
                                                if (idx != -1) {
                                                    val it = list[idx]
                                                    list[idx] = it.copy(
                                                        xFraction = (it.xFraction + pan.x / roomWPx).coerceIn(0.05f, 0.95f),
                                                        yFraction = (it.yFraction + pan.y / roomHPx).coerceIn(0.06f, 0.95f),
                                                        scale = (it.scale * zoom).coerceIn(0.4f, 2.8f),
                                                        rotation = (it.rotation + rot) % 360f
                                                    )
                                                }
                                                state.copy(items = list)
                                            }, persist = false)
                                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                                        }
                                    }
                                } else if (pressedCount == 1 && !usedMultiTouch && !latestLocked) {
                                    val pan = event.calculatePan()
                                    val dist = pan.getDistance()
                                    if (dist > 0.5f) {
                                        totalMove += dist
                                        if (totalMove > 10f && hitOnDown != null) {
                                            moved = true
                                            val dragId = hitOnDown.id
                                            selectedId = dragId
                                            updateCurrentRoom({ state ->
                                                val list = state.items.toMutableList()
                                                val idx = list.indexOfFirst { it.id == dragId }
                                                if (idx != -1) {
                                                    val it = list[idx]
                                                    list[idx] = it.copy(
                                                        xFraction = (it.xFraction + pan.x / roomWPx).coerceIn(0.05f, 0.95f),
                                                        yFraction = (it.yFraction + pan.y / roomHPx).coerceIn(0.06f, 0.95f)
                                                    )
                                                }
                                                state.copy(items = list)
                                            }, persist = false)
                                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                                        }
                                    }
                                }
                            } while (event.changes.any { it.pressed })

                            if (moved) {
                                onPersistRooms()
                            } else {
                                val tapped = hitOnDown
                                if (tapped != null) {
                                    if (tapped.type == "emoji" && tapped.value in LightEmojis) {
                                        updateCurrentRoom({ it.copy(lightsDimmed = !it.lightsDimmed) })
                                        if (latestHapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    } else if (tapped.type == "emoji" && tapped.value in PetReactions) {
                                        val list = PetReactions[tapped.value]!!
                                        val msg = list[petBubbleTick % list.size]
                                        petBubble = tapped.id to msg
                                        petBubbleTick++
                                        if (latestHapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    if (!latestLocked) selectedId = tapped.id
                                } else if (!latestLocked) {
                                    selectedId = null
                                }
                            }
                        }
                    }
            ) {
                // Слой 1: Фон (дальний слой параллакса + трансформация из редактора фона)
                val bgParallaxX = if (parallaxEnabled && !editBgMode) -tiltX * 14.dp.value * density.density else 0f
                val bgParallaxY = if (parallaxEnabled && !editBgMode) -tiltY * 10.dp.value * density.density else 0f

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val extraZoom = if (parallaxEnabled && !editBgMode) 1.06f else 1f
                            scaleX = currentRoom.bgScale * extraZoom
                            scaleY = currentRoom.bgScale * extraZoom
                            translationX = currentRoom.bgOffsetX * roomWPx + bgParallaxX
                            translationY = currentRoom.bgOffsetY * roomHPx + bgParallaxY
                            rotationZ = currentRoom.bgRotation
                        }
                ) {
                    if (customBgBitmap != null) {
                        Image(
                            bitmap = customBgBitmap,
                            contentDescription = "Фон сцены",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        ModernSceneBackdropCanvas(
                            wallpaper = wallpaper,
                            liveWindow = liveWindowEnabled,
                            hourOfDay = currentHour,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Слой 2: Предметы с 2.5D-глубиной, контактной тенью и индивидуальным параллаксом
                items.sortedBy { it.zIndex }.forEach { item ->
                    val isSelected = item.id == selectedId && !locked && !editBgMode
                    val itemSizeDp = roomItemBaseDp(item, depthEnabled).dp
                    val itemSizePx = with(density) { itemSizeDp.toPx() }
                    val depthFactor = ((item.yFraction - 0.20f) / 0.75f).coerceIn(0f, 1f)
                    val pShiftX = if (parallaxEnabled && !editBgMode) tiltX * (6f + depthFactor * 20f) * density.density else 0f
                    val pShiftY = if (parallaxEnabled && !editBgMode) tiltY * (4f + depthFactor * 14f) * density.density else 0f

                    val centerX = (item.xFraction * roomWPx + pShiftX).roundToInt()
                    val centerY = (item.yFraction * roomHPx + pShiftY).roundToInt()

                    // Мягкая тень на полу под предметом для эффекта 2.5D (кроме стикеров)
                    if (depthEnabled && item.type != "note") {
                        Canvas(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        x = centerX - (itemSizePx * 0.42f).roundToInt(),
                                        y = centerY + (itemSizePx * 0.28f).roundToInt()
                                    )
                                }
                                .size(width = itemSizeDp * 0.84f, height = itemSizeDp * 0.24f)
                        ) {
                            drawOval(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color.Black.copy(alpha = 0.34f), Color.Transparent),
                                    center = Offset(size.width / 2f, size.height / 2f),
                                    radius = size.width / 2f
                                )
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = centerX - (itemSizePx / 2f).roundToInt(),
                                    y = centerY - (itemSizePx / 2f).roundToInt()
                                )
                            }
                            .size(itemSizeDp)
                            .graphicsLayer { rotationZ = item.rotation }
                            .then(
                                if (isSelected) {
                                    Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(palette.accent.copy(alpha = 0.18f))
                                        .border(2.dp, palette.accent, RoundedCornerShape(14.dp))
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        val dScale = depthScaleFor(item.yFraction, depthEnabled)
                        when (item.type) {
                            "emoji" -> {
                                val emojiFontSp = with(density) { (38.dp * item.scale * dScale).toSp() }
                                Text(
                                    text = item.value,
                                    fontSize = emojiFontSp,
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = if (item.flipped) -1f else 1f
                                    }
                                )
                            }

                            "note" -> {
                                Surface(
                                    color = Color(item.noteColorHex),
                                    shape = RoundedCornerShape(8.dp),
                                    shadowElevation = 4.dp,
                                    modifier = Modifier.fillMaxSize().padding(4.dp)
                                ) {
                                    Box(Modifier.fillMaxSize().padding(6.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = item.value.ifBlank { "Заметка" },
                                            color = Color(0xFF2B2438),
                                            fontSize = (9.5f * item.scale * dScale).coerceIn(7.5f, 18f).sp,
                                            lineHeight = (11.5f * item.scale * dScale).coerceIn(9.5f, 21f).sp,
                                            fontWeight = FontWeight.Medium,
                                            textAlign = TextAlign.Center,
                                            maxLines = 5,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            else -> {
                                val bmp = bitmapCache[item.value]
                                if (item.frameStyle == 6) {
                                    Surface(
                                        color = Color.White,
                                        shape = RoundedCornerShape(6.dp),
                                        shadowElevation = 4.dp,
                                        modifier = Modifier.fillMaxSize().padding(3.dp)
                                    ) {
                                        Column(
                                            Modifier.fillMaxSize().padding(start = 5.dp, end = 5.dp, top = 5.dp, bottom = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Box(
                                                Modifier
                                                    .weight(1f)
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(3.dp))
                                                    .background(Color(0xFFEEEAF7))
                                            ) {
                                                if (bmp != null) {
                                                    Image(
                                                        bitmap = bmp,
                                                        contentDescription = item.label,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize().graphicsLayer {
                                                            scaleX = if (item.flipped) -1f else 1f
                                                        }
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                text = item.caption.ifBlank { "момент ✨" },
                                                color = Color(0xFF3A3248),
                                                fontSize = (8.5f * item.scale * dScale).coerceIn(7f, 13f).sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                } else {
                                    val shape = when (item.frameStyle) {
                                        1 -> RoundedCornerShape(10.dp)
                                        2 -> CircleShape
                                        3 -> HeartShape
                                        4 -> CloudShape
                                        5 -> ArchPhotoShape
                                        else -> RoundedCornerShape(4.dp)
                                    }
                                    val framed = item.frameStyle in 1..5
                                    val imgModifier = Modifier
                                        .fillMaxSize()
                                        .padding(if (framed) 5.dp else 2.dp)
                                        .let { m ->
                                            if (framed) m
                                                .clip(shape)
                                                .background(Color.White)
                                                .border(3.dp, Color.White, shape)
                                            else m
                                        }
                                        .graphicsLayer {
                                            scaleX = if (item.flipped) -1f else 1f
                                        }
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp,
                                            contentDescription = item.label,
                                            contentScale = if (framed) ContentScale.Crop else ContentScale.Fit,
                                            modifier = imgModifier
                                        )
                                    } else {
                                        Icon(
                                            Icons.Default.AddPhotoAlternate,
                                            contentDescription = null,
                                            tint = palette.muted,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (petBubble?.first == item.id) {
                        Surface(
                            color = palette.surface,
                            shape = RoundedCornerShape(12.dp),
                            shadowElevation = 4.dp,
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.4f)),
                            modifier = Modifier.offset {
                                IntOffset(
                                    x = (centerX - with(density) { 40.dp.toPx() }.roundToInt()).coerceIn(8, (roomWPx - 120).toInt().coerceAtLeast(8)),
                                    y = (centerY - (itemSizePx / 2f).roundToInt() - with(density) { 28.dp.toPx() }.roundToInt()).coerceAtLeast(8)
                                )
                            }
                        ) {
                            Text(
                                text = petBubble!!.second,
                                color = palette.ink,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Слой 3: Вечерний свет и тёплое свечение
                if (currentRoom.lightsDimmed) {
                    val lightPositions = items.filter { it.type == "emoji" && it.value in LightEmojis }
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(Color(0xFF070611).copy(alpha = 0.46f))
                        if (lightPositions.isEmpty()) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFFFFE599).copy(alpha = 0.25f), Color.Transparent),
                                    center = Offset(size.width * 0.5f, size.height * 0.30f),
                                    radius = size.width * 0.45f
                                ),
                                radius = size.width * 0.45f,
                                center = Offset(size.width * 0.5f, size.height * 0.30f)
                            )
                        } else {
                            lightPositions.forEach { lp ->
                                val c = Offset(lp.xFraction * size.width, lp.yFraction * size.height)
                                val r = (85.dp.toPx() * lp.scale).coerceIn(60f, size.width * 0.55f)
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(Color(0xFFFFE396).copy(alpha = 0.42f), Color.Transparent),
                                        center = c,
                                        radius = r
                                    ),
                                    radius = r,
                                    center = c
                                )
                            }
                        }
                    }
                }

                if (editBgMode) {
                    Surface(
                        color = palette.accent,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp)
                    ) {
                        Text(
                            "Настройка фона: двигай и масштабируй пальцами",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                } else if (locked) {
                    Surface(
                        color = palette.surface.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp)
                    ) {
                        Row(
                            Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Lock, null, tint = palette.danger, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Закреплено", color = palette.ink, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }

        // Нижняя панель инструментов
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            if (editBgMode && !locked) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Фон · ${(currentRoom.bgScale * 100).roundToInt()}% · ${currentRoom.bgRotation.roundToInt()}°",
                            color = palette.ink,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        Button(
                            onClick = { editBgMode = false },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text("Зафиксировать", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        ToolChip(Icons.Default.Remove, "Меньше") {
                            updateCurrentRoom({ it.copy(bgScale = (it.bgScale - 0.1f).coerceAtLeast(0.8f)) })
                        }
                        ToolChip(Icons.Default.Add, "Больше") {
                            updateCurrentRoom({ it.copy(bgScale = (it.bgScale + 0.1f).coerceAtMost(3.0f)) })
                        }
                        ToolChip(Icons.Default.RotateRight, "+5°") {
                            updateCurrentRoom({ it.copy(bgRotation = (it.bgRotation + 5f) % 360f) })
                        }
                        ToolChip(Icons.Default.RestartAlt, "Сброс") {
                            updateCurrentRoom({ it.copy(bgOffsetX = 0f, bgOffsetY = 0f, bgScale = 1.08f, bgRotation = 0f) })
                        }
                        ToolChip(Icons.Default.PhotoLibrary, "Выбрать другой") {
                            editBgMode = false
                            showWallpapers = true
                        }
                    }
                }
            } else if (selectedItem != null && !locked) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedItem.label} · ${(selectedItem.scale * 100).roundToInt()}% · ${selectedItem.rotation.roundToInt()}°",
                            color = palette.ink,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { selectedId = null },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text("Готово", color = palette.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        fun mutateSelected(fn: (RoomItem) -> RoomItem) {
                            updateCurrentRoom({ state ->
                                val list = state.items.toMutableList()
                                val idx = list.indexOfFirst { it.id == selectedItem.id }
                                if (idx != -1) list[idx] = fn(list[idx])
                                state.copy(items = list)
                            })
                        }

                        ToolChip(Icons.Default.Remove, "Меньше") {
                            mutateSelected { it.copy(scale = (it.scale - 0.15f).coerceAtLeast(0.4f)) }
                        }
                        ToolChip(Icons.Default.Add, "Больше") {
                            mutateSelected { it.copy(scale = (it.scale + 0.15f).coerceAtMost(2.8f)) }
                        }
                        ToolChip(Icons.Default.RotateRight, "+15°") {
                            mutateSelected { it.copy(rotation = (it.rotation + 15f) % 360f) }
                        }
                        if (abs(selectedItem.rotation) > 1f) {
                            ToolChip(Icons.Default.RestartAlt, "Ровно") {
                                mutateSelected { it.copy(rotation = 0f) }
                            }
                        }
                        if (selectedItem.type != "note") {
                            ToolChip(Icons.Default.Flip, "Отразить") {
                                mutateSelected { it.copy(flipped = !it.flipped) }
                            }
                        }
                        ToolChip(Icons.Default.FlipToFront, "Выше") {
                            val maxZ = items.maxOfOrNull { it.zIndex } ?: 0
                            mutateSelected { it.copy(zIndex = maxZ + 1) }
                        }
                        ToolChip(Icons.Default.FlipToBack, "Ниже") {
                            val minZ = items.minOfOrNull { it.zIndex } ?: 0
                            mutateSelected { it.copy(zIndex = minZ - 1) }
                        }
                        if (selectedItem.type == "image") {
                            ToolChip(Icons.Default.CropOriginal, frameStyleLabel(selectedItem.frameStyle)) {
                                mutateSelected { it.copy(frameStyle = (it.frameStyle + 1) % 7) }
                            }
                            if (selectedItem.frameStyle == 6) {
                                ToolChip(Icons.Default.Edit, "Подпись") {
                                    editingCaptionItem = selectedItem
                                }
                            }
                        }
                        if (selectedItem.type == "note") {
                            ToolChip(Icons.Default.Edit, "Текст") {
                                editingNoteItem = selectedItem
                                showNoteDialog = true
                            }
                        }
                        ToolChip(Icons.Default.Delete, "Удалить", tint = palette.danger) {
                            updateCurrentRoom({ state ->
                                val list = state.items.toMutableList()
                                val idx = list.indexOfFirst { it.id == selectedItem.id }
                                if (idx != -1) {
                                    val removed = list.removeAt(idx)
                                    if (removed.type == "image") {
                                        deleteFileFromDir(context, "room_items", removed.value)
                                        bitmapCache.remove(removed.value)
                                    }
                                }
                                state.copy(items = list)
                            })
                            selectedId = null
                        }
                    }
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1.15f),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Галерея", fontSize = 11.sp, maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = { showCatalog = true },
                        modifier = Modifier.weight(1.0f),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = palette.surfaceSoft,
                            contentColor = palette.ink
                        ),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.Chair, null, modifier = Modifier.size(16.dp), tint = palette.accent)
                        Spacer(Modifier.width(4.dp))
                        Text("Вещи", fontSize = 11.sp, maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = {
                            editingNoteItem = null
                            showNoteDialog = true
                        },
                        modifier = Modifier.weight(0.95f),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = palette.surfaceSoft,
                            contentColor = palette.ink
                        ),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.StickyNote2, null, modifier = Modifier.size(16.dp), tint = palette.accent)
                        Spacer(Modifier.width(4.dp))
                        Text("Стикер", fontSize = 11.sp, maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = { showWallpapers = true },
                        modifier = Modifier.weight(0.85f),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = palette.surfaceSoft,
                            contentColor = palette.ink
                        ),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.Wallpaper, null, modifier = Modifier.size(16.dp), tint = palette.accent)
                        Spacer(Modifier.width(4.dp))
                        Text("Фон", fontSize = 11.sp, maxLines = 1)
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
                    yFraction = if (prop.category == "Свет") 0.24f else 0.72f,
                    scale = 1.2f,
                    zIndex = nextZ
                )
                updateCurrentRoom({ it.copy(items = it.items + created) })
                selectedId = created.id
                locked = false
                showCatalog = false
            }
        )
    }

    if (showWallpapers) {
        WallpaperDialog(
            currentId = currentRoom.wallpaperId,
            currentCustomBg = currentRoom.customBgFile,
            bgLibrary = bgLibrary,
            bgBitmaps = bgBitmapCache,
            depthEnabled = depthEnabled,
            onToggleDepth = { depthEnabled = it },
            onDismiss = { showWallpapers = false },
            onEditCurrentBg = {
                showWallpapers = false
                selectedId = null
                locked = false
                editBgMode = true
            },
            onPickGalleryBg = {
                showWallpapers = false
                bgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onSelectLibraryBg = { fileName ->
                updateCurrentRoom({
                    it.copy(
                        customBgFile = fileName,
                        bgOffsetX = 0f,
                        bgOffsetY = 0f,
                        bgScale = 1.08f,
                        bgRotation = 0f
                    )
                })
                showWallpapers = false
            },
            onSelectPreset = { id ->
                updateCurrentRoom({
                    it.copy(
                        wallpaperId = id,
                        customBgFile = null,
                        bgOffsetX = 0f,
                        bgOffsetY = 0f,
                        bgScale = 1.0f,
                        bgRotation = 0f
                    )
                })
                showWallpapers = false
            }
        )
    }

    if (showNoteDialog) {
        StickyNoteDialog(
            initialItem = editingNoteItem,
            onDismiss = { showNoteDialog = false },
            onSave = { text, colorHex ->
                val editing = editingNoteItem
                if (editing != null) {
                    updateCurrentRoom({ state ->
                        val list = state.items.toMutableList()
                        val idx = list.indexOfFirst { it.id == editing.id }
                        if (idx != -1) list[idx] = list[idx].copy(value = text, noteColorHex = colorHex)
                        state.copy(items = list)
                    })
                } else {
                    val nextZ = (items.maxOfOrNull { it.zIndex } ?: 0) + 1
                    val note = RoomItem(
                        id = "note_${UUID.randomUUID().toString().take(8)}",
                        type = "note",
                        value = text,
                        label = "Стикер",
                        xFraction = 0.50f,
                        yFraction = 0.42f,
                        scale = 1.0f,
                        rotation = -3f,
                        zIndex = nextZ,
                        noteColorHex = colorHex
                    )
                    updateCurrentRoom({ it.copy(items = it.items + note) })
                    selectedId = note.id
                    locked = false
                }
                showNoteDialog = false
            }
        )
    }

    if (editingCaptionItem != null) {
        val target = editingCaptionItem!!
        var draft by remember(target.id) { mutableStateOf(target.caption) }
        AlertDialog(
            onDismissRequest = { editingCaptionItem = null },
            containerColor = palette.surface,
            titleContentColor = palette.ink,
            title = { Text("Подпись поляроида") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 28) draft = it },
                    singleLine = true,
                    placeholder = { Text("Например: лето 2026 ✨") },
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
                    updateCurrentRoom({ state ->
                        val list = state.items.toMutableList()
                        val idx = list.indexOfFirst { it.id == target.id }
                        if (idx != -1) list[idx] = list[idx].copy(caption = draft.trim())
                        state.copy(items = list)
                    })
                    editingCaptionItem = null
                }) { Text("Сохранить", color = palette.accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { editingCaptionItem = null }) { Text("Отмена", color = palette.muted) }
            }
        )
    }
}

// ---------------- Встроенные 2.5D-фоны ----------------

@Composable
private fun ModernSceneBackdropCanvas(
    wallpaper: RoomWallpaper,
    liveWindow: Boolean,
    hourOfDay: Int,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val skyPhase = when {
            !liveWindow -> when (wallpaper.style) {
                "sunset_city" -> "sunset"
                "night_street", "dark_loft", "glass_studio" -> "night"
                else -> "day"
            }
            hourOfDay in 5..10 -> "morning"
            hourOfDay in 11..16 -> "day"
            hourOfDay in 17..20 -> "sunset"
            else -> "night"
        }

        val skyColors = when (skyPhase) {
            "morning" -> listOf(Color(0xFF8EC5FC), Color(0xFFFFD6B3))
            "day" -> listOf(Color(0xFF7CB8E8), Color(0xFFD6ECFF))
            "sunset" -> listOf(Color(0xFFFF8F4C), Color(0xFFFFC978), Color(0xFFFFF0B8))
            else -> listOf(Color(0xFF0A0E1F), Color(0xFF1A213C), Color(0xFF282E4A))
        }

        when (wallpaper.style) {
            "sunset_city", "night_street" -> {
                val horizon = h * 0.68f
                drawRect(
                    brush = Brush.verticalGradient(skyColors, startY = 0f, endY = horizon),
                    topLeft = Offset.Zero,
                    size = Size(w, horizon)
                )
                if (skyPhase == "sunset") {
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Color(0xFFFFFAE0), Color(0xFFFFB75E).copy(alpha = 0.45f), Color.Transparent),
                            center = Offset(w * 0.22f, horizon * 0.62f),
                            radius = w * 0.34f
                        ),
                        radius = w * 0.34f,
                        center = Offset(w * 0.22f, horizon * 0.62f)
                    )
                } else if (skyPhase == "night") {
                    drawCircle(Color(0xFFFFF2C2), w * 0.045f, Offset(w * 0.78f, h * 0.16f))
                    listOf(0.12f to 0.14f, 0.32f to 0.10f, 0.56f to 0.18f, 0.68f to 0.12f, 0.88f to 0.22f).forEach { (sx, sy) ->
                        drawCircle(Color.White.copy(alpha = 0.7f), 1.6.dp.toPx(), Offset(w * sx, h * sy))
                    }
                }

                val bldgColor = if (wallpaper.style == "sunset_city") Color(0xFF7A3F20).copy(alpha = 0.75f) else Color(0xFF141826)
                val bldgColorFront = if (wallpaper.style == "sunset_city") Color(0xFF4D2414) else Color(0xFF0D101B)
                val buildings = listOf(
                    Rect(w * 0.02f, h * 0.24f, w * 0.18f, horizon),
                    Rect(w * 0.16f, h * 0.34f, w * 0.36f, horizon),
                    Rect(w * 0.34f, h * 0.20f, w * 0.56f, horizon),
                    Rect(w * 0.54f, h * 0.30f, w * 0.76f, horizon),
                    Rect(w * 0.74f, h * 0.14f, w * 0.98f, horizon)
                )
                buildings.forEachIndexed { idx, rect ->
                    drawRect(if (idx % 2 == 0) bldgColor else bldgColorFront, rect.topLeft, rect.size)
                    val winCol = if (wallpaper.style == "sunset_city") Color(0xFFFFE5A3).copy(alpha = 0.35f) else Color(0xFFFFE6A0).copy(alpha = 0.65f)
                    val cols = 3
                    val rows = 5
                    val cellW = rect.width / (cols + 1)
                    val cellH = (rect.height * 0.8f) / (rows + 1)
                    for (r in 0 until rows) {
                        for (c in 0 until cols) {
                            if ((idx + r + c) % 2 == 0) {
                                drawRect(
                                    winCol,
                                    Offset(rect.left + cellW * (c + 0.5f), rect.top + cellH * (r + 0.6f)),
                                    Size(cellW * 0.45f, cellH * 0.35f)
                                )
                            }
                        }
                    }
                }

                val railY = horizon - 14.dp.toPx()
                drawLine(wallpaper.accentTrim, Offset(0f, railY), Offset(w, railY), strokeWidth = 3.dp.toPx())
                listOf(0.12f, 0.36f, 0.64f, 0.88f).forEach { px ->
                    drawLine(wallpaper.accentTrim, Offset(w * px, railY), Offset(w * px, horizon), strokeWidth = 4.dp.toPx())
                }
                for (i in 0..14) {
                    val lx = w * (0.04f + i * 0.065f)
                    val sag = if (i % 3 == 1) 4.dp.toPx() else 1.dp.toPx()
                    drawCircle(Color(0xFFFFF1B8), 2.2.dp.toPx(), Offset(lx, railY + sag))
                }

                drawRect(
                    brush = Brush.verticalGradient(listOf(wallpaper.floorTop, wallpaper.floorBottom), startY = horizon, endY = h),
                    topLeft = Offset(0f, horizon),
                    size = Size(w, h - horizon)
                )
                val tileLine = Color.Black.copy(alpha = 0.16f)
                listOf(0.25f, 0.55f, 0.82f).forEach { frac ->
                    val y = horizon + (h - horizon) * frac
                    drawLine(tileLine, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
                }
            }

            else -> {
                val ceilingH = h * 0.14f
                val wallBottom = h * 0.68f

                drawRect(
                    brush = Brush.verticalGradient(listOf(wallpaper.wallTop, wallpaper.wallBottom), startY = 0f, endY = ceilingH),
                    topLeft = Offset.Zero,
                    size = Size(w, ceilingH)
                )
                listOf(0.20f, 0.42f, 0.64f, 0.84f).forEach { lx ->
                    val c = Offset(w * lx, ceilingH * 0.55f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Color(0xFFFFE7A8).copy(alpha = 0.55f), Color.Transparent),
                            center = c,
                            radius = 22.dp.toPx()
                        ),
                        radius = 22.dp.toPx(),
                        center = c
                    )
                    drawCircle(Color(0xFFFFF4CC), 3.dp.toPx(), c)
                }

                drawRect(
                    brush = Brush.verticalGradient(listOf(wallpaper.wallBottom, wallpaper.wallTop), startY = ceilingH, endY = wallBottom),
                    topLeft = Offset(0f, ceilingH),
                    size = Size(w, wallBottom - ceilingH)
                )

                val winLeft = w * 0.08f
                val winRight = if (wallpaper.style == "glass_studio") w * 0.62f else w * 0.72f
                val winTop = ceilingH + 4.dp.toPx()
                val winBottom = wallBottom - 2.dp.toPx()
                val winW = winRight - winLeft
                val winH = winBottom - winTop

                drawRect(
                    brush = Brush.verticalGradient(skyColors, startY = winTop, endY = winBottom),
                    topLeft = Offset(winLeft, winTop),
                    size = Size(winW, winH)
                )

                val cityCol = Color(0xFF0C101E).copy(alpha = 0.78f)
                val cityTop = winTop + winH * 0.55f
                drawRect(cityCol, Offset(winLeft + winW * 0.05f, cityTop), Size(winW * 0.16f, winBottom - cityTop))
                drawRect(cityCol, Offset(winLeft + winW * 0.25f, cityTop - winH * 0.12f), Size(winW * 0.18f, winBottom - (cityTop - winH * 0.12f)))
                drawRect(cityCol, Offset(winLeft + winW * 0.48f, cityTop + winH * 0.06f), Size(winW * 0.20f, winBottom - (cityTop + winH * 0.06f)))
                drawRect(cityCol, Offset(winLeft + winW * 0.72f, cityTop - winH * 0.05f), Size(winW * 0.22f, winBottom - (cityTop - winH * 0.05f)))

                val frameW = 3.5.dp.toPx()
                drawRect(wallpaper.accentTrim, Offset(winLeft, winTop), Size(winW, frameW))
                drawRect(wallpaper.accentTrim, Offset(winLeft, winBottom - frameW), Size(winW, frameW))
                drawRect(wallpaper.accentTrim, Offset(winLeft, winTop), Size(frameW, winH))
                drawRect(wallpaper.accentTrim, Offset(winRight - frameW, winTop), Size(frameW, winH))
                for (i in 1 until 4) {
                    val px = winLeft + winW * (i.toFloat() / 4f)
                    drawRect(wallpaper.accentTrim, Offset(px - frameW / 2f, winTop), Size(frameW, winH))
                }
                drawRect(wallpaper.accentTrim, Offset(winLeft, winTop + winH * 0.26f), Size(winW, frameW))

                val rightLeft = winRight + 10.dp.toPx()
                val rightW = w - rightLeft - 10.dp.toPx()
                if (rightW > 20f) {
                    drawRect(
                        color = Color(0xFF1C1922),
                        topLeft = Offset(rightLeft, ceilingH + 10.dp.toPx()),
                        size = Size(rightW, wallBottom - ceilingH - 10.dp.toPx())
                    )
                    for (s in 1..4) {
                        val sy = ceilingH + (wallBottom - ceilingH) * (s * 0.20f)
                        drawLine(Color(0xFF5A483A), Offset(rightLeft + 4.dp.toPx(), sy), Offset(rightLeft + rightW - 4.dp.toPx(), sy), strokeWidth = 2.5.dp.toPx())
                        drawLine(Color(0xFFFFE29A).copy(alpha = 0.28f), Offset(rightLeft + 6.dp.toPx(), sy + 2.dp.toPx()), Offset(rightLeft + rightW - 6.dp.toPx(), sy + 2.dp.toPx()), strokeWidth = 1.5.dp.toPx())
                    }
                }

                drawRect(
                    brush = Brush.verticalGradient(listOf(wallpaper.floorTop, wallpaper.floorBottom), startY = wallBottom, endY = h),
                    topLeft = Offset(0f, wallBottom),
                    size = Size(w, h - wallBottom)
                )
                val plankLine = Color.Black.copy(alpha = 0.22f)
                listOf(0.22f, 0.48f, 0.74f).forEach { frac ->
                    val y = wallBottom + (h - wallBottom) * frac
                    drawLine(plankLine, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
                }

                val rugW = w * 0.56f
                val rugH = (h - wallBottom) * 0.52f
                val rugLeft = w * 0.14f
                val rugTop = wallBottom + (h - wallBottom) * 0.24f
                drawRoundRect(
                    color = wallpaper.rugOuter,
                    topLeft = Offset(rugLeft, rugTop),
                    size = Size(rugW, rugH),
                    cornerRadius = CornerRadius(8.dp.toPx())
                )
                val inset = 6.dp.toPx()
                drawRoundRect(
                    color = wallpaper.rugInner,
                    topLeft = Offset(rugLeft + inset, rugTop + inset),
                    size = Size((rugW - inset * 2).coerceAtLeast(1f), (rugH - inset * 2).coerceAtLeast(1f)),
                    cornerRadius = CornerRadius(5.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun StickyNoteDialog(
    initialItem: RoomItem?,
    onDismiss: () -> Unit,
    onSave: (String, Long) -> Unit
) {
    val palette = LocalAppPalette.current
    var text by remember { mutableStateOf(initialItem?.value ?: "") }
    var colorHex by remember { mutableLongStateOf(initialItem?.noteColorHex ?: NoteColors.first()) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(color = palette.surface, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Text(
                    if (initialItem == null) "Новый стикер" else "Изменить стикер",
                    color = palette.ink,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 70) text = it },
                    label = { Text("Текст заметки") },
                    placeholder = { Text("Например: Не забыть повторить кандзи!") },
                    maxLines = 4,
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
                Text("Цвет бумаги", color = palette.muted, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NoteColors.forEach { hex ->
                        val active = hex == colorHex
                        Box(
                            Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(
                                    width = if (active) 2.5.dp else 1.dp,
                                    color = if (active) palette.accent else palette.divider,
                                    shape = CircleShape
                                )
                                .clickable { colorHex = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (active) Icon(Icons.Default.Check, null, tint = Color(0xFF2B2438), modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("Отмена", color = palette.muted)
                    }
                    Button(
                        onClick = { onSave(text.trim().ifEmpty { "Заметка ✨" }, colorHex) },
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
            Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text(label, color = fg, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}

@Composable
private fun CatalogDialog(
    onDismiss: () -> Unit,
    onPickProp: (CatalogProp) -> Unit
) {
    val palette = LocalAppPalette.current
    val categories = listOf("Все", "Мебель", "Свет", "Декор", "Хобби", "Еда", "Питомцы")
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
    currentCustomBg: String?,
    bgLibrary: List<String>,
    bgBitmaps: Map<String, ImageBitmap>,
    depthEnabled: Boolean,
    onToggleDepth: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onEditCurrentBg: () -> Unit,
    onPickGalleryBg: () -> Unit,
    onSelectLibraryBg: (String) -> Unit,
    onSelectPreset: (String) -> Unit
) {
    val palette = LocalAppPalette.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(color = palette.surface, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Фон и 2.5D-сцена", color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onPickGalleryBg,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Из галереи", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    FilledTonalButton(
                        onClick = onEditCurrentBg,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = palette.surfaceSoft,
                            contentColor = palette.accent
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.CropFree, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Двигать фон", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.bg)
                        .clickable { onToggleDepth(!depthEnabled) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("2.5D перспектива и тени", color = palette.ink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Switch(
                        checked = depthEnabled,
                        onCheckedChange = onToggleDepth,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = palette.accent
                        )
                    )
                }

                if (bgLibrary.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text("Мои фоны", color = palette.muted, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        bgLibrary.forEach { fileName ->
                            val active = currentCustomBg == fileName
                            val bmp = bgBitmaps[fileName]
                            Box(
                                Modifier
                                    .size(width = 76.dp, height = 56.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.bg)
                                    .border(
                                        width = if (active) 2.5.dp else 1.dp,
                                        color = if (active) palette.accent else palette.divider,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { onSelectLibraryBg(fileName) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = "Фон",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text("Встроенные сцены", color = palette.muted, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                RoomWallpapers.forEach { wp ->
                    val active = currentCustomBg == null && wp.id == currentId
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) palette.surfaceSoft else palette.bg)
                            .border(
                                width = if (active) 2.dp else 0.dp,
                                color = if (active) palette.accent else Color.Transparent,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onSelectPreset(wp.id) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(Modifier.size(width = 44.dp, height = 30.dp).clip(RoundedCornerShape(7.dp))) {
                            Box(Modifier.weight(1f).fillMaxHeight().background(wp.wallTop))
                            Box(Modifier.weight(1f).fillMaxHeight().background(wp.floorTop))
                            Box(Modifier.weight(0.6f).fillMaxHeight().background(wp.rugOuter))
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(wp.name, color = palette.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        if (active) Icon(Icons.Default.Check, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
