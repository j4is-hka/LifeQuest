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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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

// ---------------- Модели 2D-лофта в стиле Toca Boca ----------------

data class RoomItem(
    val id: String,
    val type: String, // "toca", "image", "note"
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

data class RoomState(
    val id: String,
    val wallpaperId: String,
    val lightsDimmed: Boolean,
    val items: List<RoomItem>
)

data class TocaPropDef(
    val id: String,
    val label: String,
    val category: String,
    val widthDp: Float,
    val heightDp: Float
)

private val TocaOutline = Color(0xFF1E1826)

private val TocaCatalog = listOf(
    // Мебель
    TocaPropDef("sofa", "Диван", "Мебель", 118f, 68f),
    TocaPropDef("bed", "Кровать", "Мебель", 116f, 76f),
    TocaPropDef("armchair", "Кресло", "Мебель", 66f, 66f),
    TocaPropDef("table", "Столик", "Мебель", 82f, 52f),
    TocaPropDef("desk", "Стол", "Мебель", 104f, 66f),
    TocaPropDef("shelf", "Стеллаж", "Мебель", 68f, 96f),
    TocaPropDef("tv", "ТВ-тумба", "Мебель", 96f, 72f),
    TocaPropDef("mirror", "Зеркало", "Мебель", 54f, 92f),
    TocaPropDef("pouf", "Пуфик", "Мебель", 56f, 44f),

    // Свет
    TocaPropDef("lamp", "Торшер", "Свет", 54f, 96f),
    TocaPropDef("garland", "Гирлянда", "Свет", 112f, 42f),
    TocaPropDef("candle", "Свеча", "Свет", 44f, 52f),

    // Декор
    TocaPropDef("monstera", "Монстера", "Декор", 64f, 82f),
    TocaPropDef("cactus", "Кактус", "Декор", 48f, 62f),
    TocaPropDef("clock", "Часы", "Декор", 52f, 52f),
    TocaPropDef("poster", "Картина", "Декор", 62f, 74f),
    TocaPropDef("books", "Книги", "Декор", 54f, 44f),

    // Техника и хобби
    TocaPropDef("laptop", "Ноутбук", "Хобби", 62f, 46f),
    TocaPropDef("guitar", "Гитара", "Хобби", 48f, 86f),

    // Еда
    TocaPropDef("mug", "Кофе", "Еда", 42f, 44f),
    TocaPropDef("cake", "Тортик", "Еда", 50f, 44f),

    // Питомцы
    TocaPropDef("cat", "Кот", "Питомцы", 58f, 54f),
    TocaPropDef("dog", "Пёсик", "Питомцы", 62f, 56f),
    TocaPropDef("bunny", "Зайка", "Питомцы", 50f, 62f)
)

private val TocaPropMap = TocaCatalog.associateBy { it.id }
private val LightPropIds = setOf("lamp", "garland", "candle")

private val PetReactions = mapOf(
    "cat" to listOf("Мур~ ❤️", "Мяу! ✨", "Погладь ещё~"),
    "dog" to listOf("Гав! ❤️", "Хвост виляет!", "Друг! ✨"),
    "bunny" to listOf("Прыг-скок! 🥕", "Фыр-фыр ❤️", "Ушки вверх!")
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

// ---------------- Стартовое состояние и сохранение ----------------

private const val LOFT_ROOM_ID = "bedroom"

internal fun defaultRoomItemsFor(roomId: String = LOFT_ROOM_ID): List<RoomItem> = listOf(
    RoomItem("tc_garland", "toca", "garland", "Гирлянда", 0.40f, 0.20f, scale = 1.15f, zIndex = 1),
    RoomItem("tc_monstera", "toca", "monstera", "Монстера", 0.14f, 0.66f, scale = 1.05f, zIndex = 2),
    RoomItem("tc_sofa", "toca", "sofa", "Диван", 0.44f, 0.68f, scale = 1.15f, zIndex = 3),
    RoomItem("tc_lamp", "toca", "lamp", "Торшер", 0.76f, 0.61f, scale = 1.05f, zIndex = 4),
    RoomItem("tc_table", "toca", "table", "Столик", 0.46f, 0.84f, scale = 1.0f, zIndex = 5),
    RoomItem("tc_mug", "toca", "mug", "Кофе", 0.49f, 0.77f, scale = 0.75f, zIndex = 6),
    RoomItem("tc_cat", "toca", "cat", "Кот", 0.69f, 0.83f, scale = 0.92f, zIndex = 7)
)

internal fun defaultRoomStates(): Map<String, RoomState> = mapOf(
    LOFT_ROOM_ID to RoomState(
        id = LOFT_ROOM_ID,
        wallpaperId = "dark_loft",
        lightsDimmed = false,
        items = defaultRoomItemsFor(LOFT_ROOM_ID)
    )
)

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
    val type = obj.optString("type", "toca")
    val value = obj.optString("value", "")
    if (type == "toca" && value !in TocaPropMap) return null
    if (type !in setOf("toca", "image", "note")) return null
    return RoomItem(
        id = obj.optString("id", UUID.randomUUID().toString().take(8)),
        type = type,
        value = value,
        label = obj.optString("label", "Предмет"),
        xFraction = obj.optDouble("x", 0.5).toFloat().coerceIn(0.05f, 0.95f),
        yFraction = obj.optDouble("y", 0.65).toFloat().coerceIn(0.06f, 0.95f),
        scale = obj.optDouble("scale", 1.0).toFloat().coerceIn(0.45f, 2.5f),
        rotation = obj.optDouble("rot", 0.0).toFloat(),
        flipped = obj.optBoolean("flipped", false),
        zIndex = obj.optInt("z", fallbackZ),
        frameStyle = obj.optInt("frame", 0).coerceIn(0, 6),
        caption = obj.optString("caption", ""),
        noteColorHex = obj.optLong("noteColor", 0xFFFFF3B0L)
    )
}

internal fun saveRoomStates(prefs: SharedPreferences, states: Map<String, RoomState>) {
    val loft = states[LOFT_ROOM_ID] ?: defaultRoomStates().getValue(LOFT_ROOM_ID)
    val roomObj = JSONObject()
    roomObj.put("dimmed", loft.lightsDimmed)
    val arr = JSONArray()
    loft.items.forEach { arr.put(roomItemToJson(it)) }
    roomObj.put("items", arr)
    prefs.edit().putString("room_toca_loft_json", roomObj.toString()).apply()
}

internal fun loadRoomStates(prefs: SharedPreferences): Map<String, RoomState> {
    val raw = prefs.getString("room_toca_loft_json", null)
    if (raw == null) {
        val defaults = defaultRoomStates()
        saveRoomStates(prefs, defaults)
        return defaults
    }
    return try {
        val roomObj = JSONObject(raw)
        val dimmed = roomObj.optBoolean("dimmed", false)
        val arr = roomObj.optJSONArray("items")
        val list = mutableListOf<RoomItem>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                roomItemFromJson(arr.getJSONObject(i), i)?.let { list.add(it) }
            }
        }
        mapOf(LOFT_ROOM_ID to RoomState(LOFT_ROOM_ID, "dark_loft", dimmed, list))
    } catch (_: Exception) {
        defaultRoomStates()
    }
}

private fun itemDimensionsDp(item: RoomItem): Pair<Float, Float> = when (item.type) {
    "toca" -> {
        val def = TocaPropMap[item.value]
        if (def != null) (def.widthDp * item.scale) to (def.heightDp * item.scale)
        else (60f * item.scale) to (60f * item.scale)
    }
    "image" -> {
        val s = if (item.frameStyle == 6) 104f * item.scale else 92f * item.scale
        s to s
    }
    else -> (86f * item.scale) to (86f * item.scale)
}

// ---------------- Экран 2D-лофта в стиле Toca Boca ----------------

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

    val currentRoom = roomStates[LOFT_ROOM_ID]
        ?: RoomState(LOFT_ROOM_ID, "dark_loft", false, defaultRoomItemsFor(LOFT_ROOM_ID))
    val items = currentRoom.items

    var selectedId by remember { mutableStateOf<String?>(null) }
    var locked by remember { mutableStateOf(false) }
    var showCatalog by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var editingNoteItem by remember { mutableStateOf<RoomItem?>(null) }
    var editingCaptionItem by remember { mutableStateOf<RoomItem?>(null) }

    var petBubble by remember { mutableStateOf<Pair<String, String>?>(null) }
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

    val allImageNames = items.filter { it.type == "image" }.map { it.value }.distinct()
    LaunchedEffect(allImageNames, resetVersion) {
        allImageNames.forEach { fileName ->
            if (!bitmapCache.containsKey(fileName)) {
                val loaded = withContext(Dispatchers.IO) { loadBitmapFromDir(context, "room_items", fileName) }
                if (loaded != null) bitmapCache[fileName] = loaded
            }
        }
    }

    fun updateCurrentRoom(transform: (RoomState) -> RoomState, persist: Boolean = true) {
        val base = roomStates[LOFT_ROOM_ID] ?: currentRoom
        roomStates[LOFT_ROOM_ID] = transform(base)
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
                        yFraction = 0.62f,
                        scale = 1.0f,
                        zIndex = nextZ,
                        frameStyle = 0
                    )
                    updateCurrentRoom({ it.copy(items = it.items + newItem) })
                    selectedId = newItem.id
                    locked = false
                    onGalleryItemAdded()
                    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    Toast.makeText(context, "Вещь добавлена в лофт", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Не удалось загрузить картинку", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val selectedItem = items.find { it.id == selectedId }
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
                    "Лофт: $userName",
                    color = palette.ink,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Вещей: ${items.size} · ${formatDiamonds(diamondsHundredths)} 💎",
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
                            if (!liveWindowEnabled) "Живое небо включено" else "Ночной вид за окном",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    modifier = Modifier.size(38.dp)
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
                    modifier = Modifier.size(38.dp)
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

        if (showHints && !locked && selectedItem == null) {
            Text(
                text = "1 палец — двигать · 2 пальца — масштаб и поворот · тап по лампе/питомцу — интерактив.",
                color = palette.muted,
                fontSize = 10.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
            )
        }

        // Горизонтальная 2D-сцена 4:3 в стиле Toca Boca (Тёмный лофт)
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
            val latestSelectedId by rememberUpdatedState(selectedId)
            val latestHapticsEnabled by rememberUpdatedState(hapticsEnabled)

            fun hitTest(pos: Offset): RoomItem? {
                return latestItems
                    .sortedByDescending { it.zIndex }
                    .firstOrNull { item ->
                        val (wDp, hDp) = itemDimensionsDp(item)
                        val cx = item.xFraction * roomWPx
                        val cy = item.yFraction * roomHPx
                        val halfW = maxOf(with(density) { wDp.dp.toPx() } / 2f, with(density) { 26.dp.toPx() })
                        val halfH = maxOf(with(density) { hDp.dp.toPx() } / 2f, with(density) { 26.dp.toPx() })
                        abs(pos.x - cx) <= halfW && abs(pos.y - cy) <= halfH
                    }
            }

            Box(
                modifier = Modifier
                    .size(width = targetW, height = targetH)
                    .clip(RoundedCornerShape(22.dp))
                    .border(2.dp, TocaOutline, RoundedCornerShape(22.dp))
                    .pointerInput(roomWPx, roomHPx) {
                        awaitEachGesture {
                            val firstDown = awaitFirstDown(requireUnconsumed = false)
                            val downPos = firstDown.position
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
                                                        scale = (it.scale * zoom).coerceIn(0.45f, 2.5f),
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
                                    if (tapped.type == "toca" && tapped.value in LightPropIds) {
                                        updateCurrentRoom({ it.copy(lightsDimmed = !it.lightsDimmed) })
                                        if (latestHapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    } else if (tapped.type == "toca" && tapped.value in PetReactions) {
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
                // Фон: Тёмный лофт в контурной рисовке Toca Boca
                TocaDarkLoftBackdrop(
                    liveWindow = liveWindowEnabled,
                    hourOfDay = currentHour,
                    modifier = Modifier.fillMaxSize()
                )

                // Предметы по слоям (zIndex)
                items.sortedBy { it.zIndex }.forEach { item ->
                    val isSelected = item.id == selectedId && !locked
                    val (wDp, hDp) = itemDimensionsDp(item)
                    val wPx = with(density) { wDp.dp.toPx() }
                    val hPx = with(density) { hDp.dp.toPx() }
                    val centerX = (item.xFraction * roomWPx).roundToInt()
                    val centerY = (item.yFraction * roomHPx).roundToInt()

                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = centerX - (wPx / 2f).roundToInt(),
                                    y = centerY - (hPx / 2f).roundToInt()
                                )
                            }
                            .size(width = wDp.dp, height = hDp.dp)
                            .graphicsLayer { rotationZ = item.rotation }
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
                            "toca" -> {
                                TocaPropCanvas(
                                    propId = item.value,
                                    lightsDimmed = currentRoom.lightsDimmed,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(2.dp)
                                        .graphicsLayer { scaleX = if (item.flipped) -1f else 1f }
                                )
                            }

                            "note" -> {
                                Surface(
                                    color = Color(item.noteColorHex),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(2.dp, TocaOutline),
                                    modifier = Modifier.fillMaxSize().padding(4.dp)
                                ) {
                                    Box(Modifier.fillMaxSize().padding(6.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = item.value.ifBlank { "Заметка" },
                                            color = TocaOutline,
                                            fontSize = (9.5f * item.scale).coerceIn(7.5f, 17f).sp,
                                            lineHeight = (11.5f * item.scale).coerceIn(9.5f, 20f).sp,
                                            fontWeight = FontWeight.SemiBold,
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
                                        color = Color(0xFFFFFCF7),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(2.dp, TocaOutline),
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
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .border(1.5.dp, TocaOutline, RoundedCornerShape(4.dp))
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
                                                color = TocaOutline,
                                                fontSize = (8.5f * item.scale).coerceIn(7f, 13f).sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                } else {
                                    val shape = when (item.frameStyle) {
                                        1 -> RoundedCornerShape(12.dp)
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
                                                .border(2.5.dp, TocaOutline, shape)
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
                            color = Color(0xFFFFFCF7),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(2.dp, TocaOutline),
                            modifier = Modifier.offset {
                                IntOffset(
                                    x = (centerX - with(density) { 40.dp.toPx() }.roundToInt()).coerceIn(8, (roomWPx - 120).toInt().coerceAtLeast(8)),
                                    y = (centerY - (hPx / 2f).roundToInt() - with(density) { 28.dp.toPx() }.roundToInt()).coerceAtLeast(8)
                                )
                            }
                        ) {
                            Text(
                                text = petBubble!!.second,
                                color = TocaOutline,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Вечерний свет и тёплое свечение
                if (currentRoom.lightsDimmed) {
                    val lightPositions = items.filter { it.type == "toca" && it.value in LightPropIds }
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(Color(0xFF0A0714).copy(alpha = 0.44f))
                        if (lightPositions.isEmpty()) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFFFFE599).copy(alpha = 0.28f), Color.Transparent),
                                    center = Offset(size.width * 0.5f, size.height * 0.30f),
                                    radius = size.width * 0.45f
                                ),
                                radius = size.width * 0.45f,
                                center = Offset(size.width * 0.5f, size.height * 0.30f)
                            )
                        } else {
                            lightPositions.forEach { lp ->
                                val c = Offset(lp.xFraction * size.width, lp.yFraction * size.height)
                                val r = (95.dp.toPx() * lp.scale).coerceIn(65f, size.width * 0.55f)
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(Color(0xFFFFE49E).copy(alpha = 0.45f), Color.Transparent),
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
                        color = palette.surface.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, TocaOutline),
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
                            mutateSelected { it.copy(scale = (it.scale - 0.15f).coerceAtLeast(0.45f)) }
                        }
                        ToolChip(Icons.Default.Add, "Больше") {
                            mutateSelected { it.copy(scale = (it.scale + 0.15f).coerceAtMost(2.5f)) }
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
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
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.Chair, null, modifier = Modifier.size(16.dp), tint = palette.accent)
                        Spacer(Modifier.width(5.dp))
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
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.StickyNote2, null, modifier = Modifier.size(16.dp), tint = palette.accent)
                        Spacer(Modifier.width(5.dp))
                        Text("Стикер", fontSize = 11.sp, maxLines = 1)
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
                    id = "tc_${UUID.randomUUID().toString().take(8)}",
                    type = "toca",
                    value = prop.id,
                    label = prop.label,
                    xFraction = (0.50f + jitter).coerceIn(0.2f, 0.8f),
                    yFraction = if (prop.id == "garland" || prop.id == "clock" || prop.id == "poster") 0.30f else 0.72f,
                    scale = 1.0f,
                    zIndex = nextZ
                )
                updateCurrentRoom({ it.copy(items = it.items + created) })
                selectedId = created.id
                locked = false
                showCatalog = false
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

// ---------------- Фон: Тёмный лофт в стиле Toca Boca ----------------

private fun DrawScope.tocaRoundRect(
    color: Color,
    topLeft: Offset,
    size: Size,
    radius: Float,
    strokeW: Float = 2.2f
) {
    drawRoundRect(color = color, topLeft = topLeft, size = size, cornerRadius = CornerRadius(radius))
    drawRoundRect(
        color = TocaOutline,
        topLeft = topLeft,
        size = size,
        cornerRadius = CornerRadius(radius),
        style = Stroke(width = strokeW.dp.toPx(), join = StrokeJoin.Round)
    )
}

@Composable
private fun TocaDarkLoftBackdrop(
    liveWindow: Boolean,
    hourOfDay: Int,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val ceilingH = h * 0.13f
        val wallBottom = h * 0.67f
        val strokePx = 2.2.dp.toPx()

        val skyPhase = when {
            !liveWindow -> "night"
            hourOfDay in 5..10 -> "morning"
            hourOfDay in 11..16 -> "day"
            hourOfDay in 17..20 -> "sunset"
            else -> "night"
        }

        val skyColors = when (skyPhase) {
            "morning" -> listOf(Color(0xFF9CD4FA), Color(0xFFFFDFC4))
            "day" -> listOf(Color(0xFF8CCCF7), Color(0xFFDFF2FF))
            "sunset" -> listOf(Color(0xFFE6837A), Color(0xFFF7B886), Color(0xFFFFE5A8))
            else -> listOf(Color(0xFF1A1F3C), Color(0xFF2B2F54), Color(0xFF3A3966))
        }

        // Стена тёмного лофта
        drawRect(Color(0xFF332C40), Offset.Zero, Size(w, wallBottom))

        // Лёгкие декоративные кирпичики на стене (в стиле Toca Boca)
        val brickColor = Color(0xFF2B2537)
        listOf(
            Offset(0.03f, 0.24f), Offset(0.05f, 0.30f), Offset(0.02f, 0.48f),
            Offset(0.76f, 0.22f), Offset(0.84f, 0.27f), Offset(0.80f, 0.50f), Offset(0.90f, 0.44f)
        ).forEach { b ->
            drawRoundRect(
                color = brickColor,
                topLeft = Offset(w * b.x, h * b.y),
                size = Size(w * 0.065f, h * 0.032f),
                cornerRadius = CornerRadius(3.dp.toPx())
            )
        }

        // Потолочная деревянная балка с контуром
        drawRect(Color(0xFF4A3832), Offset.Zero, Size(w, ceilingH))
        drawRect(Color(0xFF5D4840), Offset(0f, 0f), Size(w, ceilingH * 0.38f))
        drawLine(TocaOutline, Offset(0f, ceilingH), Offset(w, ceilingH), strokeWidth = strokePx)

        // Точечные светильники в потолке
        listOf(0.22f, 0.50f, 0.78f).forEach { lx ->
            val cx = w * lx
            drawOval(
                color = Color(0xFFFFE7A8),
                topLeft = Offset(cx - 10.dp.toPx(), ceilingH - 5.dp.toPx()),
                size = Size(20.dp.toPx(), 7.dp.toPx())
            )
            drawOval(
                color = TocaOutline,
                topLeft = Offset(cx - 10.dp.toPx(), ceilingH - 5.dp.toPx()),
                size = Size(20.dp.toPx(), 7.dp.toPx()),
                style = Stroke(width = 1.6.dp.toPx())
            )
        }

        // Панорамное лофт-окно с толстыми скруглёнными рамами
        val winLeft = w * 0.09f
        val winRight = w * 0.71f
        val winTop = ceilingH + 10.dp.toPx()
        val winBottom = wallBottom - 10.dp.toPx()
        val winW = winRight - winLeft
        val winH = winBottom - winTop

        drawRoundRect(
            brush = Brush.verticalGradient(skyColors, startY = winTop, endY = winBottom),
            topLeft = Offset(winLeft, winTop),
            size = Size(winW, winH),
            cornerRadius = CornerRadius(10.dp.toPx())
        )

        // Облачка или луна со звёздами за окном
        if (skyPhase == "night") {
            drawCircle(Color(0xFFFFF0B8), 11.dp.toPx(), Offset(winLeft + winW * 0.80f, winTop + winH * 0.24f))
            drawCircle(Color(0xFF23284A), 9.dp.toPx(), Offset(winLeft + winW * 0.77f, winTop + winH * 0.21f))
            listOf(0.18f to 0.22f, 0.35f to 0.16f, 0.56f to 0.28f, 0.68f to 0.15f).forEach { (sx, sy) ->
                drawCircle(Color(0xFFFFF6D6), 2.2.dp.toPx(), Offset(winLeft + winW * sx, winTop + winH * sy))
            }
        } else {
            val cloudCol = Color.White.copy(alpha = 0.85f)
            drawCircle(cloudCol, 12.dp.toPx(), Offset(winLeft + winW * 0.26f, winTop + winH * 0.28f))
            drawCircle(cloudCol, 15.dp.toPx(), Offset(winLeft + winW * 0.34f, winTop + winH * 0.25f))
            drawCircle(cloudCol, 11.dp.toPx(), Offset(winLeft + winW * 0.42f, winTop + winH * 0.29f))
        }

        // Мультяшные домики-силуэты за окном с тёплыми окошками
        val bCol1 = Color(0xFF23253D)
        val bCol2 = Color(0xFF1A1B2E)
        val bSpecs = listOf(
            Rect(winLeft + winW * 0.04f, winTop + winH * 0.52f, winLeft + winW * 0.24f, winBottom),
            Rect(winLeft + winW * 0.21f, winTop + winH * 0.38f, winLeft + winW * 0.46f, winBottom),
            Rect(winLeft + winW * 0.43f, winTop + winH * 0.56f, winLeft + winW * 0.68f, winBottom),
            Rect(winLeft + winW * 0.65f, winTop + winH * 0.44f, winLeft + winW * 0.94f, winBottom)
        )
        bSpecs.forEachIndexed { idx, rect ->
            drawRoundRect(
                color = if (idx % 2 == 0) bCol1 else bCol2,
                topLeft = rect.topLeft,
                size = rect.size,
                cornerRadius = CornerRadius(4.dp.toPx())
            )
            drawRoundRect(
                color = TocaOutline,
                topLeft = rect.topLeft,
                size = rect.size,
                cornerRadius = CornerRadius(4.dp.toPx()),
                style = Stroke(width = 1.6.dp.toPx())
            )
            // Светящиеся квадратные окошки
            val winGlow = Color(0xFFFFDF8E).copy(alpha = if (skyPhase == "night") 0.85f else 0.4f)
            val cw = rect.width / 3.5f
            for (r in 0..1) {
                for (c in 0..1) {
                    drawRoundRect(
                        color = winGlow,
                        topLeft = Offset(rect.left + cw * (0.6f + c * 1.3f), rect.top + 10.dp.toPx() + r * 14.dp.toPx()),
                        size = Size(cw * 0.7f, 8.dp.toPx()),
                        cornerRadius = CornerRadius(2.dp.toPx())
                    )
                }
            }
        }

        // Переплёт окна (лофт-рама)
        val frameThick = 5.dp.toPx()
        for (i in 1 until 4) {
            val mx = winLeft + winW * (i / 4f)
            drawRect(Color(0xFF231E2D), Offset(mx - frameThick / 2f, winTop), Size(frameThick, winH))
            drawRect(TocaOutline, Offset(mx - frameThick / 2f, winTop), Size(frameThick, winH), style = Stroke(width = 1.4.dp.toPx()))
        }
        drawRect(Color(0xFF231E2D), Offset(winLeft, winTop + winH * 0.28f), Size(winW, frameThick))
        drawRect(TocaOutline, Offset(winLeft, winTop + winH * 0.28f), Size(winW, frameThick), style = Stroke(width = 1.4.dp.toPx()))

        // Внешняя рамка окна
        drawRoundRect(
            color = TocaOutline,
            topLeft = Offset(winLeft, winTop),
            size = Size(winW, winH),
            cornerRadius = CornerRadius(10.dp.toPx()),
            style = Stroke(width = 3.dp.toPx(), join = StrokeJoin.Round)
        )

        // Подоконник
        tocaRoundRect(
            color = Color(0xFF5D4840),
            topLeft = Offset(winLeft - 6.dp.toPx(), winBottom - 2.dp.toPx()),
            size = Size(winW + 12.dp.toPx(), 10.dp.toPx()),
            radius = 4.dp.toPx()
        )

        // Встроенные настенные полки справа
        val shelfLeft = winRight + 14.dp.toPx()
        val shelfW = w - shelfLeft - 12.dp.toPx()
        if (shelfW > 28f) {
            listOf(0.32f, 0.48f).forEach { syFrac ->
                val sy = h * syFrac
                tocaRoundRect(
                    color = Color(0xFF6B5246),
                    topLeft = Offset(shelfLeft, sy),
                    size = Size(shelfW, 8.dp.toPx()),
                    radius = 4.dp.toPx()
                )
            }
            // Маленькие книжки на верхней полке
            val topY = h * 0.32f
            tocaRoundRect(Color(0xFF8E7CC3), Offset(shelfLeft + 8.dp.toPx(), topY - 18.dp.toPx()), Size(9.dp.toPx(), 18.dp.toPx()), 2.dp.toPx(), 1.6f)
            tocaRoundRect(Color(0xFFD98A9C), Offset(shelfLeft + 18.dp.toPx(), topY - 15.dp.toPx()), Size(8.dp.toPx(), 15.dp.toPx()), 2.dp.toPx(), 1.6f)
            tocaRoundRect(Color(0xFF7CB89E), Offset(shelfLeft + 27.dp.toPx(), topY - 20.dp.toPx()), Size(9.dp.toPx(), 20.dp.toPx()), 2.dp.toPx(), 1.6f)
        }

        // Плинтус
        drawRect(Color(0xFF4A3A35), Offset(0f, wallBottom - 9.dp.toPx()), Size(w, 9.dp.toPx()))
        drawLine(TocaOutline, Offset(0f, wallBottom - 9.dp.toPx()), Offset(w, wallBottom - 9.dp.toPx()), strokeWidth = 1.8.dp.toPx())
        drawLine(TocaOutline, Offset(0f, wallBottom), Offset(w, wallBottom), strokeWidth = strokePx)

        // Деревянный пол тёмного лофта с прорисованными досками
        drawRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF634B3E), Color(0xFF4D392F)), startY = wallBottom, endY = h),
            topLeft = Offset(0f, wallBottom),
            size = Size(w, h - wallBottom)
        )
        val floorH = h - wallBottom
        val plankStroke = 1.4.dp.toPx()
        listOf(0.24f, 0.50f, 0.76f).forEachIndexed { idx, frac ->
            val py = wallBottom + floorH * frac
            drawLine(TocaOutline.copy(alpha = 0.55f), Offset(0f, py), Offset(w, py), strokeWidth = plankStroke)
            val seamX = w * (if (idx % 2 == 0) 0.34f else 0.66f)
            drawLine(TocaOutline.copy(alpha = 0.45f), Offset(seamX, py), Offset(seamX, py + floorH * 0.24f), strokeWidth = plankStroke)
        }

        // Уютный ковёр с контуром и строчкой
        val rugW = w * 0.58f
        val rugH = floorH * 0.56f
        val rugLeft = w * 0.16f
        val rugTop = wallBottom + floorH * 0.22f
        tocaRoundRect(Color(0xFF5A4E6E), Offset(rugLeft, rugTop), Size(rugW, rugH), 14.dp.toPx(), 2.2f)
        val inset = 7.dp.toPx()
        drawRoundRect(
            color = Color(0xFF6E6185),
            topLeft = Offset(rugLeft + inset, rugTop + inset),
            size = Size((rugW - inset * 2).coerceAtLeast(1f), (rugH - inset * 2).coerceAtLeast(1f)),
            cornerRadius = CornerRadius(10.dp.toPx())
        )
    }
}

// ---------------- Рисование мебели и вещей в стиле Toca Boca ----------------

@Composable
private fun TocaPropCanvas(
    propId: String,
    lightsDimmed: Boolean = false,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = (minOf(w, h) * 0.045f).coerceIn(1.5.dp.toPx(), 2.8.dp.toPx())
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)

        fun rr(col: Color, x: Float, y: Float, rw: Float, rh: Float, r: Float = minOf(rw, rh) * 0.25f) {
            drawRoundRect(col, Offset(x, y), Size(rw, rh), CornerRadius(r))
            drawRoundRect(TocaOutline, Offset(x, y), Size(rw, rh), CornerRadius(r), style = stroke)
        }

        fun circ(col: Color, cx: Float, cy: Float, rad: Float) {
            drawCircle(col, rad, Offset(cx, cy))
            drawCircle(TocaOutline, rad, Offset(cx, cy), style = stroke)
        }

        when (propId) {
            "sofa" -> {
                // Ножки
                rr(Color(0xFF5A4236), w * 0.12f, h * 0.80f, w * 0.08f, h * 0.16f, 4f)
                rr(Color(0xFF5A4236), w * 0.80f, h * 0.80f, w * 0.08f, h * 0.16f, 4f)
                // Спинка
                rr(Color(0xFFD9D0C7), w * 0.10f, h * 0.16f, w * 0.80f, h * 0.44f, h * 0.16f)
                // Подлокотники
                rr(Color(0xFFC8BEB5), w * 0.04f, h * 0.34f, w * 0.16f, h * 0.48f, w * 0.07f)
                rr(Color(0xFFC8BEB5), w * 0.80f, h * 0.34f, w * 0.16f, h * 0.48f, w * 0.07f)
                // Сиденье
                rr(Color(0xFFE7DFD7), w * 0.16f, h * 0.50f, w * 0.68f, h * 0.34f, h * 0.10f)
                drawLine(TocaOutline, Offset(w * 0.50f, h * 0.52f), Offset(w * 0.50f, h * 0.82f), strokeWidth = sw * 0.8f)
                // Декоративные подушки
                rr(Color(0xFF8E7CC3), w * 0.19f, h * 0.30f, w * 0.17f, h * 0.24f, h * 0.08f)
                rr(Color(0xFFD98A9C), w * 0.64f, h * 0.32f, w * 0.17f, h * 0.22f, h * 0.08f)
            }

            "bed" -> {
                // Изголовье
                rr(Color(0xFF5E463A), w * 0.08f, h * 0.10f, w * 0.84f, h * 0.45f, h * 0.10f)
                // Матрас и основание
                rr(Color(0xFFF3ECE4), w * 0.08f, h * 0.44f, w * 0.84f, h * 0.34f, h * 0.08f)
                // Одеяло
                rr(Color(0xFF8572B8), w * 0.06f, h * 0.54f, w * 0.88f, h * 0.34f, h * 0.10f)
                // Подушки
                rr(Color(0xFFFFFCF7), w * 0.16f, h * 0.32f, w * 0.30f, h * 0.18f, h * 0.08f)
                rr(Color(0xFFFFFCF7), w * 0.54f, h * 0.32f, w * 0.30f, h * 0.18f, h * 0.08f)
                // Ножки
                rr(Color(0xFF4A362C), w * 0.12f, h * 0.84f, w * 0.09f, h * 0.12f, 3f)
                rr(Color(0xFF4A362C), w * 0.79f, h * 0.84f, w * 0.09f, h * 0.12f, 3f)
            }

            "armchair" -> {
                rr(Color(0xFF5A4236), w * 0.18f, h * 0.78f, w * 0.12f, h * 0.18f, 4f)
                rr(Color(0xFF5A4236), w * 0.70f, h * 0.78f, w * 0.12f, h * 0.18f, 4f)
                rr(Color(0xFF7B6B9E), w * 0.16f, h * 0.14f, w * 0.68f, h * 0.50f, w * 0.18f)
                rr(Color(0xFF6B5B8C), w * 0.06f, h * 0.40f, w * 0.18f, h * 0.42f, w * 0.08f)
                rr(Color(0xFF6B5B8C), w * 0.76f, h * 0.40f, w * 0.18f, h * 0.42f, w * 0.08f)
                rr(Color(0xFF9685BC), w * 0.20f, h * 0.52f, w * 0.60f, h * 0.30f, w * 0.10f)
            }

            "table" -> {
                rr(Color(0xFF4A372E), w * 0.14f, h * 0.42f, w * 0.10f, h * 0.52f, 4f)
                rr(Color(0xFF4A372E), w * 0.76f, h * 0.42f, w * 0.10f, h * 0.52f, 4f)
                rr(Color(0xFF7D5E4C), w * 0.05f, h * 0.20f, w * 0.90f, h * 0.26f, h * 0.10f)
                drawLine(Color(0xFF9C7A65), Offset(w * 0.12f, h * 0.28f), Offset(w * 0.88f, h * 0.28f), strokeWidth = sw * 0.7f, cap = StrokeCap.Round)
            }

            "desk" -> {
                rr(Color(0xFF4A3830), w * 0.08f, h * 0.28f, w * 0.10f, h * 0.66f, 4f)
                rr(Color(0xFF5D473C), w * 0.64f, h * 0.28f, w * 0.28f, h * 0.66f, 6f)
                drawLine(TocaOutline, Offset(w * 0.64f, h * 0.50f), Offset(w * 0.92f, h * 0.50f), strokeWidth = sw * 0.8f)
                drawLine(TocaOutline, Offset(w * 0.64f, h * 0.72f), Offset(w * 0.92f, h * 0.72f), strokeWidth = sw * 0.8f)
                circ(Color(0xFFD9C7B8), w * 0.78f, h * 0.39f, w * 0.025f)
                circ(Color(0xFFD9C7B8), w * 0.78f, h * 0.61f, w * 0.025f)
                rr(Color(0xFF856552), w * 0.04f, h * 0.14f, w * 0.92f, h * 0.18f, 6f)
            }

            "shelf" -> {
                rr(Color(0xFF5A4338), w * 0.08f, h * 0.05f, w * 0.84f, h * 0.90f, 8f)
                rr(Color(0xFF3E2E27), w * 0.15f, h * 0.11f, w * 0.70f, h * 0.78f, 4f)
                listOf(0.36f, 0.62f).forEach { f ->
                    rr(Color(0xFF7D5E4C), w * 0.13f, h * f, w * 0.74f, h * 0.06f, 3f)
                }
                // Книжки на полках
                rr(Color(0xFF9E84F5), w * 0.20f, h * 0.18f, w * 0.13f, h * 0.18f, 3f)
                rr(Color(0xFFE07A8E), w * 0.34f, h * 0.20f, w * 0.12f, h * 0.16f, 3f)
                rr(Color(0xFF69B596), w * 0.52f, h * 0.44f, w * 0.13f, h * 0.18f, 3f)
                rr(Color(0xFFE6B566), w * 0.66f, h * 0.46f, w * 0.12f, h * 0.16f, 3f)
                circ(Color(0xFF7CB89E), w * 0.32f, h * 0.78f, w * 0.11f)
            }

            "tv" -> {
                // Тумба
                rr(Color(0xFF5C453A), w * 0.06f, h * 0.60f, w * 0.88f, h * 0.30f, 8f)
                drawLine(TocaOutline, Offset(w * 0.50f, h * 0.60f), Offset(w * 0.50f, h * 0.90f), strokeWidth = sw * 0.8f)
                // Ножка и экран
                rr(Color(0xFF2D2738), w * 0.44f, h * 0.48f, w * 0.12f, h * 0.14f, 3f)
                rr(Color(0xFF2B2638), w * 0.12f, h * 0.08f, w * 0.76f, h * 0.44f, 8f)
                rr(Color(0xFF4C436E), w * 0.17f, h * 0.13f, w * 0.66f, h * 0.34f, 5f)
                drawLine(Color.White.copy(alpha = 0.25f), Offset(w * 0.24f, h * 0.20f), Offset(w * 0.36f, h * 0.36f), strokeWidth = sw * 1.4f, cap = StrokeCap.Round)
            }

            "mirror" -> {
                val framePath = Path().apply {
                    moveTo(w * 0.14f, h * 0.94f)
                    lineTo(w * 0.14f, h * 0.34f)
                    arcTo(Rect(w * 0.14f, h * 0.06f, w * 0.86f, h * 0.62f), 180f, 180f, false)
                    lineTo(w * 0.86f, h * 0.94f)
                    close()
                }
                drawPath(framePath, Color(0xFFB79976))
                drawPath(framePath, TocaOutline, style = stroke)
                val glassPath = Path().apply {
                    moveTo(w * 0.22f, h * 0.88f)
                    lineTo(w * 0.22f, h * 0.36f)
                    arcTo(Rect(w * 0.22f, h * 0.13f, w * 0.78f, h * 0.58f), 180f, 180f, false)
                    lineTo(w * 0.78f, h * 0.88f)
                    close()
                }
                drawPath(glassPath, Color(0xFFC5DFF5))
                drawPath(glassPath, TocaOutline, style = Stroke(width = sw * 0.8f))
                drawLine(Color.White.copy(alpha = 0.65f), Offset(w * 0.32f, h * 0.32f), Offset(w * 0.62f, h * 0.18f), strokeWidth = sw * 1.4f, cap = StrokeCap.Round)
                drawLine(Color.White.copy(alpha = 0.45f), Offset(w * 0.30f, h * 0.50f), Offset(w * 0.68f, h * 0.34f), strokeWidth = sw, cap = StrokeCap.Round)
            }

            "pouf" -> {
                rr(Color(0xFFD98A9C), w * 0.08f, h * 0.26f, w * 0.84f, h * 0.62f, h * 0.28f)
                drawArc(
                    color = Color(0xFFEBA8B7),
                    startAngle = 200f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(w * 0.18f, h * 0.34f),
                    size = Size(w * 0.64f, h * 0.24f),
                    style = Stroke(width = sw * 1.2f, cap = StrokeCap.Round)
                )
            }

            "lamp" -> {
                // Подставка и стойка
                rr(Color(0xFF3E354A), w * 0.24f, h * 0.86f, w * 0.52f, h * 0.10f, 6f)
                rr(Color(0xFF3E354A), w * 0.45f, h * 0.36f, w * 0.10f, h * 0.52f, 4f)
                // Абажур (трапеция)
                val shade = Path().apply {
                    moveTo(w * 0.24f, h * 0.08f)
                    lineTo(w * 0.76f, h * 0.08f)
                    lineTo(w * 0.90f, h * 0.40f)
                    lineTo(w * 0.10f, h * 0.40f)
                    close()
                }
                drawPath(shade, if (lightsDimmed) Color(0xFFFFDF8E) else Color(0xFFFFF1C7))
                drawPath(shade, TocaOutline, style = stroke)
            }

            "garland" -> {
                val cord = Path().apply {
                    moveTo(w * 0.04f, h * 0.20f)
                    quadraticTo(w * 0.50f, h * 0.62f, w * 0.96f, h * 0.20f)
                }
                drawPath(cord, TocaOutline, style = stroke)
                listOf(0.14f to 0.34f, 0.32f to 0.48f, 0.50f to 0.54f, 0.68f to 0.48f, 0.86f to 0.34f).forEach { (bx, by) ->
                    circ(Color(0xFFFFE599), w * bx, h * (by + 0.14f), minOf(w, h) * 0.15f)
                }
            }

            "candle" -> {
                rr(Color(0xFFDCEBF5).copy(alpha = 0.88f), w * 0.16f, h * 0.34f, w * 0.68f, h * 0.60f, 10f)
                rr(Color(0xFFFFF4E0), w * 0.22f, h * 0.48f, w * 0.56f, h * 0.42f, 6f)
                // Пламя
                val flame = Path().apply {
                    moveTo(w * 0.50f, h * 0.08f)
                    quadraticTo(w * 0.68f, h * 0.26f, w * 0.50f, h * 0.36f)
                    quadraticTo(w * 0.32f, h * 0.26f, w * 0.50f, h * 0.08f)
                    close()
                }
                drawPath(flame, Color(0xFFFFC95C))
                drawPath(flame, TocaOutline, style = stroke)
            }

            "monstera" -> {
                // Листья
                circ(Color(0xFF5FA87C), w * 0.28f, h * 0.42f, w * 0.20f)
                circ(Color(0xFF72BA8F), w * 0.72f, h * 0.40f, w * 0.20f)
                circ(Color(0xFF4D946A), w * 0.50f, h * 0.26f, w * 0.22f)
                // Горшок
                val pot = Path().apply {
                    moveTo(w * 0.22f, h * 0.56f)
                    lineTo(w * 0.78f, h * 0.56f)
                    lineTo(w * 0.70f, h * 0.94f)
                    lineTo(w * 0.30f, h * 0.94f)
                    close()
                }
                drawPath(pot, Color(0xFFD68C6B))
                drawPath(pot, TocaOutline, style = stroke)
                rr(Color(0xFFE39E7E), w * 0.18f, h * 0.52f, w * 0.64f, h * 0.12f, 5f)
            }

            "cactus" -> {
                rr(Color(0xFF6EB583), w * 0.32f, h * 0.16f, w * 0.36f, h * 0.54f, w * 0.18f)
                rr(Color(0xFF6EB583), w * 0.12f, h * 0.34f, w * 0.22f, h * 0.22f, w * 0.10f)
                rr(Color(0xFF6EB583), w * 0.66f, h * 0.28f, w * 0.22f, h * 0.24f, w * 0.10f)
                circ(Color(0xFFFFA8C5), w * 0.50f, h * 0.14f, w * 0.10f)
                rr(Color(0xFFD68C6B), w * 0.22f, h * 0.64f, w * 0.56f, h * 0.30f, 7f)
            }

            "clock" -> {
                circ(Color(0xFF5D4840), w * 0.5f, h * 0.5f, minOf(w, h) * 0.44f)
                circ(Color(0xFFFFF8EE), w * 0.5f, h * 0.5f, minOf(w, h) * 0.35f)
                drawLine(TocaOutline, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.5f, h * 0.26f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(TocaOutline, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.68f, h * 0.56f), strokeWidth = sw, cap = StrokeCap.Round)
                circ(TocaOutline, w * 0.5f, h * 0.5f, sw * 0.8f)
            }

            "poster" -> {
                rr(Color(0xFF4A3832), w * 0.08f, h * 0.06f, w * 0.84f, h * 0.88f, 8f)
                rr(Color(0xFFF7EFE6), w * 0.16f, h * 0.13f, w * 0.68f, h * 0.74f, 4f)
                circ(Color(0xFFE07A8E), w * 0.46f, h * 0.42f, w * 0.16f)
                rr(Color(0xFF8E7CC3), w * 0.26f, h * 0.56f, w * 0.48f, h * 0.20f, 6f)
            }

            "books" -> {
                rr(Color(0xFF7B6B9E), w * 0.08f, h * 0.62f, w * 0.84f, h * 0.28f, 5f)
                rr(Color(0xFFD98A9C), w * 0.12f, h * 0.38f, w * 0.76f, h * 0.26f, 5f)
                rr(Color(0xFF6EB596), w * 0.18f, h * 0.14f, w * 0.64f, h * 0.26f, 5f)
            }

            "laptop" -> {
                rr(Color(0xFF494359), w * 0.14f, h * 0.10f, w * 0.72f, h * 0.58f, 7f)
                rr(Color(0xFF9AC5F4), w * 0.20f, h * 0.17f, w * 0.60f, h * 0.44f, 4f)
                rr(Color(0xFF68607A), w * 0.04f, h * 0.68f, w * 0.92f, h * 0.22f, 6f)
            }

            "guitar" -> {
                rr(Color(0xFF5A4236), w * 0.42f, h * 0.06f, w * 0.16f, h * 0.46f, 4f)
                circ(Color(0xFFD99A6C), w * 0.50f, h * 0.62f, w * 0.28f)
                circ(Color(0xFFD99A6C), w * 0.50f, h * 0.76f, w * 0.34f)
                circ(Color(0xFF4A3329), w * 0.50f, h * 0.66f, w * 0.11f)
            }

            "mug" -> {
                drawArc(
                    color = TocaOutline,
                    startAngle = -70f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(w * 0.64f, h * 0.36f),
                    size = Size(w * 0.28f, h * 0.36f),
                    style = Stroke(width = sw * 1.4f, cap = StrokeCap.Round)
                )
                rr(Color(0xFFF5E6D3), w * 0.14f, h * 0.28f, w * 0.60f, h * 0.62f, 10f)
                rr(Color(0xFFD98A9C), w * 0.14f, h * 0.48f, w * 0.60f, h * 0.18f, 2f)
            }

            "cake" -> {
                rr(Color(0xFFF2ECE6), w * 0.06f, h * 0.72f, w * 0.88f, h * 0.18f, 8f)
                rr(Color(0xFFFFD8A8), w * 0.16f, h * 0.32f, w * 0.68f, h * 0.42f, 8f)
                rr(Color(0xFFFFB5C9), w * 0.14f, h * 0.26f, w * 0.72f, h * 0.18f, 7f)
                circ(Color(0xFFE0526D), w * 0.50f, h * 0.18f, w * 0.10f)
            }

            "cat" -> {
                // Хвост
                drawArc(
                    color = TocaOutline,
                    startAngle = -60f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(w * 0.64f, h * 0.38f),
                    size = Size(w * 0.28f, h * 0.44f),
                    style = Stroke(width = sw * 2.2f, cap = StrokeCap.Round)
                )
                // Тело
                rr(Color(0xFFF2B880), w * 0.20f, h * 0.44f, w * 0.56f, h * 0.46f, w * 0.24f)
                // Ушки
                val ears = Path().apply {
                    moveTo(w * 0.26f, h * 0.32f); lineTo(w * 0.22f, h * 0.10f); lineTo(w * 0.42f, h * 0.22f); close()
                    moveTo(w * 0.70f, h * 0.32f); lineTo(w * 0.74f, h * 0.10f); lineTo(w * 0.54f, h * 0.22f); close()
                }
                drawPath(ears, Color(0xFFF2B880))
                drawPath(ears, TocaOutline, style = stroke)
                // Голова
                circ(Color(0xFFF2B880), w * 0.48f, h * 0.36f, w * 0.24f)
                // Глазки и носик
                drawCircle(TocaOutline, sw * 0.9f, Offset(w * 0.39f, h * 0.35f))
                drawCircle(TocaOutline, sw * 0.9f, Offset(w * 0.57f, h * 0.35f))
                drawCircle(Color(0xFFE07A8E), sw * 0.8f, Offset(w * 0.48f, h * 0.41f))
            }

            "dog" -> {
                rr(Color(0xFFD6A882), w * 0.20f, h * 0.46f, w * 0.58f, h * 0.44f, w * 0.22f)
                rr(Color(0xFF9C7254), w * 0.14f, h * 0.22f, w * 0.18f, h * 0.32f, 8f)
                rr(Color(0xFF9C7254), w * 0.66f, h * 0.22f, w * 0.18f, h * 0.32f, 8f)
                circ(Color(0xFFD6A882), w * 0.49f, h * 0.36f, w * 0.24f)
                drawCircle(TocaOutline, sw * 0.9f, Offset(w * 0.40f, h * 0.34f))
                drawCircle(TocaOutline, sw * 0.9f, Offset(w * 0.58f, h * 0.34f))
                drawCircle(TocaOutline, sw * 1.1f, Offset(w * 0.49f, h * 0.42f))
            }

            "bunny" -> {
                rr(Color(0xFFF7F2EC), w * 0.24f, h * 0.06f, w * 0.18f, h * 0.40f, w * 0.09f)
                rr(Color(0xFFF7F2EC), w * 0.58f, h * 0.06f, w * 0.18f, h * 0.40f, w * 0.09f)
                rr(Color(0xFFF7F2EC), w * 0.20f, h * 0.50f, w * 0.60f, h * 0.42f, w * 0.25f)
                circ(Color(0xFFF7F2EC), w * 0.50f, h * 0.42f, w * 0.24f)
                drawCircle(TocaOutline, sw * 0.9f, Offset(w * 0.41f, h * 0.41f))
                drawCircle(TocaOutline, sw * 0.9f, Offset(w * 0.59f, h * 0.41f))
                drawCircle(Color(0xFFFFA8C5), sw * 0.9f, Offset(w * 0.50f, h * 0.47f))
            }

            else -> {
                rr(Color(0xFF8E7CC3), w * 0.15f, h * 0.15f, w * 0.70f, h * 0.70f, 12f)
            }
        }
    }
}

// ---------------- Диалоги ----------------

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
                            if (active) Icon(Icons.Default.Check, null, tint = TocaOutline, modifier = Modifier.size(16.dp))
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
    onPickProp: (TocaPropDef) -> Unit
) {
    val palette = LocalAppPalette.current
    val categories = listOf("Все", "Мебель", "Свет", "Декор", "Хобби", "Еда", "Питомцы")
    var selectedCat by remember { mutableStateOf("Все") }
    val filtered = if (selectedCat == "Все") TocaCatalog else TocaCatalog.filter { it.category == selectedCat }

    Dialog(onDismissRequest = onDismiss) {
        Surface(color = palette.surface, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Каталог вещей", color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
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
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.height(340.dp),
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
                                .padding(vertical = 8.dp, horizontal = 6.dp)
                        ) {
                            TocaPropCanvas(
                                propId = prop.id,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                prop.label,
                                color = palette.ink,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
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
