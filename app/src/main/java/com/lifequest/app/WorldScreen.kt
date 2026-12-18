package com.lifequest.app

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalTime
import java.util.UUID
import kotlin.math.roundToInt

// ---------------- Модели 3D-комнаты ----------------

data class RoomItem(
    val id: String,
    val type: String, // "mesh3d" или "image"
    val value: String, // тип 3D-мебели ("sofa", "bed", "lamp"...) или имя PNG-файла из галереи
    val label: String,
    val xFraction: Float,
    val yFraction: Float,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val flipped: Boolean = false,
    val zIndex: Int = 0,
    val frameStyle: Int = 0, // уровень высоты (0..6) в 3D
    val caption: String = "",
    val noteColorHex: Long = 0xFFFFF3B0L
)

data class RoomMeta(val id: String, val name: String, val emoji: String, val defaultWallpaper: String)

internal val RoomList = listOf(
    RoomMeta("bedroom", "Квартира", "🏠", "apartment"),
    RoomMeta("workshop", "Студия", "🛠️", "glass_studio"),
    RoomMeta("kitchen", "Терраса", "🌃", "sunset_city")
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
    val previewTop: Color,
    val previewBottom: Color
)

internal val RoomWallpapers = listOf(
    RoomWallpaper("apartment", "3D-Квартира (GLTF)", Color(0xFFD6C8B8), Color(0xFF4A3D34)),
    RoomWallpaper("dark_loft", "Тёмный лофт", Color(0xFF1F1C2C), Color(0xFF3A2C24)),
    RoomWallpaper("glass_studio", "Стеклянная студия", Color(0xFF2B2632), Color(0xFF5C4636)),
    RoomWallpaper("sunset_city", "Закат на террасе", Color(0xFFFF9B54), Color(0xFF7C4A30)),
    RoomWallpaper("night_street", "Ночной город", Color(0xFF10152B), Color(0xFF2C2530))
)

data class CatalogProp(val meshId: String, val emoji: String, val label: String, val category: String)

private val RoomCatalog = listOf(
    CatalogProp("sofa", "🛋️", "Диван", "Мебель"),
    CatalogProp("bed", "🛏️", "Кровать", "Мебель"),
    CatalogProp("table", "🪵", "Столик", "Мебель"),
    CatalogProp("desk", "🖥️", "Стол", "Мебель"),
    CatalogProp("chair", "🪑", "Кресло", "Мебель"),
    CatalogProp("shelf", "📚", "Стеллаж", "Мебель"),
    CatalogProp("tv", "📺", "ТВ-тумба", "Мебель"),
    CatalogProp("rug", "🟪", "Ковёр", "Декор"),
    CatalogProp("lamp", "💡", "Торшер", "Свет"),
    CatalogProp("plant", "🪴", "Растение", "Декор"),
    CatalogProp("laptop", "💻", "Ноутбук", "Техника"),
    CatalogProp("cat", "🐈", "3D-Кот", "Питомцы")
)

private val ValidMeshIds = RoomCatalog.map { it.meshId }.toSet()

// ---------------- Стартовые 3D-сцены и сохранение ----------------

internal fun defaultRoomItemsFor(roomId: String): List<RoomItem> = when (roomId) {
    "workshop" -> listOf(
        RoomItem("ws_desk", "mesh3d", "desk", "Стол", 0.34f, 0.30f, scale = 1.0f, rotation = 0f, zIndex = 1),
        RoomItem("ws_laptop", "mesh3d", "laptop", "Ноутбук", 0.32f, 0.30f, scale = 1.0f, rotation = 0f, zIndex = 2, frameStyle = 2),
        RoomItem("ws_chair", "mesh3d", "chair", "Кресло", 0.34f, 0.48f, scale = 1.0f, rotation = 180f, zIndex = 3),
        RoomItem("ws_shelf", "mesh3d", "shelf", "Стеллаж", 0.14f, 0.65f, scale = 1.0f, rotation = 90f, zIndex = 4),
        RoomItem("ws_lamp", "mesh3d", "lamp", "Торшер", 0.80f, 0.25f, scale = 1.0f, rotation = 0f, zIndex = 5),
        RoomItem("ws_plant", "mesh3d", "plant", "Растение", 0.82f, 0.72f, scale = 1.15f, rotation = 0f, zIndex = 6)
    )
    "kitchen" -> listOf(
        RoomItem("kt_sofa", "mesh3d", "sofa", "Диван", 0.44f, 0.46f, scale = 0.95f, rotation = 0f, zIndex = 1),
        RoomItem("kt_table", "mesh3d", "table", "Столик", 0.56f, 0.68f, scale = 0.95f, rotation = 0f, zIndex = 2),
        RoomItem("kt_lamp", "mesh3d", "lamp", "Торшер", 0.20f, 0.34f, scale = 1.0f, rotation = 0f, zIndex = 3),
        RoomItem("kt_plant", "mesh3d", "plant", "Растение", 0.82f, 0.38f, scale = 1.25f, rotation = 0f, zIndex = 4),
        RoomItem("kt_cat", "mesh3d", "cat", "3D-Кот", 0.72f, 0.74f, scale = 1.0f, rotation = -35f, zIndex = 5)
    )
    else -> listOf(
        // В 3D-квартире мебель уже встроена, оставляем только кота для интерактива
        RoomItem("ap_cat", "mesh3d", "cat", "3D-Кот", 0.52f, 0.58f, scale = 0.85f, rotation = -25f, zIndex = 1)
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
    put("z", item.zIndex)
    put("frame", item.frameStyle)
}

private fun roomItemFromJson(obj: JSONObject, fallbackZ: Int): RoomItem? {
    val type = obj.optString("type", "mesh3d")
    val value = obj.optString("value", "")
    if (type != "image" && (type != "mesh3d" || value !in ValidMeshIds)) return null
    return RoomItem(
        id = obj.optString("id", UUID.randomUUID().toString().take(8)),
        type = type,
        value = value,
        label = obj.optString("label", "Предмет"),
        xFraction = obj.optDouble("x", 0.5).toFloat().coerceIn(0.06f, 0.94f),
        yFraction = obj.optDouble("y", 0.55).toFloat().coerceIn(0.08f, 0.94f),
        scale = obj.optDouble("scale", 1.0).toFloat().coerceIn(0.45f, 2.2f),
        rotation = obj.optDouble("rot", 0.0).toFloat(),
        zIndex = obj.optInt("z", fallbackZ),
        frameStyle = obj.optInt("frame", 0).coerceIn(0, 6)
    )
}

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
    prefs.edit().putString("room_states_gltf_json", root.toString()).apply()
}

internal fun loadRoomStates(prefs: SharedPreferences): Map<String, RoomState> {
    val raw = prefs.getString("room_states_gltf_json", null)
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
                val arr = roomObj.optJSONArray("items")
                val list = mutableListOf<RoomItem>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        roomItemFromJson(arr.getJSONObject(i), i)?.let { list.add(it) }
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

private fun loadRoomImageAsDataUrl(context: Context, fileName: String): String? {
    return try {
        val file = File(File(context.filesDir, "room_items"), fileName)
        if (!file.exists()) return null
        val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: return null
        val baos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 90, baos)
        bmp.recycle()
        val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        "data:image/png;base64,$b64"
    } catch (_: Throwable) {
        null
    }
}

private fun mimeTypeForAsset(path: String): String = when {
    path.endsWith(".gltf", ignoreCase = true) -> "model/gltf+json"
    path.endsWith(".glb", ignoreCase = true) -> "model/gltf-binary"
    path.endsWith(".bin", ignoreCase = true) -> "application/octet-stream"
    path.endsWith(".jpg", ignoreCase = true) || path.endsWith(".jpeg", ignoreCase = true) -> "image/jpeg"
    path.endsWith(".png", ignoreCase = true) -> "image/png"
    else -> "application/octet-stream"
}

private fun buildScenePayloadJson(
    room: RoomState,
    selectedId: String?,
    locked: Boolean,
    liveWindow: Boolean,
    hourOfDay: Int
): String {
    val skyPhase = when {
        !liveWindow -> when (room.wallpaperId) {
            "sunset_city" -> "sunset"
            else -> "night"
        }
        hourOfDay in 5..10 -> "morning"
        hourOfDay in 11..16 -> "day"
        hourOfDay in 17..20 -> "sunset"
        else -> "night"
    }
    val root = JSONObject()
    root.put("style", room.wallpaperId)
    root.put("skyPhase", skyPhase)
    root.put("dimmed", room.lightsDimmed)
    root.put("locked", locked)
    if (selectedId != null) root.put("selectedId", selectedId)
    val arr = JSONArray()
    room.items.forEach { item ->
        val obj = JSONObject()
        obj.put("id", item.id)
        obj.put("type", item.type)
        obj.put("value", item.value)
        obj.put("x", item.xFraction.toDouble())
        obj.put("y", item.yFraction.toDouble())
        obj.put("scale", item.scale.toDouble())
        obj.put("rot", item.rotation.toDouble())
        obj.put("heightStep", item.frameStyle)
        arr.put(obj)
    }
    root.put("items", arr)
    return root.toString()
}

// ---------------- Мост JS -> Android ----------------

private class ThreeJsBridge(
    private val mainHandler: Handler,
    private val onSelect: (String?) -> Unit,
    private val onMove: (String, Float, Float) -> Unit,
    private val onPetTap: (String) -> Unit,
    private val onLightTap: () -> Unit
) {
    @JavascriptInterface
    fun onSelectItem(id: String) {
        mainHandler.post { onSelect(id.ifBlank { null }) }
    }

    @JavascriptInterface
    fun onItemMoved(id: String, xFrac: Float, yFrac: Float) {
        mainHandler.post { onMove(id, xFrac, yFrac) }
    }

    @JavascriptInterface
    fun onPetTapped(id: String) {
        mainHandler.post { onPetTap(id) }
    }

    @JavascriptInterface
    fun onLightTapped() {
        mainHandler.post { onLightTap() }
    }
}

// ---------------- Экран 3D-мира ----------------

@SuppressLint("SetJavaScriptEnabled")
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
    val scope = rememberCoroutineScope()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    val currentRoom = roomStates[currentRoomId]
        ?: RoomState(currentRoomId, "apartment", false, defaultRoomItemsFor(currentRoomId))
    val items = currentRoom.items

    var selectedId by remember(currentRoomId) { mutableStateOf<String?>(null) }
    var locked by remember { mutableStateOf(false) }
    var showCatalog by remember { mutableStateOf(false) }
    var showWallpapers by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var webPageLoaded by remember { mutableStateOf(false) }

    val uploadedTextures = remember { mutableStateMapOf<String, Boolean>() }

    LaunchedEffect(resetVersion) {
        if (resetVersion > 0) {
            selectedId = null
            uploadedTextures.clear()
        }
    }

    fun updateCurrentRoom(transform: (RoomState) -> RoomState, persist: Boolean = true) {
        val base = roomStates[currentRoomId] ?: currentRoom
        roomStates[currentRoomId] = transform(base)
        if (persist) onPersistRooms()
    }

    val latestRoomId by rememberUpdatedState(currentRoomId)
    val latestHaptics by rememberUpdatedState(hapticsEnabled)

    val bridge = remember {
        ThreeJsBridge(
            mainHandler = mainHandler,
            onSelect = { id -> selectedId = id },
            onMove = { id, nx, ny ->
                val base = roomStates[latestRoomId] ?: return@ThreeJsBridge
                val list = base.items.toMutableList()
                val idx = list.indexOfFirst { it.id == id }
                if (idx != -1) {
                    list[idx] = list[idx].copy(
                        xFraction = nx.coerceIn(0.06f, 0.94f),
                        yFraction = ny.coerceIn(0.08f, 0.94f)
                    )
                    roomStates[latestRoomId] = base.copy(items = list)
                    onPersistRooms()
                }
            },
            onPetTap = {
                if (latestHaptics) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                Toast.makeText(context, "Мур~ ❤️", Toast.LENGTH_SHORT).show()
            },
            onLightTap = {
                val base = roomStates[latestRoomId] ?: return@ThreeJsBridge
                roomStates[latestRoomId] = base.copy(lightsDimmed = !base.lightsDimmed)
                onPersistRooms()
                if (latestHaptics) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        )
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val fileName = withContext(Dispatchers.IO) {
                    importBitmapToDir(context, uri, "room_items", "poster3d", 512)
                }
                if (fileName != null) {
                    val dataUrl = withContext(Dispatchers.IO) { loadRoomImageAsDataUrl(context, fileName) }
                    if (dataUrl != null) {
                        uploadedTextures[fileName] = true
                        webViewRef?.evaluateJavascript(
                            "window.setRoomTexture(${JSONObject.quote(fileName)}, ${JSONObject.quote(dataUrl)});",
                            null
                        )
                    }
                    val nextZ = (items.maxOfOrNull { it.zIndex } ?: 0) + 1
                    val newItem = RoomItem(
                        id = "img_${UUID.randomUUID().toString().take(8)}",
                        type = "image",
                        value = fileName,
                        label = "3D-Постер",
                        xFraction = 0.50f,
                        yFraction = 0.50f,
                        scale = 0.85f,
                        rotation = 0f,
                        zIndex = nextZ,
                        frameStyle = 0
                    )
                    updateCurrentRoom({ it.copy(items = it.items + newItem) })
                    selectedId = newItem.id
                    locked = false
                    onGalleryItemAdded()
                    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    Toast.makeText(context, "3D-постер добавлен в комнату", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Не удалось загрузить картинку", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val currentHour = remember { LocalTime.now().hour }
    val scenePayload = remember(currentRoom, selectedId, locked, liveWindowEnabled, currentHour) {
        buildScenePayloadJson(currentRoom, selectedId, locked, liveWindowEnabled, currentHour)
    }

    val imageFiles = currentRoom.items.filter { it.type == "image" }.map { it.value }.distinct()
    LaunchedEffect(webPageLoaded, imageFiles, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!webPageLoaded) return@LaunchedEffect
        imageFiles.forEach { fileName ->
            if (uploadedTextures[fileName] != true) {
                val dataUrl = withContext(Dispatchers.IO) { loadRoomImageAsDataUrl(context, fileName) }
                if (dataUrl != null) {
                    uploadedTextures[fileName] = true
                    wv.evaluateJavascript(
                        "window.setRoomTexture(${JSONObject.quote(fileName)}, ${JSONObject.quote(dataUrl)});",
                        null
                    )
                }
            }
        }
    }

    LaunchedEffect(webPageLoaded, scenePayload, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!webPageLoaded) return@LaunchedEffect
        wv.evaluateJavascript("window.syncRoom(${JSONObject.quote(scenePayload)});", null)
    }

    val selectedItem = items.find { it.id == selectedId }
    val totalThingsCount = roomStates.values.sumOf { it.items.size }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "3D-Мир: $userName",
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
                    onClick = { webViewRef?.evaluateJavascript("window.resetCamera();", null) },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Default.CenterFocusStrong, contentDescription = "Сброс камеры", tint = palette.muted, modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = {
                        onToggleLiveWindow(!liveWindowEnabled)
                        Toast.makeText(
                            context,
                            if (!liveWindowEnabled) "Живое небо по времени включено" else "Небо по стилю локации",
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
                        if (locked) selectedId = null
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

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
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
                text = "1 палец — крутить камеру · 2 пальца — зум · наклони сверху, чтобы убрать потолок.",
                color = palette.muted,
                fontSize = 10.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
            )
        }

        // 3D-сцена WebView в горизонтальном формате 4:3
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            val targetW = minOf(maxWidth, maxHeight * 4f / 3f)
            val targetH = targetW * 3f / 4f

            Box(
                modifier = Modifier
                    .size(width = targetW, height = targetH)
                    .clip(RoundedCornerShape(22.dp))
                    .border(1.5.dp, palette.divider, RoundedCornerShape(22.dp))
                    .background(Color(0xFF13101D))
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            setBackgroundColor(android.graphics.Color.parseColor("#13101D"))
                            isVerticalScrollBarEnabled = false
                            isHorizontalScrollBarEnabled = false
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.cacheMode = WebSettings.LOAD_DEFAULT
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            webChromeClient = WebChromeClient()
                            addJavascriptInterface(bridge, "AndroidBridge")
                            webViewClient = object : WebViewClient() {
                                override fun shouldInterceptRequest(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): WebResourceResponse? {
                                    val url = request?.url?.toString() ?: return super.shouldInterceptRequest(view, request)
                                    val prefix = "https://lifequest.local/assets/"
                                    if (url.startsWith(prefix)) {
                                        val rawPath = Uri.decode(url.removePrefix(prefix))
                                        return try {
                                            val stream = ctx.assets.open(rawPath)
                                            WebResourceResponse(
                                                mimeTypeForAsset(rawPath),
                                                null,
                                                200,
                                                "OK",
                                                mapOf("Access-Control-Allow-Origin" to "*"),
                                                stream
                                            )
                                        } catch (_: Exception) {
                                            null
                                        }
                                    }
                                    return super.shouldInterceptRequest(view, request)
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    webPageLoaded = true
                                }
                            }
                            loadDataWithBaseURL(
                                "https://lifequest.local/",
                                THREE_ROOM_HTML,
                                "text/html",
                                "UTF-8",
                                null
                            )
                            webViewRef = this
                        }
                    }
                )
            }
        }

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

                        ToolChip(Icons.Default.RotateRight, "+45°") {
                            mutateSelected { it.copy(rotation = (it.rotation + 45f) % 360f) }
                        }
                        ToolChip(Icons.Default.Remove, "Меньше") {
                            mutateSelected { it.copy(scale = (it.scale - 0.15f).coerceAtLeast(0.45f)) }
                        }
                        ToolChip(Icons.Default.Add, "Больше") {
                            mutateSelected { it.copy(scale = (it.scale + 0.15f).coerceAtMost(2.2f)) }
                        }
                        ToolChip(Icons.Default.KeyboardArrowUp, "Выше") {
                            mutateSelected { it.copy(frameStyle = (it.frameStyle + 1).coerceAtMost(6)) }
                        }
                        ToolChip(Icons.Default.KeyboardArrowDown, "Ниже") {
                            mutateSelected { it.copy(frameStyle = (it.frameStyle - 1).coerceAtLeast(0)) }
                        }
                        ToolChip(Icons.Default.Delete, "Удалить", tint = palette.danger) {
                            updateCurrentRoom({ state ->
                                val list = state.items.toMutableList()
                                val idx = list.indexOfFirst { it.id == selectedItem.id }
                                if (idx != -1) {
                                    val removed = list.removeAt(idx)
                                    if (removed.type == "image") {
                                        deleteFileFromDir(context, "room_items", removed.value)
                                        uploadedTextures.remove(removed.value)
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
                        modifier = Modifier.weight(1.2f),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("3D-Постер", fontSize = 11.sp, maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = { showCatalog = true },
                        modifier = Modifier.weight(1.1f),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = palette.surfaceSoft,
                            contentColor = palette.ink
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.Chair, null, modifier = Modifier.size(16.dp), tint = palette.accent)
                        Spacer(Modifier.width(5.dp))
                        Text("3D-Мебель", fontSize = 11.sp, maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = { showWallpapers = true },
                        modifier = Modifier.weight(0.8f),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = palette.surfaceSoft,
                            contentColor = palette.ink
                        ),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.Wallpaper, null, modifier = Modifier.size(16.dp), tint = palette.accent)
                        Spacer(Modifier.width(4.dp))
                        Text("Стиль", fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
        }
    }

    if (showCatalog) {
        Catalog3DDialog(
            onDismiss = { showCatalog = false },
            onPickProp = { prop ->
                val nextZ = (items.maxOfOrNull { it.zIndex } ?: 0) + 1
                val jitter = ((items.size % 5) - 2) * 0.05f
                val created = RoomItem(
                    id = "m3d_${UUID.randomUUID().toString().take(8)}",
                    type = "mesh3d",
                    value = prop.meshId,
                    label = prop.label,
                    xFraction = (0.50f + jitter).coerceIn(0.2f, 0.8f),
                    yFraction = 0.56f,
                    scale = 1.0f,
                    rotation = 0f,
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
        Wallpaper3DDialog(
            currentId = currentRoom.wallpaperId,
            onDismiss = { showWallpapers = false },
            onSelect = { id ->
                updateCurrentRoom({ it.copy(wallpaperId = id) })
                showWallpapers = false
            }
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
private fun Catalog3DDialog(
    onDismiss: () -> Unit,
    onPickProp: (CatalogProp) -> Unit
) {
    val palette = LocalAppPalette.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(color = palette.surface, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("3D-Мебель и декор", color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, null, tint = palette.muted)
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.height(290.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(RoomCatalog) { prop ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.bg)
                                .clickable { onPickProp(prop) }
                                .padding(vertical = 12.dp, horizontal = 6.dp)
                        ) {
                            Text(prop.emoji, fontSize = 28.sp)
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

@Composable
private fun Wallpaper3DDialog(
    currentId: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val palette = LocalAppPalette.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(color = palette.surface, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Стиль 3D-комнаты", color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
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
                            Box(Modifier.weight(1f).fillMaxHeight().background(wp.previewTop))
                            Box(Modifier.weight(1f).fillMaxHeight().background(wp.previewBottom))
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

private val THREE_ROOM_HTML = """
<!DOCTYPE html>
<html lang="ru">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
<style>
  html, body {
    margin: 0; padding: 0; width: 100%; height: 100%;
    overflow: hidden; background: #13101D; touch-action: none;
    user-select: none; -webkit-user-select: none;
    font-family: -apple-system, BlinkMacSystemFont, sans-serif;
  }
  #c { width: 100%; height: 100%; display: block; touch-action: none; }
  #status {
    position: absolute; inset: 0; display: flex; flex-direction: column;
    align-items: center; justify-content: center; color: #E8E3F5;
    background: rgba(19, 16, 29, 0.92); font-size: 13px; text-align: center; padding: 20px;
    transition: opacity 0.25s; pointer-events: none;
  }
  #status.hidden { opacity: 0; }
</style>
</head>
<body>
<canvas id="c"></canvas>
<div id="status">Загрузка 3D-движка...</div>

<script>
(function() {
  var cdnPairs = [
    [
      "https://cdn.jsdelivr.net/npm/three@0.145.0/build/three.min.js",
      "https://cdn.jsdelivr.net/npm/three@0.145.0/examples/js/loaders/GLTFLoader.js"
    ],
    [
      "https://unpkg.com/three@0.145.0/build/three.min.js",
      "https://unpkg.com/three@0.145.0/examples/js/loaders/GLTFLoader.js"
    ]
  ];
  var statusEl = document.getElementById("status");
  var pendingState = null;
  var pendingTextures = {};
  var engineReady = false;

  window.setRoomTexture = function(name, dataUrl) {
    pendingTextures[name] = dataUrl;
    if (engineReady && window._applyTexture) window._applyTexture(name, dataUrl);
  };
  window.syncRoom = function(jsonStr) {
    pendingState = jsonStr;
    if (engineReady && window._syncRoomInternal) window._syncRoomInternal(jsonStr);
  };
  window.resetCamera = function() {
    if (engineReady && window._resetCameraInternal) window._resetCameraInternal();
  };

  function loadPair(idx) {
    if (idx >= cdnPairs.length) {
      statusEl.innerHTML = "Не удалось загрузить 3D-движок.<br>Проверь интернет и перезайди на вкладку.";
      return;
    }
    var s1 = document.createElement("script");
    s1.src = cdnPairs[idx][0];
    s1.onload = function() {
      if (!window.THREE) { loadPair(idx + 1); return; }
      var s2 = document.createElement("script");
      s2.src = cdnPairs[idx][1];
      s2.onload = function() {
        if (window.THREE && window.THREE.GLTFLoader) {
          initEngine();
        } else {
          loadPair(idx + 1);
        }
      };
      s2.onerror = function() { loadPair(idx + 1); };
      document.head.appendChild(s2);
    };
    s1.onerror = function() { loadPair(idx + 1); };
    document.head.appendChild(s1);
  }

  function initEngine() {
    var THREE = window.THREE;
    var canvas = document.getElementById("c");
    var renderer;
    try {
      renderer = new THREE.WebGLRenderer({ canvas: canvas, antialias: true, powerPreference: "high-performance" });
    } catch (e) {
      statusEl.innerHTML = "WebGL недоступен на этом устройстве.";
      return;
    }
    renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
    renderer.shadowMap.enabled = true;
    renderer.shadowMap.type = THREE.PCFSoftShadowMap;
    renderer.outputEncoding = THREE.sRGBEncoding;

    var scene = new THREE.Scene();
    scene.background = new THREE.Color(0x13101d);

    var camera = new THREE.PerspectiveCamera(48, 4 / 3, 0.1, 80);
    var camTarget = new THREE.Vector3(0, 1.1, 0);
    var camRadius = 7.2;
    var camTheta = 0.55;
    var camPhi = 1.05;

    var apartmentModel = null;
    var apartmentLoading = false;
    var apartmentFailed = false;
    var apartmentCeilingNodes = [];
    var apartmentMaterials = [];

    function updateCamera() {
      camPhi = Math.max(0.32, Math.min(1.48, camPhi));
      camRadius = Math.max(2.2, Math.min(16.0, camRadius));
      var x = camTarget.x + camRadius * Math.sin(camPhi) * Math.sin(camTheta);
      var y = camTarget.y + camRadius * Math.cos(camPhi);
      var z = camTarget.z + camRadius * Math.sin(camPhi) * Math.cos(camTheta);
      camera.position.set(x, y, z);
      camera.lookAt(camTarget);

      // При взгляде сверху автоматически прячем потолок квартиры, чтобы видеть комнаты внутри
      if (apartmentCeilingNodes.length > 0) {
        var hideRoof = camPhi < 1.08;
        apartmentCeilingNodes.forEach(function(n) { n.visible = !hideRoof; });
      }
    }
    updateCamera();

    window._resetCameraInternal = function() {
      camTarget.set(0, 1.1, 0);
      camRadius = 7.2;
      camTheta = 0.55;
      camPhi = 1.05;
      updateCamera();
    };

    function onResize() {
      var w = window.innerWidth || 400;
      var h = window.innerHeight || 300;
      renderer.setSize(w, h, false);
      camera.aspect = w / h;
      camera.updateProjectionMatrix();
    }
    window.addEventListener("resize", onResize);
    onResize();

    var ambientLight = new THREE.AmbientLight(0xd8d2f0, 0.72);
    scene.add(ambientLight);

    var mainLight = new THREE.DirectionalLight(0xfff1dc, 0.95);
    mainLight.position.set(-4.5, 7.5, 5.5);
    mainLight.castShadow = true;
    mainLight.shadow.mapSize.width = 1024;
    mainLight.shadow.mapSize.height = 1024;
    mainLight.shadow.camera.near = 1;
    mainLight.shadow.camera.far = 24;
    mainLight.shadow.camera.left = -6;
    mainLight.shadow.camera.right = 6;
    mainLight.shadow.camera.top = 6;
    mainLight.shadow.camera.bottom = -6;
    mainLight.shadow.bias = -0.001;
    scene.add(mainLight);

    var roomPointLight = new THREE.PointLight(0xffdfb0, 0.9, 14);
    roomPointLight.position.set(0, 3.3, 0.5);
    scene.add(roomPointLight);

    var fillLight = new THREE.PointLight(0x8e7cf6, 0.35, 12);
    fillLight.position.set(3.2, 2.2, 3.0);
    scene.add(fillLight);

    var roomGroup = new THREE.Group();
    scene.add(roomGroup);

    var apartmentGroup = new THREE.Group();
    scene.add(apartmentGroup);

    var itemsGroup = new THREE.Group();
    scene.add(itemsGroup);

    var ringGeo = new THREE.RingGeometry(0.55, 0.68, 32);
    var ringMat = new THREE.MeshBasicMaterial({ color: 0x9e84f5, side: THREE.DoubleSide, transparent: true, opacity: 0.92 });
    var selectionRing = new THREE.Mesh(ringGeo, ringMat);
    selectionRing.rotation.x = -Math.PI / 2;
    selectionRing.position.y = 0.03;
    selectionRing.visible = false;
    scene.add(selectionRing);

    var textureLoader = new THREE.TextureLoader();
    var loadedTextures = {};

    window._applyTexture = function(name, dataUrl) {
      textureLoader.load(dataUrl, function(tex) {
        tex.encoding = THREE.sRGBEncoding;
        loadedTextures[name] = tex;
        itemsGroup.children.forEach(function(g) {
          if (g.userData && g.userData.imageFile === name && g.userData.photoMesh) {
            g.userData.photoMesh.material.map = tex;
            g.userData.photoMesh.material.color.setHex(0xffffff);
            g.userData.photoMesh.material.needsUpdate = true;
          }
        });
      });
    };

    Object.keys(pendingTextures).forEach(function(k) {
      window._applyTexture(k, pendingTextures[k]);
    });

    function clearGroup(grp) {
      while (grp.children.length > 0) {
        grp.remove(grp.children[0]);
      }
    }

    function addBox(parent, w, h, d, color, x, y, z, cast, recv) {
      var mesh = new THREE.Mesh(
        new THREE.BoxGeometry(w, h, d),
        new THREE.MeshStandardMaterial({ color: color, roughness: 0.72, metalness: 0.08 })
      );
      mesh.position.set(x, y, z);
      if (cast !== false) mesh.castShadow = true;
      if (recv !== false) mesh.receiveShadow = true;
      parent.add(mesh);
      return mesh;
    }

    function loadApartmentModel(dimmed) {
      if (apartmentModel) {
        apartmentGroup.visible = true;
        applyApartmentDimming(dimmed);
        statusEl.classList.add("hidden");
        return;
      }
      if (apartmentLoading) return;
      apartmentLoading = true;
      statusEl.innerHTML = "Загрузка 3D-квартиры...";
      statusEl.classList.remove("hidden");

      var loader = new THREE.GLTFLoader();
      loader.load(
        "https://lifequest.local/assets/apartment/scene.gltf",
        function(gltf) {
          apartmentLoading = false;
          apartmentModel = gltf.scene;
          apartmentCeilingNodes = [];
          apartmentMaterials = [];

          // Центрируем и масштабируем модель
          var box = new THREE.Box3().setFromObject(apartmentModel);
          var size = new THREE.Vector3();
          var center = new THREE.Vector3();
          box.getSize(size);
          box.getCenter(center);

          var maxHoriz = Math.max(size.x, size.z, 0.001);
          var scaleFactor = 9.2 / maxHoriz;
          apartmentModel.scale.set(scaleFactor, scaleFactor, scaleFactor);

          var scaledBox = new THREE.Box3().setFromObject(apartmentModel);
          var scaledCenter = new THREE.Vector3();
          scaledBox.getCenter(scaledCenter);
          apartmentModel.position.x -= scaledCenter.x;
          apartmentModel.position.z -= scaledCenter.z;
          apartmentModel.position.y -= scaledBox.min.y;

          apartmentModel.traverse(function(node) {
            if (node.name && node.name.indexOf("Teto") !== -1) {
              apartmentCeilingNodes.push(node);
            }
            if (node.isMesh && node.material) {
              var mats = Array.isArray(node.material) ? node.material : [node.material];
              mats.forEach(function(m) {
                if (m.map) m.map.encoding = THREE.sRGBEncoding;
                if (apartmentMaterials.indexOf(m) === -1) apartmentMaterials.push(m);
              });
            }
          });

          clearGroup(apartmentGroup);
          apartmentGroup.add(apartmentModel);
          apartmentGroup.visible = true;
          applyApartmentDimming(stateData.dimmed);
          updateCamera();
          statusEl.classList.add("hidden");
        },
        undefined,
        function(err) {
          apartmentLoading = false;
          apartmentFailed = true;
          statusEl.innerHTML = "Не удалось открыть assets/apartment/scene.gltf.<br>Проверь, что scene.gltf, scene.bin и textures/ загружены в assets.";
        }
      );
    }

    function applyApartmentDimming(dimmed) {
      var tint = dimmed ? 0x6f6a82 : 0xffffff;
      apartmentMaterials.forEach(function(m) {
        if (m.color) m.color.setHex(tint);
      });
    }

    var currentShellKey = "";

    function buildRoomShell(style, skyPhase, dimmed) {
      if (style === "apartment") {
        roomGroup.visible = false;
        loadApartmentModel(dimmed);
        scene.background = new THREE.Color(dimmed ? 0x0b0914 : 0x171422);
        ambientLight.intensity = dimmed ? 0.35 : 0.78;
        mainLight.intensity = dimmed ? 0.35 : 0.95;
        roomPointLight.intensity = dimmed ? 1.1 : 0.65;
        return;
      }

      apartmentGroup.visible = false;
      roomGroup.visible = true;
      if (!apartmentLoading) statusEl.classList.add("hidden");

      var shellKey = style + "_" + skyPhase;
      if (shellKey !== currentShellKey) {
        currentShellKey = shellKey;
        clearGroup(roomGroup);

        var skyHex = skyPhase === "sunset" ? 0xff9b54 : (skyPhase === "morning" ? 0x9ecbff : (skyPhase === "day" ? 0x8cc8f5 : 0x10152b));
        var floorHex = style === "sunset_city" ? 0x7c4a30 : (style === "glass_studio" ? 0x5c4636 : (style === "night_street" ? 0x2c2530 : 0x3a2c24));
        var wallHex = style === "sunset_city" ? 0x422419 : (style === "glass_studio" ? 0x2a2630 : (style === "night_street" ? 0x181c2e : 0x201d2b));
        var trimHex = 0x111018;

        addBox(roomGroup, 8.2, 0.24, 6.2, floorHex, 0, -0.12, 0, false, true);

        var plankMat = new THREE.MeshBasicMaterial({ color: 0x000000, transparent: true, opacity: 0.16 });
        for (var p = -2.4; p <= 2.4; p += 0.8) {
          var line = new THREE.Mesh(new THREE.PlaneGeometry(8.0, 0.025), plankMat);
          line.rotation.x = -Math.PI / 2;
          line.position.set(0, 0.005, p);
          roomGroup.add(line);
        }

        if (style === "sunset_city" || style === "night_street") {
          var railMat = new THREE.MeshStandardMaterial({ color: 0x221d26, roughness: 0.4, metalness: 0.6 });
          var backRail = new THREE.Mesh(new THREE.BoxGeometry(8.1, 0.08, 0.08), railMat);
          backRail.position.set(0, 1.05, -3.0);
          roomGroup.add(backRail);
          var leftRail = new THREE.Mesh(new THREE.BoxGeometry(0.08, 0.08, 6.1), railMat);
          leftRail.position.set(-4.0, 1.05, 0);
          roomGroup.add(leftRail);
          for (var rx = -3.8; rx <= 3.8; rx += 1.25) {
            var post = new THREE.Mesh(new THREE.BoxGeometry(0.09, 1.08, 0.09), railMat);
            post.position.set(rx, 0.54, -3.0);
            post.castShadow = true;
            roomGroup.add(post);
          }
          var bulbMat = new THREE.MeshBasicMaterial({ color: 0xfff0b0 });
          for (var bx = -3.5; bx <= 3.5; bx += 0.7) {
            var bulb = new THREE.Mesh(new THREE.SphereGeometry(0.06, 8, 8), bulbMat);
            bulb.position.set(bx, 0.96, -2.95);
            roomGroup.add(bulb);
          }
          var skyPanel = new THREE.Mesh(
            new THREE.PlaneGeometry(24, 12),
            new THREE.MeshBasicMaterial({ color: skyHex })
          );
          skyPanel.position.set(0, 4.0, -7.2);
          roomGroup.add(skyPanel);

          var bldgHex = style === "sunset_city" ? 0x5c2c1b : 0x111526;
          var bSpecs = [
            [-5.2, 3.8, -5.8, 1.8, 7.6, 1.6],
            [-2.8, 2.7, -5.4, 2.1, 5.4, 1.5],
            [0.0, 4.3, -6.0, 2.4, 8.6, 1.8],
            [2.9, 3.1, -5.5, 2.0, 6.2, 1.6],
            [5.4, 4.0, -5.9, 1.9, 8.0, 1.6]
          ];
          bSpecs.forEach(function(b) {
            addBox(roomGroup, b[3], b[4], b[5], bldgHex, b[0], b[1] - 1.2, b[2], false, false);
            var winMat = new THREE.MeshBasicMaterial({ color: 0xffe49e });
            for (var wy = 0.8; wy < b[4] - 1.4; wy += 0.85) {
              for (var wx = -b[3] * 0.28; wx <= b[3] * 0.28; wx += 0.55) {
                var win = new THREE.Mesh(new THREE.PlaneGeometry(0.24, 0.34), winMat);
                win.position.set(b[0] + wx, wy, b[2] + b[5] / 2 + 0.02);
                roomGroup.add(win);
              }
            }
          });
        } else {
          addBox(roomGroup, 8.2, 0.55, 0.24, wallHex, 0, 3.65, -3.02, false, true);
          addBox(roomGroup, 1.1, 3.6, 0.24, wallHex, -3.55, 1.8, -3.02, false, true);
          addBox(roomGroup, 2.0, 3.6, 0.24, wallHex, 3.1, 1.8, -3.02, false, true);
          addBox(roomGroup, 5.2, 0.35, 0.24, wallHex, -0.45, 0.175, -3.02, false, true);

          var winSky = new THREE.Mesh(
            new THREE.PlaneGeometry(5.6, 3.4),
            new THREE.MeshBasicMaterial({ color: skyHex })
          );
          winSky.position.set(-0.45, 1.9, -3.55);
          roomGroup.add(winSky);

          var cityMat = new THREE.MeshBasicMaterial({ color: 0x0b0f1d });
          [[-2.2, 1.0, 1.1, 2.0], [-0.9, 1.35, 1.2, 2.7], [0.5, 0.9, 1.1, 1.8], [1.6, 1.2, 1.0, 2.4]].forEach(function(c) {
            var t = new THREE.Mesh(new THREE.PlaneGeometry(c[2], c[3]), cityMat);
            t.position.set(c[0], c[1], -3.48);
            roomGroup.add(t);
          });

          for (var mx = -2.95; mx <= 2.05; mx += 1.25) {
            addBox(roomGroup, 0.08, 3.1, 0.12, trimHex, mx, 1.9, -3.02, false, false);
          }
          addBox(roomGroup, 5.1, 0.08, 0.12, trimHex, -0.45, 2.7, -3.02, false, false);
          addBox(roomGroup, 0.24, 3.9, 6.2, wallHex, -4.02, 1.95, 0, false, true);

          var spotBulbMat = new THREE.MeshBasicMaterial({ color: 0xfff3cc });
          [-2.2, -0.6, 1.0, 2.6].forEach(function(sx) {
            var sp = new THREE.Mesh(new THREE.CylinderGeometry(0.11, 0.11, 0.04, 12), spotBulbMat);
            sp.position.set(sx, 3.36, -2.75);
            roomGroup.add(sp);
          });

          for (var sh = 0.9; sh <= 2.7; sh += 0.6) {
            addBox(roomGroup, 1.5, 0.07, 0.34, 0x5c4636, 3.1, sh, -2.78, true, true);
          }

          if (style === "glass_studio") {
            var glassMat = new THREE.MeshStandardMaterial({
              color: 0xaad4ff, transparent: true, opacity: 0.22, roughness: 0.1, metalness: 0.2
            });
            var glass = new THREE.Mesh(new THREE.BoxGeometry(0.06, 2.8, 2.4), glassMat);
            glass.position.set(1.65, 1.4, -1.7);
            roomGroup.add(glass);
            addBox(roomGroup, 0.08, 2.8, 0.08, trimHex, 1.65, 1.4, -0.5, false, false);
            addBox(roomGroup, 0.08, 0.08, 2.45, trimHex, 1.65, 2.8, -1.7, false, false);
          }
        }
      }

      scene.background = new THREE.Color(dimmed ? 0x0b0914 : (skyPhase === "sunset" ? 0x2b1815 : 0x151221));
      ambientLight.intensity = dimmed ? 0.32 : 0.72;
      mainLight.intensity = dimmed ? 0.35 : (skyPhase === "night" ? 0.65 : 1.05);
      mainLight.color.setHex(skyPhase === "sunset" ? 0xffb36b : (skyPhase === "night" ? 0xa9beff : 0xfff3de));
      roomPointLight.intensity = dimmed ? 1.35 : 0.75;
      roomPointLight.color.setHex(dimmed ? 0xffcb7d : 0xfff0d6);
    }

    function create3DItem(item) {
      var g = new THREE.Group();
      g.userData = { id: item.id, kind: item.value, type: item.type };

      if (item.type === "image") {
        var frameW = 1.45;
        var frameH = 1.15;
        addBox(g, frameW + 0.12, frameH + 0.12, 0.07, 0x221e2b, 0, frameH / 2 + 0.08, 0);
        addBox(g, 0.7, 0.05, 0.32, 0x1b1724, 0, 0.025, 0);
        var tex = loadedTextures[item.value] || null;
        var photoMat = new THREE.MeshStandardMaterial({
          color: tex ? 0xffffff : 0x453b5e,
          map: tex,
          roughness: 0.45
        });
        var photoMesh = new THREE.Mesh(new THREE.PlaneGeometry(frameW, frameH), photoMat);
        photoMesh.position.set(0, frameH / 2 + 0.08, 0.042);
        g.add(photoMesh);
        g.userData.imageFile = item.value;
        g.userData.photoMesh = photoMesh;
        return g;
      }

      var k = item.value;
      if (k === "sofa") {
        addBox(g, 2.3, 0.42, 0.92, 0xd8d2c9, 0, 0.28, 0);
        addBox(g, 2.3, 0.56, 0.24, 0xc9c2b8, 0, 0.66, -0.34);
        addBox(g, 0.22, 0.44, 0.92, 0xc9c2b8, -1.04, 0.50, 0);
        addBox(g, 0.22, 0.44, 0.92, 0xc9c2b8, 1.04, 0.50, 0);
        addBox(g, 0.88, 0.42, 0.72, 0xd8d2c9, -0.71, 0.28, 0.76);
        addBox(g, 0.42, 0.34, 0.16, 0x7655d9, -0.7, 0.62, -0.14);
        addBox(g, 0.42, 0.34, 0.16, 0x5c6f8c, 0.65, 0.62, -0.14);
      } else if (k === "bed") {
        addBox(g, 1.8, 0.28, 2.2, 0x3b2d26, 0, 0.18, 0);
        addBox(g, 1.66, 0.26, 2.06, 0xf2eee8, 0, 0.42, 0);
        addBox(g, 1.68, 0.16, 1.35, 0x6f58b8, 0, 0.52, 0.35);
        addBox(g, 1.8, 0.95, 0.14, 0x2c221d, 0, 0.56, -1.04);
        addBox(g, 0.62, 0.16, 0.38, 0xffffff, -0.40, 0.60, -0.68);
        addBox(g, 0.62, 0.16, 0.38, 0xffffff, 0.40, 0.60, -0.68);
      } else if (k === "table") {
        addBox(g, 1.25, 0.08, 0.75, 0x5b4231, 0, 0.46, 0);
        [[-0.52, -0.28], [0.52, -0.28], [-0.52, 0.28], [0.52, 0.28]].forEach(function(l) {
          addBox(g, 0.07, 0.44, 0.07, 0x221d24, l[0], 0.22, l[1]);
        });
      } else if (k === "desk") {
        addBox(g, 1.6, 0.08, 0.8, 0x614837, 0, 0.78, 0);
        addBox(g, 0.08, 0.76, 0.72, 0x1e1b24, -0.72, 0.38, 0);
        addBox(g, 0.42, 0.76, 0.72, 0x2b2533, 0.54, 0.38, 0);
      } else if (k === "chair") {
        addBox(g, 0.76, 0.26, 0.72, 0x4b4459, 0, 0.38, 0);
        addBox(g, 0.76, 0.55, 0.16, 0x413a4f, 0, 0.72, -0.28);
        [[-0.3, -0.28], [0.3, -0.28], [-0.3, 0.28], [0.3, 0.28]].forEach(function(l) {
          addBox(g, 0.06, 0.26, 0.06, 0x211d26, l[0], 0.13, l[1]);
        });
      } else if (k === "plant") {
        var pot = new THREE.Mesh(
          new THREE.CylinderGeometry(0.24, 0.18, 0.38, 12),
          new THREE.MeshStandardMaterial({ color: 0xb86d4b, roughness: 0.8 })
        );
        pot.position.y = 0.19;
        pot.castShadow = true;
        g.add(pot);
        var leafMat = new THREE.MeshStandardMaterial({ color: 0x3b8c5c, roughness: 0.65 });
        [[0, 0.62, 0, 0.30], [-0.18, 0.78, 0.12, 0.22], [0.18, 0.84, -0.10, 0.24], [0.02, 0.98, 0.05, 0.20]].forEach(function(lf) {
          var s = new THREE.Mesh(new THREE.DodecahedronGeometry(lf[3], 0), leafMat);
          s.position.set(lf[0], lf[1], lf[2]);
          s.castShadow = true;
          g.add(s);
        });
      } else if (k === "lamp") {
        var base = new THREE.Mesh(
          new THREE.CylinderGeometry(0.22, 0.24, 0.06, 16),
          new THREE.MeshStandardMaterial({ color: 0x221f29, metalness: 0.5, roughness: 0.4 })
        );
        base.position.y = 0.03;
        g.add(base);
        var pole = new THREE.Mesh(
          new THREE.CylinderGeometry(0.03, 0.03, 1.55, 8),
          new THREE.MeshStandardMaterial({ color: 0x221f29, metalness: 0.5, roughness: 0.4 })
        );
        pole.position.y = 0.8;
        pole.castShadow = true;
        g.add(pole);
        var shade = new THREE.Mesh(
          new THREE.CylinderGeometry(0.18, 0.30, 0.38, 16),
          new THREE.MeshStandardMaterial({ color: 0xfff0c4, emissive: 0xffc864, emissiveIntensity: 0.75, roughness: 0.4 })
        );
        shade.position.y = 1.58;
        g.add(shade);
        var pl = new THREE.PointLight(0xffd280, 0.75, 5.5);
        pl.position.set(0, 1.5, 0);
        g.add(pl);
      } else if (k === "shelf") {
        addBox(g, 1.1, 1.9, 0.36, 0x3b2c25, 0, 0.95, 0);
        var colors = [0x9e84f5, 0xe06d7e, 0x4ea892, 0xd9943a];
        for (var r = 0; r < 3; r++) {
          var by = 0.45 + r * 0.52;
          addBox(g, 0.98, 0.05, 0.38, 0x5c4638, 0, by - 0.16, 0.02);
          for (var b = 0; b < 4; b++) {
            addBox(g, 0.14, 0.26, 0.22, colors[(r + b) % colors.length], -0.32 + b * 0.21, by, 0.05);
          }
        }
      } else if (k === "tv") {
        addBox(g, 1.6, 0.44, 0.44, 0x25202e, 0, 0.22, 0);
        addBox(g, 1.42, 0.82, 0.07, 0x111017, 0, 0.92, 0);
        var scr = new THREE.Mesh(
          new THREE.PlaneGeometry(1.32, 0.72),
          new THREE.MeshBasicMaterial({ color: 0x2d2747 })
        );
        scr.position.set(0, 0.92, 0.04);
        g.add(scr);
      } else if (k === "laptop") {
        addBox(g, 0.56, 0.04, 0.40, 0x303340, 0, 0.02, 0);
        var lid = addBox(g, 0.56, 0.38, 0.03, 0x232530, 0, 0.21, -0.19);
        lid.rotation.x = -0.15;
        var lscr = new THREE.Mesh(
          new THREE.PlaneGeometry(0.50, 0.32),
          new THREE.MeshBasicMaterial({ color: 0x89b4fa })
        );
        lscr.position.set(0, 0.21, -0.17);
        lscr.rotation.x = -0.15;
        g.add(lscr);
      } else if (k === "cat") {
        var catColor = 0xf2a65a;
        addBox(g, 0.32, 0.28, 0.46, catColor, 0, 0.18, 0);
        addBox(g, 0.28, 0.26, 0.26, catColor, 0, 0.38, 0.18);
        var earGeo = new THREE.ConeGeometry(0.06, 0.12, 4);
        var earMat = new THREE.MeshStandardMaterial({ color: 0xd9873b });
        var e1 = new THREE.Mesh(earGeo, earMat); e1.position.set(-0.09, 0.55, 0.18); g.add(e1);
        var e2 = new THREE.Mesh(earGeo, earMat); e2.position.set(0.09, 0.55, 0.18); g.add(e2);
        var tail = addBox(g, 0.07, 0.28, 0.07, 0xd9873b, 0, 0.30, -0.25);
        tail.rotation.x = -0.45;
      } else if (k === "rug") {
        var rug = new THREE.Mesh(
          new THREE.BoxGeometry(2.6, 0.03, 1.9),
          new THREE.MeshStandardMaterial({ color: 0x5c4f7a, roughness: 0.95 })
        );
        rug.position.y = 0.015;
        rug.receiveShadow = true;
        g.add(rug);
      } else {
        addBox(g, 0.55, 0.55, 0.55, 0x7655d9, 0, 0.275, 0);
      }
      return g;
    }

    var stateData = { items: [], selectedId: null, locked: false, style: "apartment", skyPhase: "night", dimmed: false };
    var itemMeshes = {};
    var bounceMap = {};

    function fracToWorldX(fx) { return (fx - 0.5) * 7.2; }
    function fracToWorldZ(fy) { return (fy - 0.5) * 5.2; }
    function worldXToFrac(wx) { return Math.max(0.06, Math.min(0.94, wx / 7.2 + 0.5)); }
    function worldZToFrac(wz) { return Math.max(0.08, Math.min(0.94, wz / 5.2 + 0.5)); }

    window._syncRoomInternal = function(jsonStr) {
      try {
        var next = JSON.parse(jsonStr);
        stateData = next;
        buildRoomShell(next.style || "apartment", next.skyPhase || "night", !!next.dimmed);

        var keepIds = {};
        (next.items || []).forEach(function(item) {
          keepIds[item.id] = true;
          var mesh = itemMeshes[item.id];
          if (!mesh || mesh.userData.kind !== item.value || mesh.userData.type !== item.type) {
            if (mesh) itemsGroup.remove(mesh);
            mesh = create3DItem(item);
            itemsGroup.add(mesh);
            itemMeshes[item.id] = mesh;
          }
          var baseY = (item.heightStep || 0) * 0.35;
          mesh.userData.baseY = baseY;
          mesh.position.set(fracToWorldX(item.x), baseY, fracToWorldZ(item.y));
          mesh.rotation.y = (item.rot || 0) * Math.PI / 180;
          var sc = item.scale || 1.0;
          mesh.scale.set(sc, sc, sc);
        });

        Object.keys(itemMeshes).forEach(function(id) {
          if (!keepIds[id]) {
            itemsGroup.remove(itemMeshes[id]);
            delete itemMeshes[id];
          }
        });

        updateSelectionRing();
      } catch (e) { }
    };

    function updateSelectionRing() {
      var sel = stateData.selectedId && !stateData.locked ? itemMeshes[stateData.selectedId] : null;
      if (sel) {
        selectionRing.visible = true;
        selectionRing.position.set(sel.position.x, 0.03, sel.position.z);
        var s = Math.max(0.8, sel.scale.x);
        selectionRing.scale.set(s, s, 1);
      } else {
        selectionRing.visible = false;
      }
    }

    var raycaster = new THREE.Raycaster();
    var floorPlane = new THREE.Plane(new THREE.Vector3(0, 1, 0), 0);
    var pointer = new THREE.Vector2();

    function setPointer(clientX, clientY) {
      var rect = canvas.getBoundingClientRect();
      pointer.x = ((clientX - rect.left) / rect.width) * 2 - 1;
      pointer.y = -((clientY - rect.top) / rect.height) * 2 + 1;
    }

    function pickItemAt(clientX, clientY) {
      setPointer(clientX, clientY);
      raycaster.setFromCamera(pointer, camera);
      var hits = raycaster.intersectObjects(itemsGroup.children, true);
      if (hits.length === 0) return null;
      var obj = hits[0].object;
      while (obj && obj.parent !== itemsGroup) obj = obj.parent;
      return obj && obj.userData ? obj.userData.id : null;
    }

    function intersectFloor(clientX, clientY, targetY) {
      setPointer(clientX, clientY);
      raycaster.setFromCamera(pointer, camera);
      floorPlane.constant = -(targetY || 0);
      var pt = new THREE.Vector3();
      if (raycaster.ray.intersectPlane(floorPlane, pt)) return pt;
      return null;
    }

    var mode = "none";
    var dragId = null;
    var dragOffset = new THREE.Vector3();
    var lastX = 0, lastY = 0, downX = 0, downY = 0;
    var totalDragDist = 0;
    var pinchStartDist = 0;
    var pinchStartRadius = camRadius;

    function getTouchDist(t1, t2) {
      var dx = t1.clientX - t2.clientX;
      var dy = t1.clientY - t2.clientY;
      return Math.sqrt(dx * dx + dy * dy);
    }

    canvas.addEventListener("touchstart", function(e) {
      e.preventDefault();
      if (e.touches.length === 2) {
        mode = "pinch";
        dragId = null;
        pinchStartDist = getTouchDist(e.touches[0], e.touches[1]);
        pinchStartRadius = camRadius;
        return;
      }
      if (e.touches.length === 1) {
        var t = e.touches[0];
        downX = lastX = t.clientX;
        downY = lastY = t.clientY;
        totalDragDist = 0;
        var hitId = pickItemAt(t.clientX, t.clientY);
        if (!stateData.locked && hitId && hitId === stateData.selectedId) {
          mode = "drag";
          dragId = hitId;
          var mesh = itemMeshes[dragId];
          var hitPt = intersectFloor(t.clientX, t.clientY, mesh ? mesh.userData.baseY : 0);
          if (hitPt && mesh) {
            dragOffset.set(mesh.position.x - hitPt.x, 0, mesh.position.z - hitPt.z);
          } else {
            dragOffset.set(0, 0, 0);
          }
        } else {
          mode = "orbit";
          dragId = null;
        }
      }
    }, { passive: false });

    canvas.addEventListener("touchmove", function(e) {
      e.preventDefault();
      if (mode === "pinch" && e.touches.length === 2) {
        var d = getTouchDist(e.touches[0], e.touches[1]);
        if (pinchStartDist > 10) {
          camRadius = pinchStartRadius * (pinchStartDist / d);
          updateCamera();
        }
        return;
      }
      if (e.touches.length === 1) {
        var t = e.touches[0];
        var dx = t.clientX - lastX;
        var dy = t.clientY - lastY;
        totalDragDist += Math.sqrt(dx * dx + dy * dy);
        lastX = t.clientX;
        lastY = t.clientY;

        if (mode === "drag" && dragId && itemMeshes[dragId]) {
          var mesh = itemMeshes[dragId];
          var pt = intersectFloor(t.clientX, t.clientY, mesh.userData.baseY || 0);
          if (pt) {
            var nx = Math.max(-3.5, Math.min(3.5, pt.x + dragOffset.x));
            var nz = Math.max(-2.5, Math.min(2.5, pt.z + dragOffset.z));
            mesh.position.x = nx;
            mesh.position.z = nz;
            updateSelectionRing();
          }
        } else if (mode === "orbit") {
          camTheta -= dx * 0.0085;
          camPhi -= dy * 0.007;
          updateCamera();
        }
      }
    }, { passive: false });

    canvas.addEventListener("touchend", function(e) {
      e.preventDefault();
      if (mode === "drag" && dragId && itemMeshes[dragId]) {
        var mesh = itemMeshes[dragId];
        if (window.AndroidBridge && totalDragDist > 6) {
          window.AndroidBridge.onItemMoved(dragId, worldXToFrac(mesh.position.x), worldZToFrac(mesh.position.z));
        }
      }
      if (totalDragDist < 12 && e.touches.length === 0) {
        var tappedId = pickItemAt(downX, downY);
        if (tappedId && itemMeshes[tappedId]) {
          var kind = itemMeshes[tappedId].userData.kind;
          if (kind === "cat") {
            bounceMap[tappedId] = 1.0;
            if (window.AndroidBridge) window.AndroidBridge.onPetTapped(tappedId);
          } else if (kind === "lamp") {
            if (window.AndroidBridge) window.AndroidBridge.onLightTapped();
          }
        }
        if (!stateData.locked) {
          stateData.selectedId = tappedId || null;
          updateSelectionRing();
          if (window.AndroidBridge) window.AndroidBridge.onSelectItem(tappedId || "");
        }
      }
      if (e.touches.length === 0) {
        mode = "none";
        dragId = null;
      }
    }, { passive: false });

    function animate() {
      requestAnimationFrame(animate);
      Object.keys(bounceMap).forEach(function(id) {
        var v = bounceMap[id];
        var mesh = itemMeshes[id];
        if (mesh && v > 0) {
          v -= 0.05;
          var jump = Math.sin(Math.max(0, v) * Math.PI) * 0.55;
          mesh.position.y = (mesh.userData.baseY || 0) + jump;
          if (v <= 0) {
            mesh.position.y = mesh.userData.baseY || 0;
            delete bounceMap[id];
          } else {
            bounceMap[id] = v;
          }
        } else {
          delete bounceMap[id];
        }
      });
      renderer.render(scene, camera);
    }

    engineReady = true;
    if (pendingState) {
      window._syncRoomInternal(pendingState);
    } else {
      statusEl.classList.add("hidden");
    }
    animate();
  }

  loadPair(0);
})();
</script>
</body>
</html>
""".trimIndent()
