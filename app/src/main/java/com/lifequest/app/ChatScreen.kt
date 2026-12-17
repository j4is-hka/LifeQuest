package com.lifequest.app

import android.content.SharedPreferences
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class ChatLine(
    val id: String,
    val text: String,
    val user: Boolean,
    val imageFile: String? = null
)

private fun defaultChatLines(): List<ChatLine> = listOf(
    ChatLine(
        id = "welcome_1",
        text = "Привет! Я буду твоим ИИ-наставником. Сюда уже можно прикреплять скриншоты и PNG-картинки — когда подключим модель, я смогу разбирать их и собирать задачи.",
        user = false
    )
)

internal fun saveChatLines(prefs: SharedPreferences, lines: List<ChatLine>) {
    val arr = JSONArray()
    lines.forEach { msg ->
        val obj = JSONObject()
        obj.put("id", msg.id)
        obj.put("text", msg.text)
        obj.put("user", msg.user)
        if (msg.imageFile != null) obj.put("image", msg.imageFile)
        arr.put(obj)
    }
    prefs.edit().putString("chat_messages_json", arr.toString()).apply()
}

internal fun loadChatLines(prefs: SharedPreferences): List<ChatLine> {
    val raw = prefs.getString("chat_messages_json", null) ?: return defaultChatLines()
    return try {
        val arr = JSONArray(raw)
        if (arr.length() == 0) return defaultChatLines()
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val img = obj.optString("image", "").takeIf { it.isNotBlank() }
                add(
                    ChatLine(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        text = obj.optString("text", ""),
                        user = obj.optBoolean("user", false),
                        imageFile = img
                    )
                )
            }
        }
    } catch (_: Exception) {
        defaultChatLines()
    }
}

@Composable
fun ChatScreen(prefs: SharedPreferences) {
    val palette = LocalAppPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val messages = remember { mutableStateListOf<ChatLine>().apply { addAll(loadChatLines(prefs)) } }
    var input by remember { mutableStateOf("") }
    var pendingImageFile by remember { mutableStateOf<String?>(null) }
    var previewImageFile by remember { mutableStateOf<String?>(null) }
    var askClearChat by remember { mutableStateOf(false) }

    val bitmapCache = remember { mutableStateMapOf<String, ImageBitmap>() }

    // Подгружаем все картинки из истории и предпросмотра
    val allImageFiles = remember(messages.toList(), pendingImageFile) {
        (messages.mapNotNull { it.imageFile } + listOfNotNull(pendingImageFile)).distinct()
    }
    LaunchedEffect(allImageFiles) {
        allImageFiles.forEach { fileName ->
            if (!bitmapCache.containsKey(fileName)) {
                val loaded = withContext(Dispatchers.IO) { loadBitmapFromDir(context, "chat_images", fileName) }
                if (loaded != null) bitmapCache[fileName] = loaded
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val fileName = withContext(Dispatchers.IO) {
                    importBitmapToDir(context, uri, "chat_images", "chat", 1200)
                }
                if (fileName != null) {
                    pendingImageFile?.let { old -> deleteFileFromDir(context, "chat_images", old) }
                    pendingImageFile = fileName
                    val bmp = withContext(Dispatchers.IO) { loadBitmapFromDir(context, "chat_images", fileName) }
                    if (bmp != null) bitmapCache[fileName] = bmp
                } else {
                    Toast.makeText(context, "Не удалось прикрепить картинку", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 14.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("ИИ-наставник", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = palette.ink)
                Text("Можно отправлять текст и скриншоты (PNG)", color = palette.muted, fontSize = 12.sp)
            }
            if (messages.size > 1) {
                IconButton(onClick = { askClearChat = true }) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = "Очистить чат", tint = palette.muted)
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.user) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        color = if (msg.user) palette.surfaceSoft else palette.surface,
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(Modifier.widthIn(max = 290.dp).padding(12.dp)) {
                            if (msg.imageFile != null) {
                                val bmp = bitmapCache[msg.imageFile]
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = "Изображение",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 120.dp, max = 230.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { previewImageFile = msg.imageFile }
                                    )
                                } else {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(100.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(palette.bg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("Картинка", color = palette.muted, fontSize = 12.sp)
                                    }
                                }
                                if (msg.text.isNotBlank()) Spacer(Modifier.height(8.dp))
                            }
                            if (msg.text.isNotBlank()) {
                                Text(msg.text, color = palette.ink, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        }

        // Предпросмотр прикреплённого PNG / скриншота перед отправкой
        if (pendingImageFile != null) {
            val bmp = bitmapCache[pendingImageFile]
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(64.dp)) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = "Вложение",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, palette.accent, RoundedCornerShape(12.dp))
                        )
                    }
                    Surface(
                        onClick = {
                            pendingImageFile?.let { deleteFileFromDir(context, "chat_images", it) }
                            pendingImageFile = null
                        },
                        color = palette.danger,
                        shape = CircleShape,
                        modifier = Modifier.size(22.dp).align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Close, null, tint = Color.White, modifier = Modifier.size(13.dp))
                        }
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Изображение прикреплено", color = palette.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("Можно дописать подпись или сразу отправить", color = palette.muted, fontSize = 11.sp)
                }
            }
            HorizontalDivider(color = palette.divider)
        }

        // Панель ввода
        Row(
            Modifier.fillMaxWidth().background(palette.surface).padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            ) {
                Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Прикрепить PNG", tint = palette.accent)
            }
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(palette.bg)
                    .padding(horizontal = 15.dp, vertical = 12.dp)
            ) {
                if (input.isEmpty()) Text("Напиши или прикрепи скриншот...", color = palette.muted, fontSize = 14.sp)
                BasicTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4,
                    cursorBrush = SolidColor(palette.accent),
                    textStyle = androidx.compose.ui.text.TextStyle(color = palette.ink, fontSize = 14.sp)
                )
            }
            Spacer(Modifier.width(4.dp))
            IconButton(
                onClick = {
                    val trimmed = input.trim()
                    val attached = pendingImageFile
                    if (trimmed.isNotEmpty() || attached != null) {
                        messages.add(
                            ChatLine(
                                id = "u_${UUID.randomUUID().toString().take(8)}",
                                text = trimmed,
                                user = true,
                                imageFile = attached
                            )
                        )
                        val reply = if (attached != null) {
                            "Скриншот получен и сохранён в чате. Когда подключим ИИ-модель, я смогу распознавать расписание и задания прямо с таких картинок."
                        } else {
                            "Сообщение сохранено в макете. Когда подключим ИИ, здесь появятся настоящие ответы."
                        }
                        messages.add(
                            ChatLine(
                                id = "ai_${UUID.randomUUID().toString().take(8)}",
                                text = reply,
                                user = false
                            )
                        )
                        input = ""
                        pendingImageFile = null
                        saveChatLines(prefs, messages)
                    }
                }
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Отправить", tint = palette.accent)
            }
        }
    }

    if (previewImageFile != null) {
        val fullBmp = bitmapCache[previewImageFile]
        Dialog(
            onDismissRequest = { previewImageFile = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.88f))
                    .clickable { previewImageFile = null }
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                if (fullBmp != null) {
                    Image(
                        bitmap = fullBmp,
                        contentDescription = "Просмотр",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    )
                }
                IconButton(
                    onClick = { previewImageFile = null },
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 12.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = Color.White)
                }
            }
        }
    }

    if (askClearChat) {
        AlertDialog(
            onDismissRequest = { askClearChat = false },
            containerColor = palette.surface,
            titleContentColor = palette.ink,
            textContentColor = palette.muted,
            title = { Text("Очистить историю чата?") },
            text = { Text("Все сообщения и прикреплённые скриншоты в чате будут удалены.") },
            confirmButton = {
                TextButton(onClick = {
                    clearAllFilesInDir(context, "chat_images")
                    bitmapCache.clear()
                    pendingImageFile = null
                    messages.clear()
                    messages.addAll(defaultChatLines())
                    saveChatLines(prefs, messages)
                    askClearChat = false
                }) { Text("Очистить", color = palette.danger, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { askClearChat = false }) { Text("Отмена", color = palette.muted) }
            }
        )
    }
}
