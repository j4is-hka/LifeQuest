world_screen_kt = r'''package com.lifequest.app

import android.content.Context
import android.content.SharedPreferences
import android.graphics.BitmapFactory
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

// ---------------- Модели 2D-комнаты со спрайтами из assets ----------------

data class RoomItem(
    val id: String,
    val type: String, // "asset", "image", "note"
    val value: String, // имя файла в assets/room_props, имя файла из галереи или текст стикера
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

private val TocaOutline = Color(0xFF1E1826)

private val NoteColors = listOf(
    0xFFFFF3B0L,
    0xFFFFD6E8L,
    0xFFD3F4E2L,
    0xFFE5DCFFL,
    0xFFD4ECFFL
)

// ---------------- Фигурные формы для фото из галереи ----------------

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

// ---------------- Загрузка ассетов из assets/ ----------------

private fun loadAssetBitmap(context: Context, assetPath: String): ImageBitmap? {
    return try {
        context.assets.open(assetPath).use { stream ->
            BitmapFactory.decodeStream(stream)?.asImageBitmap()
        }
    } catch (_: Throwable) {
        null
    }
}

private fun listRoomPropAssets(context: Context): List<String> {
    return try {
        context.assets.list("room_props")
            ?.filter { it.endsWith(".png", ignoreCase = true) || it.endsWith(".webp", ignoreCase = true) }
            ?.sorted()
            ?: emptyList()
    } catch (_: Throwable) {
        emptyList()
    }
}

private fun categoryForAssetFile(fileName: String): String = when {
    fileName.startsWith("cute_", ignoreCase = true) -> "Милота"
    fileName.startsWith("study_", ignoreCase = true) -> "Учёба"
    fileName.startsWith("decor_", ignoreCase = true) -> "Декор"
    else -> "Другое"
}

// ---------------- Стартовое состояние и сохранение ----------------

private const val LOFT_ROOM_ID = "bedroom"

internal fun defaultRoomItemsFor(roomId: String = LOFT_ROOM_ID): List<RoomItem> = emptyList()

internal fun defaultRoomStates(): Map<String, RoomState> = mapOf(
    LOFT_ROOM_ID to RoomState(
        id = LOFT_ROOM_ID,
        wallpaperId = "custom_asset_bg",
        lightsDimmed = false,
        items = emptyList()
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
    val type = obj.optString("type", "asset")
    if (type !in setOf("asset", "image", "note")) return null
    val value = obj.optString("value", "")
    if (value.isBlank() && type != "note") return null
    return RoomItem(
        id = obj.optString("id", UUID.randomUUID().toString().take(8)),
        type = type,
        value = value,
        label = obj.optString("label", "Вещь"),
        xFraction = obj.optDouble("x", 0.5).toFloat().coerceIn(0.05f, 0.95f),
        yFraction = obj.optDouble("y", 0.65).toFloat().coerceIn(0.06f, 0.95f),
        scale = obj.optDouble("scale", 1.0).toFloat().coerceIn(0.35f, 2.8f),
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
    prefs.edit().putString("room_assets_2d_json", roomObj.toString()).apply()
}

internal fun loadRoomStates(prefs: SharedPreferences): Map<String, RoomState> {
    val raw = prefs.getString("room_assets_2d_json", null)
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
        mapOf(LOFT_ROOM_ID to RoomState(LOFT_ROOM_ID, "custom_asset_bg", dimmed, list))
    } catch (_: Exception) {
        defaultRoomStates()
    }
}

private fun roomItemBaseDp(item: RoomItem): Float = when (item.type) {
    "asset" -> 76f * item.scale
    "image" -> if (item.frameStyle == 6) 104f * item.scale else 92f * item.scale
    else -> 86f * item.scale
}

// ---------------- Экран комнаты ----------------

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
        ?: RoomState(LOFT_ROOM_ID, "custom_asset_bg", false, emptyList())
    val items = currentRoom.items

    var selectedId by remember { mutableStateOf<String?>(null) }
    var locked by remember { mutableStateOf(false) }
    var showCatalog by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var editingNoteItem by remember { mutableStateOf<RoomItem?>(null) }
    var editingCaptionItem by remember { mutableStateOf<RoomItem?>(null) }

    // Фон комнаты из assets/room_bg.png
    var roomBgBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(Unit) {
        roomBgBitmap = withContext(Dispatchers.IO) { loadAssetBitmap(context, "room_bg.png") }
    }

    // Список всех PNG-вещей в assets/room_props/
    val availableAssets = remember { listRoomPropAssets(context) }

    // Кэши картинок (из галереи и из assets/room_props/)
    val galleryBitmapCache = remember { mutableStateMapOf<String, ImageBitmap>() }
    val assetBitmapCache = remember { mutableStateMapOf<String, ImageBitmap>() }

    LaunchedEffect(resetVersion) {
        if (resetVersion > 0) {
            selectedId = null
            galleryBitmapCache.clear()
        }
    }

    val usedGalleryFiles = items.filter { it.type == "image" }.map { it.value }.distinct()
    LaunchedEffect(usedGalleryFiles, resetVersion) {
        usedGalleryFiles.forEach { fileName ->
            if (!galleryBitmapCache.containsKey(fileName)) {
                val loaded = withContext(Dispatchers.IO) { loadBitmapFromDir(context, "room_items", fileName) }
                if (loaded != null) galleryBitmapCache[fileName] = loaded
            }
        }
    }

    val usedAssetFiles = items.filter { it.type == "asset" }.map { it.value }.distinct()
    LaunchedEffect(usedAssetFiles) {
        usedAssetFiles.forEach { fileName ->
            if (!assetBitmapCache.containsKey(fileName)) {
                val loaded = withContext(Dispatchers.IO) { loadAssetBitmap(context, "room_props/$fileName") }
                if (loaded != null) assetBitmapCache[fileName] = loaded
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
                    if (bmp != null) galleryBitmapCache[fileName] = bmp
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
                    Toast.makeText(context, "Вещь добавлена в комнату", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Не удалось загрузить картинку", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val selectedItem = items.find { it.id == selectedId }

    Column(Modifier.fillMaxSize()) {
        // Шапка
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Комната: $userName",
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
                        updateCurrentRoom({ it.copy(lightsDimmed = !it.lightsDimmed) })
                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lightbulb,
                        contentDescription = "Вечерний свет",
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
                text = "1 палец — двигать · 2 пальца — масштаб и поворот · кнопки «Выше/Ниже» меняют слои.",
                color = palette.muted,
                fontSize = 10.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
            )
        }

        // Горизонтальная 2D-сцена 4:3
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

            fun hitTest(pos: Offset): RoomItem? {
                return latestItems
                    .sortedByDescending { it.zIndex }
                    .firstOrNull { item ->
                        val cx = item.xFraction * roomWPx
                        val cy = item.yFraction * roomHPx
                        val half = maxOf(
                            with(density) { roomItemBaseDp(item).dp.toPx() } / 2f,
                            with(density) { 26.dp.toPx() }
                        )
                        abs(pos.x - cx) <= half && abs(pos.y - cy) <= half
                    }
            }

            Box(
                modifier = Modifier
                    .size(width = targetW, height = targetH)
                    .clip(RoundedCornerShape(22.dp))
                    .border(2.dp, TocaOutline, RoundedCornerShape(22.dp))
                    .background(Color(0xFF282334))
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
                                                        scale = (it.scale * zoom).coerceIn(0.35f, 2.8f),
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
                            } else if (!latestLocked) {
                                selectedId = hitOnDown?.id
                            }
                        }
                    }
            ) {
                // Фон комнаты из assets/room_bg.png
                if (roomBgBitmap != null) {
                    Image(
                        bitmap = roomBgBitmap!!,
                        contentDescription = "Комната",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            "Загрузи room_bg.png в app/src/main/assets/",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                // Предметы по слоям (zIndex)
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
                            "asset" -> {
                                val bmp = assetBitmapCache[item.value]
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = item.label,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(2.dp)
                                            .graphicsLayer { scaleX = if (item.flipped) -1f else 1f }
                                    )
                                }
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
                                val bmp = galleryBitmapCache[item.value]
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
                }

                // Вечерний уютный свет
                if (currentRoom.lightsDimmed) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(Color(0xFF0E091A).copy(alpha = 0.40f))
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFFFFE599).copy(alpha = 0.24f), Color.Transparent),
                                center = Offset(size.width * 0.5f, size.height * 0.35f),
                                radius = size.width * 0.50f
                            ),
                            radius = size.width * 0.50f,
                            center = Offset(size.width * 0.5f, size.height * 0.35f)
                        )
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
                            mutateSelected { it.copy(scale = (it.scale - 0.15f).coerceAtLeast(0.35f)) }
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
                                        galleryBitmapCache.remove(removed.value)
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
                        onClick = { showCatalog = true },
                        modifier = Modifier.weight(1.25f),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.Chair, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Вещи (${availableAssets.size})", fontSize = 11.sp, maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1.0f),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = palette.surfaceSoft,
                            contentColor = palette.ink
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, null, modifier = Modifier.size(16.dp), tint = palette.accent)
                        Spacer(Modifier.width(5.dp))
                        Text("Галерея", fontSize = 11.sp, maxLines = 1)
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
        AssetCatalogDialog(
            assetFiles = availableAssets,
            bitmapCache = assetBitmapCache,
            onDismiss = { showCatalog = false },
            onPickAsset = { fileName ->
                val nextZ = (items.maxOfOrNull { it.zIndex } ?: 0) + 1
                val jitter = ((items.size % 5) - 2) * 0.045f
                val created = RoomItem(
                    id = "ast_${UUID.randomUUID().toString().take(8)}",
                    type = "asset",
                    value = fileName,
                    label = categoryForAssetFile(fileName),
                    xFraction = (0.50f + jitter).coerceIn(0.2f, 0.8f),
                    yFraction = 0.68f,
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

// ---------------- Диалоги ----------------

@Composable
private fun AssetCatalogDialog(
    assetFiles: List<String>,
    bitmapCache: MutableMap<String, ImageBitmap>,
    onDismiss: () -> Unit,
    onPickAsset: (String) -> Unit
) {
    val palette = LocalAppPalette.current
    val context = LocalContext.current
    val categories = remember(assetFiles) {
        val cats = assetFiles.map { categoryForAssetFile(it) }.distinct()
        listOf("Все") + listOf("Милота", "Учёба", "Декор", "Другое").filter { it in cats }
    }
    var selectedCat by remember { mutableStateOf("Все") }
    val filtered = remember(selectedCat, assetFiles) {
        if (selectedCat == "Все") assetFiles else assetFiles.filter { categoryForAssetFile(it) == selectedCat }
    }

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
                if (assetFiles.isEmpty()) {
                    Text(
                        "Папка app/src/main/assets/room_props/ пуста. Распакуй туда PNG из room_assets.zip.",
                        color = palette.muted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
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
                        modifier = Modifier.height(360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtered, key = { it }) { fileName ->
                            val bmp = bitmapCache[fileName]
                            LaunchedEffect(fileName) {
                                if (!bitmapCache.containsKey(fileName)) {
                                    val loaded = withContext(Dispatchers.IO) {
                                        loadAssetBitmap(context, "room_props/$fileName")
                                    }
                                    if (loaded != null) bitmapCache[fileName] = loaded
                                }
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.bg)
                                    .clickable { onPickAsset(fileName) }
                                    .padding(6.dp)
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = fileName,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                }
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
'''

with open("WorldScreen.kt", "w", encoding="utf-8") as f:
    f.write(world_screen_kt)

print("WorldScreen.kt:", len(world_screen_kt), "chars,", world_screen_kt.count("\n") + 1, "lines")
print("Braces diff:", world_screen_kt.count("{") - world_screen_kt.count("}"))
print("Parens diff:", world_screen_kt.count("(") - world_screen_kt.count(")"))
