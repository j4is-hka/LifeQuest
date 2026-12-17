package com.lifequest.app

import android.content.SharedPreferences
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

// ---------------- Модели комнаты ----------------

data class RoomItem(
    val id: String,
    val type: String, // "emoji", "image", "note"
    val value: String, // эмодзи, имя PNG-файла или текст стикера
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
    RoomMeta("bedroom", "Спальня", "🛏️", "lavender"),
    RoomMeta("workshop", "Мастерская", "🛠️", "cream"),
    RoomMeta("kitchen", "Кухня", "☕", "mint")
)

data class RoomState(
    val id: String,
    val wallpaperId: String,
    val lightsDimmed: Boolean,
    val items: List<RoomItem>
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

internal val RoomWallpapers = listOf(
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
    CatalogProp("🎈", "Шарик", "Декор"),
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
    0xFFFFF3B0L, // Жёлтый
    0xFFFFD6E8L, // Розовый
    0xFFD3F4E2L, // Мятный
    0xFFE5DCFFL, // Лавандовый
    0xFFD4ECFFL  // Голубой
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

// ---------------- Стартовые комнаты и сохранение ----------------

internal fun defaultRoomItemsFor(roomId: String): List<RoomItem> = when (roomId) {
    "workshop" -> listOf(
        RoomItem("ws_lamp", "emoji", "💡", "Лампа", 0.50f, 0.16f, scale = 1.15f, zIndex = 1),
        RoomItem("ws_laptop", "emoji", "💻", "Ноутбук", 0.34f, 0.64f, scale = 1.35f, zIndex = 2),
        RoomItem("ws_robot", "emoji", "🤖", "Робот", 0.72f, 0.66f, scale = 1.25f, zIndex = 3),
        RoomItem("ws_car", "emoji", "🚗", "Машинка", 0.52f, 0.80f, scale = 1.15f, zIndex = 4),
        RoomItem("ws_note", "note", "План на день:\nсобрать модель!", "Стикер", 0.24f, 0.36f, scale = 1.0f, rotation = -4f, zIndex = 5, noteColorHex = 0xFFFFF3B0L)
    )
    "kitchen" -> listOf(
        RoomItem("kt_light", "emoji", "✨", "Гирлянда", 0.50f, 0.14f, scale = 1.25f, zIndex = 1),
        RoomItem("kt_coffee", "emoji", "☕", "Кофе", 0.34f, 0.68f, scale = 1.15f, zIndex = 2),
        RoomItem("kt_cake", "emoji", "🍰", "Торт", 0.62f, 0.70f, scale = 1.15f, zIndex = 3),
        RoomItem("kt_plant", "emoji", "🪴", "Растение", 0.82f, 0.62f, scale = 1.2f, zIndex = 4),
        RoomItem("kt_cat", "emoji", "🐈", "Кот", 0.44f, 0.85f, scale = 1.0f, zIndex = 5)
    )
    else -> listOf(
        RoomItem("def_light", "emoji", "🌙", "Ночник", 0.78f, 0.34f, scale = 1.05f, zIndex = 1),
        RoomItem("def_bed", "emoji", "🛏️", "Кровать", 0.28f, 0.73f, scale = 1.65f, zIndex = 2),
        RoomItem("def_plant", "emoji", "🪴", "Растение", 0.80f, 0.62f, scale = 1.2f, zIndex = 3),
        RoomItem("def_chair", "emoji", "🪑", "Кресло", 0.74f, 0.79f, scale = 1.25f, zIndex = 4),
        RoomItem("def_bear", "emoji", "🧸", "Мишка", 0.32f, 0.66f, scale = 0.85f, zIndex = 5),
        RoomItem("def_cat", "emoji", "🐈", "Кот", 0.48f, 0.86f, scale = 0.98f, zIndex = 6)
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

private fun roomItemFromJson(obj: JSONObject, fallbackZ: Int): RoomItem = RoomItem(
    id = obj.getString("id"),
    type = obj.getString("type"),
    value = obj.getString("value"),
    label = obj.optString("label", "Предмет"),
    xFraction = obj.optDouble("x", 0.5).toFloat().coerceIn(0.05f, 0.95f),
    yFraction = obj.optDouble("y", 0.6).toFloat().coerceIn(0.06f, 0.95f),
    scale = obj.optDouble("scale", 1.0).toFloat().coerceIn(0.4f, 2.8f),
    rotation = obj.optDouble("rot", 0.0).toFloat(),
    flipped = obj.optBoolean("flipped", false),
    zIndex = obj.optInt("z", fallbackZ),
    frameStyle = obj.optInt("frame", 0).coerceIn(0, 6),
    caption = obj.optString("caption", ""),
    noteColorHex = obj.optLong("noteColor", 0xFFFFF3B0L)
)

internal fun saveRoomStates(prefs: SharedPreferences, states: Map<String, RoomState>) {
    val root = JSONObject()
    states.forEach { (roomId, state) ->
        val roomObj = JSONObject()
        roomObj.put("wallpaper", state.wallpaperId)
        roomObj.put("dimmed", state.lightsDimmed)
        val arr = JSONArray()
        state.items.forEach { arr.put(roomItemToJson(it)) }
        roomObj.put("items", arr)
        root.put(roomId, roomObj)
    }
    prefs.edit().putString("room_states_json", root.toString()).apply()
}

internal fun loadRoomStates(prefs: SharedPreferences): Map<String, RoomState> {
    val raw = prefs.getString("room_states_json", null)
    if (raw == null) {
        // Миграция старой единственной комнаты из v0.4 в «Спальню»
        val defaults = defaultRoomStates().toMutableMap()
        val legacyRaw = prefs.getString("room_items_json", null)
        if (legacyRaw != null) {
            try {
                val arr = JSONArray(legacyRaw)
                val migrated = buildList {
                    for (i in 0 until arr.length()) add(roomItemFromJson(arr.getJSONObject(i), i))
                }
                val legacyWp = prefs.getString("room_wallpaper", "lavender") ?: "lavender"
                defaults["bedroom"] = RoomState("bedroom", legacyWp, false, migrated)
            } catch (_: Exception) { }
        }
        saveRoomStates(prefs, defaults)
        return defaults
    }
    return try {
        val root = JSONObject(raw)
        val result = mutableMapOf<String, RoomState>()
        RoomList.forEach { meta ->
            val roomObj = root.optJSONObject(meta.id)
            if (roomObj != null) {
                val wp = roomObj.optString("wallpaper", meta.defaultWallpaper)
                val dimmed = roomObj.optBoolean("dimmed", false)
                val arr = roomObj.optJSONArray("items")
                val list = mutableListOf<RoomItem>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        list.add(roomItemFromJson(arr.getJSONObject(i), i))
                    }
                }
                result[meta.id] = RoomState(meta.id, wp, dimmed, list)
            } else {
                result[meta.id] = RoomState(meta.id, meta.defaultWallpaper, false, defaultRoomItemsFor(meta.id))
            }
        }
        result
    } catch (_: Exception) {
        defaultRoomStates()
    }
}

private fun roomItemBaseDp(item: RoomItem): Float = when (item.type) {
    "image" -> if (item.frameStyle == 6) 114f * item.scale else 102f * item.scale
    "note" -> 96f * item.scale
    else -> 60f * item.scale
}

// ---------------- Экран мира (3:4, несколько комнат, жесты, интерактив) ----------------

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

    val currentRoom = roomStates[currentRoomId]
        ?: RoomState(currentRoomId, "lavender", false, defaultRoomItemsFor(currentRoomId))
    val items = currentRoom.items

    var selectedId by remember(currentRoomId) { mutableStateOf<String?>(null) }
    var locked by remember { mutableStateOf(false) }
    var showCatalog by remember { mutableStateOf(false) }
    var showWallpapers by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var editingNoteItem by remember { mutableStateOf<RoomItem?>(null) }
    var editingCaptionItem by remember { mutableStateOf<RoomItem?>(null) }

    // Реакция питомца: (itemId, message)
    var petBubble by remember(currentRoomId) { mutableStateOf<Pair<String, String>?>(null) }
    var petBubbleTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(petBubbleTick) {
        if (petBubble != null) {
            delay(1800L)
            petBubble = null
        }
    }

    val bitmapCache = remember { mutableStateMapOf<String, ImageBitmap>() }

    LaunchedEffect(resetVersion) {
        if (resetVersion > 0) {
            selectedId = null
            petBubble = null
            bitmapCache.clear()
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

    fun updateCurrentRoom(transform: (RoomState) -> RoomState, persist: Boolean = true) {
        val base = roomStates[currentRoomId] ?: currentRoom
        roomStates[currentRoomId] = transform(base)
        if (persist) onPersistRooms()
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
                    updateCurrentRoom({ it.copy(items = it.items + newItem) })
                    selectedId = newItem.id
                    locked = false
                    onGalleryItemAdded()
                    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    Toast.makeText(context, "Вещь добавлена в комнату", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Не удалось загрузить картинку", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val wallpaper = RoomWallpapers.find { it.id == currentRoom.wallpaperId } ?: RoomWallpapers.first()
    val selectedItem = items.find { it.id == selectedId }
    val totalThingsCount = roomStates.values.sumOf { it.items.size }
    val currentHour = remember { LocalTime.now().hour }

    Column(Modifier.fillMaxSize()) {
        // Шапка с переключателем света, живого окна и блокировки
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Мир: $userName",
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
                IconButton(
                    onClick = {
                        onToggleLiveWindow(!liveWindowEnabled)
                        Toast.makeText(
                            context,
                            if (!liveWindowEnabled) "Живое окно по времени включено" else "Окно по теме обоев",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = if (liveWindowEnabled) Icons.Default.WbSunny else Icons.Default.NightsStay,
                        contentDescription = "Живое окно",
                        tint = if (liveWindowEnabled) palette.accent else palette.muted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = {
                        updateCurrentRoom({ it.copy(lightsDimmed = !it.lightsDimmed) })
                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lightbulb,
                        contentDescription = "Свет в комнате",
                        tint = if (currentRoom.lightsDimmed) Color(0xFFFFD56B) else palette.muted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = {
                        locked = !locked
                        if (locked) selectedId = null
                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    modifier = Modifier.size(38.dp)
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

        // Переключатель комнат (Спальня / Мастерская / Кухня)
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

        if (showHints && !locked && selectedItem == null) {
            Text(
                text = "1 палец — двигать · 2 пальца — масштаб и поворот · тап по лампе/питомцу — интерактив.",
                color = palette.muted,
                fontSize = 10.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
            )
        }

        // Комната строго в вертикальном формате 3:4 (ширина:высота = 3:4)
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            val targetW = minOf(maxWidth, maxHeight * 3f / 4f)
            val targetH = targetW * 4f / 3f
            val roomWPx = with(density) { targetW.toPx() }
            val roomHPx = with(density) { targetH.toPx() }

            val latestItems by rememberUpdatedState(items)
            val latestLocked by rememberUpdatedState(locked)
            val latestSelectedId by rememberUpdatedState(selectedId)
            val latestHapticsEnabled by rememberUpdatedState(hapticsEnabled)

            fun hitTest(pos: Offset): RoomItem? {
                return latestItems
                    .sortedByDescending { it.zIndex }
                    .firstOrNull { item ->
                        val cx = item.xFraction * roomWPx
                        val cy = item.yFraction * roomHPx
                        val half = maxOf(
                            with(density) { roomItemBaseDp(item).dp.toPx() } / 2f,
                            with(density) { 28.dp.toPx() }
                        )
                        abs(pos.x - cx) <= half && abs(pos.y - cy) <= half
                    }
            }

            Box(
                modifier = Modifier
                    .size(width = targetW, height = targetH)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.5.dp, palette.divider, RoundedCornerShape(24.dp))
                    .pointerInput(currentRoomId, roomWPx, roomHPx) {
                        awaitEachGesture {
                            val firstDown = awaitFirstDown(requireUnconsumed = false)
                            val downPos = firstDown.position
                            var hitOnDown = hitTest(downPos)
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
                                            val dragId = hitOnDown!!.id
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
                                // Короткий тап: интерактив работает даже если комната закреплена!
                                val tapped = hitOnDown
                                if (tapped != null) {
                                    if (tapped.type == "emoji" && tapped.value in LightEmojis) {
                                        updateCurrentRoom({ it.copy(lightsDimmed = !it.lightsDimmed) })
                                        if (latestHapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    } else if (tapped.type == "emoji" && tapped.value in PetReactions) {
                                        val list = PetReactions[tapped.value]!!
                                        val msg = list[(petBubbleTick) % list.size]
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
                // Фон комнаты с живым окном
                RoomBackdropCanvas(
                    wallpaper = wallpaper,
                    liveWindow = liveWindowEnabled,
                    hourOfDay = currentHour,
                    modifier = Modifier.fillMaxSize()
                )

                // Предметы комнаты
                items.sortedBy { it.zIndex }.forEach { item ->
                    val isSelected = item.id == selectedId && !locked
                    val itemSizeDp = roomItemBaseDp(item).dp
                    val itemSizePx = with(density) { itemSizeDp.toPx() }
                    val centerX = (item.xFraction * roomWPx).roundToInt()
                    val centerY = (item.yFraction * roomHPx).roundToInt()

                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = centerX - (itemSizePx / 2f).roundToInt(),
                                    y = centerY - (itemSizePx / 2f).roundToInt()
                                )
                            }
                            .size(itemSizeDp)
                            .graphicsLayer {
                                rotationZ = item.rotation
                            }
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
                        when (item.type) {
                            "emoji" -> {
                                val emojiFontSp = with(density) { (42.dp * item.scale).toSp() }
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
                                    shadowElevation = 3.dp,
                                    modifier = Modifier.fillMaxSize().padding(4.dp)
                                ) {
                                    Box(Modifier.fillMaxSize().padding(7.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = item.value.ifBlank { "Заметка" },
                                            color = Color(0xFF2B2438),
                                            fontSize = (10f * item.scale).coerceIn(8f, 18f).sp,
                                            lineHeight = (12f * item.scale).coerceIn(10f, 21f).sp,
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
                                    // Поляроид с подписью снизу
                                    Surface(
                                        color = Color.White,
                                        shape = RoundedCornerShape(6.dp),
                                        shadowElevation = 3.dp,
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
                                                fontSize = (9f * item.scale).coerceIn(7f, 14f).sp,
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
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Плавающая реакция питомца
                    if (petBubble?.first == item.id) {
                        Surface(
                            color = palette.surface,
                            shape = RoundedCornerShape(12.dp),
                            shadowElevation = 4.dp,
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.4f)),
                            modifier = Modifier.offset {
                                IntOffset(
                                    x = (centerX - with(density) { 42.dp.toPx() }.roundToInt()).coerceIn(8, (roomWPx - 120).toInt().coerceAtLeast(8)),
                                    y = (centerY - (itemSizePx / 2f).roundToInt() - with(density) { 30.dp.toPx() }.roundToInt()).coerceAtLeast(8)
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

                // Мягкое затемнение при приглушённом свете + тёплое свечение вокруг ламп/гирлянд
                if (currentRoom.lightsDimmed) {
                    val lightPositions = items.filter { it.type == "emoji" && it.value in LightEmojis }
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(Color(0xFF0A0818).copy(alpha = 0.44f))
                        if (lightPositions.isEmpty()) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFFFFE599).copy(alpha = 0.28f), Color.Transparent),
                                    center = Offset(size.width * 0.5f, size.height * 0.32f),
                                    radius = size.width * 0.55f
                                ),
                                radius = size.width * 0.55f,
                                center = Offset(size.width * 0.5f, size.height * 0.32f)
                            )
                        } else {
                            lightPositions.forEach { lp ->
                                val c = Offset(lp.xFraction * size.width, lp.yFraction * size.height)
                                val r = (95.dp.toPx() * lp.scale).coerceIn(70f, size.width * 0.7f)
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

                if (locked) {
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
            if (selectedItem != null && !locked) {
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
                        modifier = Modifier.weight(1.05f),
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
                        modifier = Modifier.weight(1.0f),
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
                        modifier = Modifier.weight(0.75f),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = palette.surfaceSoft,
                            contentColor = palette.ink
                        ),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.Wallpaper, null, modifier = Modifier.size(16.dp), tint = palette.accent)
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
                    yFraction = if (prop.category == "Свет") 0.25f else 0.66f,
                    scale = 1.25f,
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
            onDismiss = { showWallpapers = false },
            onSelect = { id ->
                updateCurrentRoom({ it.copy(wallpaperId = id) })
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
                        yFraction = 0.36f,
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
private fun RoomBackdropCanvas(
    wallpaper: RoomWallpaper,
    liveWindow: Boolean,
    hourOfDay: Int,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val wallBottom = h * 0.58f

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
        val winW = w * 0.42f
        val winH = wallBottom * 0.44f
        val winLeft = (w - winW) / 2f
        val winTop = wallBottom * 0.18f
        val framePad = 8.dp.toPx()

        drawRoundRect(
            color = wallpaper.windowFrame,
            topLeft = Offset(winLeft - framePad, winTop - framePad),
            size = Size(winW + framePad * 2, winH + framePad * 2),
            cornerRadius = CornerRadius(12.dp.toPx())
        )

        // Определяем фазу неба: живое окно по времени суток или статичная тема обоев
        val skyPhase = when {
            !liveWindow -> if (wallpaper.isNight) "night" else "day"
            hourOfDay in 5..10 -> "morning"
            hourOfDay in 11..16 -> "day"
            hourOfDay in 17..20 -> "sunset"
            else -> "night"
        }

        val skyBrush = when (skyPhase) {
            "morning" -> Brush.verticalGradient(
                listOf(Color(0xFF9ED4FF), Color(0xFFFFD8BA)),
                startY = winTop,
                endY = winTop + winH
            )
            "sunset" -> Brush.verticalGradient(
                listOf(Color(0xFF6B5BA8), Color(0xFFF38B9B), Color(0xFFFFC58B)),
                startY = winTop,
                endY = winTop + winH
            )
            "night" -> Brush.verticalGradient(
                listOf(Color(0xFF0E1228), Color(0xFF23254D)),
                startY = winTop,
                endY = winTop + winH
            )
            else -> Brush.verticalGradient(
                listOf(Color(0xFF9CD8FF), Color(0xFFD8F0FF)),
                startY = winTop,
                endY = winTop + winH
            )
        }

        drawRoundRect(
            brush = skyBrush,
            topLeft = Offset(winLeft, winTop),
            size = Size(winW, winH),
            cornerRadius = CornerRadius(6.dp.toPx())
        )

        when (skyPhase) {
            "night" -> {
                drawCircle(
                    color = Color(0xFFFFF0B8),
                    radius = winW * 0.12f,
                    center = Offset(winLeft + winW * 0.72f, winTop + winH * 0.28f)
                )
                drawCircle(
                    color = Color(0xFF151936),
                    radius = winW * 0.10f,
                    center = Offset(winLeft + winW * 0.67f, winTop + winH * 0.25f)
                )
                listOf(
                    Offset(0.22f, 0.24f),
                    Offset(0.36f, 0.62f),
                    Offset(0.80f, 0.70f),
                    Offset(0.18f, 0.74f),
                    Offset(0.56f, 0.40f)
                ).forEach { pt ->
                    drawCircle(
                        color = Color.White.copy(alpha = 0.85f),
                        radius = 2.dp.toPx(),
                        center = Offset(winLeft + winW * pt.x, winTop + winH * pt.y)
                    )
                }
            }

            "morning" -> {
                drawCircle(
                    color = Color(0xFFFFE598),
                    radius = winW * 0.15f,
                    center = Offset(winLeft + winW * 0.30f, winTop + winH * 0.74f)
                )
                drawCircle(Color.White.copy(alpha = 0.82f), winW * 0.11f, Offset(winLeft + winW * 0.68f, winTop + winH * 0.34f))
                drawCircle(Color.White.copy(alpha = 0.82f), winW * 0.14f, Offset(winLeft + winW * 0.78f, winTop + winH * 0.36f))
            }

            "sunset" -> {
                drawCircle(
                    color = Color(0xFFFFB27D),
                    radius = winW * 0.16f,
                    center = Offset(winLeft + winW * 0.66f, winTop + winH * 0.74f)
                )
                drawCircle(Color(0xFFFFD8D8).copy(alpha = 0.55f), winW * 0.12f, Offset(winLeft + winW * 0.28f, winTop + winH * 0.34f))
                drawCircle(Color(0xFFFFD8D8).copy(alpha = 0.55f), winW * 0.15f, Offset(winLeft + winW * 0.42f, winTop + winH * 0.36f))
            }

            else -> {
                drawCircle(Color.White.copy(alpha = 0.88f), winW * 0.13f, Offset(winLeft + winW * 0.30f, winTop + winH * 0.36f))
                drawCircle(Color.White.copy(alpha = 0.88f), winW * 0.16f, Offset(winLeft + winW * 0.44f, winTop + winH * 0.34f))
                drawCircle(Color.White.copy(alpha = 0.88f), winW * 0.11f, Offset(winLeft + winW * 0.57f, winTop + winH * 0.38f))
            }
        }

        // Переплёт окна и подоконник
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
            topLeft = Offset(winLeft - framePad * 1.5f, winTop + winH + framePad * 0.4f),
            size = Size(winW + framePad * 3f, 9.dp.toPx()),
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

        val lineColor = Color.Black.copy(alpha = if (wallpaper.isNight) 0.18f else 0.08f)
        listOf(0.18f, 0.38f, 0.62f, 0.84f).forEach { frac ->
            val y = wallBottom + (h - wallBottom) * frac
            drawLine(lineColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
        }

        // Ковёр
        val rugW = w * 0.72f
        val rugH = (h - wallBottom) * 0.44f
        val rugLeft = (w - rugW) / 2f
        val rugTop = wallBottom + (h - wallBottom) * 0.28f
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
