package com.lifequest.app

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

data class ChatLine(
    val id: String,
    val text: String,
    val user: Boolean,
    val imageFile: String? = null
)

private const val DEFAULT_OLLAMA_URL = "http://192.168.1.100:11434"
private const val DEFAULT_OLLAMA_MODEL = "qwen2.5:7b"
private const val DEFAULT_SYSTEM_PROMPT =
    "Ты дружелюбный ИИ-наставник в приложении LifeQuest. Отвечай по-русски, коротко, понятно и по делу."

private fun defaultChatLines(): List<ChatLine> = listOf(
    ChatLine(
        id = "welcome_1",
        text = "Привет! Я подключён к локальной Ollama на твоём ПК. Нажми на шестерёнку в правом верхнем углу, укажи IP компьютера и выбери модель — и можем общаться.",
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

private fun normalizeOllamaUrl(raw: String): String {
    val trimmed = raw.trim().trimEnd('/')
    if (trimmed.isEmpty()) return DEFAULT_OLLAMA_URL
    return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
        trimmed
    } else {
        "http://$trimmed"
    }
}

private fun encodeImageBase64(context: Context, fileName: String): String? {
    return try {
        val file = File(File(context.filesDir, "chat_images"), fileName)
        if (!file.exists()) return null
        Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
    } catch (_: Throwable) {
        null
    }
}

private fun fetchOllamaModels(baseUrl: String): Result<List<String>> {
    return try {
        val url = URL("${normalizeOllamaUrl(baseUrl)}/api/tags")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6000
            readTimeout = 8000
        }
        val code = conn.responseCode
        val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        conn.disconnect()

        if (code !in 200..299) {
            return Result.failure(Exception("Сервер ответил кодом $code"))
        }
        val arr = JSONObject(body).optJSONArray("models") ?: JSONArray()
        val names = buildList {
            for (i in 0 until arr.length()) {
                val name = arr.optJSONObject(i)?.optString("name", "").orEmpty()
                if (name.isNotBlank()) add(name)
            }
        }
        Result.success(names)
    } catch (e: Exception) {
        Result.failure(e)
    }
}

private fun requestOllamaReply(
    context: Context,
    baseUrl: String,
    model: String,
    systemPrompt: String,
    history: List<ChatLine>
): Result<String> {
    return try {
        val url = URL("${normalizeOllamaUrl(baseUrl)}/api/chat")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 10000
            readTimeout = 120000
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }

        val msgsJson = JSONArray()
        if (systemPrompt.isNotBlank()) {
            msgsJson.put(
                JSONObject()
                    .put("role", "system")
                    .put("content", systemPrompt.trim())
            )
        }

        // Берём последние 16 сообщений, чтобы не перегружать контекст
        val recent = history.filter { it.id != "welcome_1" }.takeLast(16)
        recent.forEach { line ->
            val msgObj = JSONObject()
                .put("role", if (line.user) "user" else "assistant")
                .put("content", line.text.ifBlank { "Посмотри на это изображение." })

            if (line.user && line.imageFile != null) {
                val b64 = encodeImageBase64(context, line.imageFile)
                if (b64 != null) {
                    msgObj.put("images", JSONArray().put(b64))
                }
            }
            msgsJson.put(msgObj)
        }

        val payload = JSONObject()
            .put("model", model.trim().ifEmpty { DEFAULT_OLLAMA_MODEL })
            .put("messages", msgsJson)
            .put("stream", false)

        conn.outputStream.use { os ->
            os.write(payload.toString().toByteArray(Charsets.UTF_8))
        }

        val code = conn.responseCode
        val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        conn.disconnect()

        if (code !in 200..299) {
            val errMsg = runCatching { JSONObject(body).optString("error") }.getOrNull().orEmpty()
            return Result.failure(
                Exception(
                    if (errMsg.isNotBlank()) "Ollama: $errMsg"
                    else "Ошибка сервера ($code)"
                )
            )
        }

        val content = JSONObject(body)
            .optJSONObject("message")
            ?.optString("content", "")
            ?.trim()
            .orEmpty()

        if (content.isBlank()) {
            Result.failure(Exception("Модель вернула пустой ответ"))
        } else {
            Result.success(content)
        }
    } catch (e: Exception) {
        Result.failure(e)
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
    var showOllamaSettings by remember { mutableStateOf(false) }
    var isSending by remember { mutableStateOf(false) }

    var ollamaUrl by remember {
        mutableStateOf(prefs.getString("ollama_url", DEFAULT_OLLAMA_URL) ?: DEFAULT_OLLAMA_URL)
    }
    var ollamaModel by remember {
        mutableStateOf(prefs.getString("ollama_model", DEFAULT_OLLAMA_MODEL) ?: DEFAULT_OLLAMA_MODEL)
    }
    var systemPrompt by remember {
        mutableStateOf(prefs.getString("ollama_system_prompt", DEFAULT_SYSTEM_PROMPT) ?: DEFAULT_SYSTEM_PROMPT)
    }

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

    LaunchedEffect(messages.size, isSending) {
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
                Text(
                    "Ollama · $ollamaModel",
                    color = palette.muted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showOllamaSettings = true }) {
                    Icon(Icons.Default.Settings, contentDescription = "Настройки Ollama", tint = palette.accent)
                }
                if (messages.size > 1) {
                    IconButton(onClick = { askClearChat = true }) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = "Очистить чат", tint = palette.muted)
                    }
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

            if (isSending) {
                item(key = "typing_indicator") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                        Surface(color = palette.surface, shape = RoundedCornerShape(18.dp)) {
                            Row(
                                Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.accent
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("Думает...", color = palette.muted, fontSize = 13.sp)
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
                    Text("Для картинок нужна vision-модель (например, llava или gemma3)", color = palette.muted, fontSize = 11.sp)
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
                enabled = !isSending,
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
                if (input.isEmpty()) Text("Напиши сообщение...", color = palette.muted, fontSize = 14.sp)
                BasicTextField(
                    value = input,
                    onValueChange = { input = it },
                    enabled = !isSending,
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4,
                    cursorBrush = SolidColor(palette.accent),
                    textStyle = androidx.compose.ui.text.TextStyle(color = palette.ink, fontSize = 14.sp)
                )
            }
            Spacer(Modifier.width(4.dp))
            IconButton(
                enabled = !isSending,
                onClick = {
                    val trimmed = input.trim()
                    val attached = pendingImageFile
                    if (trimmed.isNotEmpty() || attached != null) {
                        val userMsg = ChatLine(
                            id = "u_${UUID.randomUUID().toString().take(8)}",
                            text = trimmed,
                            user = true,
                            imageFile = attached
                        )
                        messages.add(userMsg)
                        input = ""
                        pendingImageFile = null
                        saveChatLines(prefs, messages)

                        val snapshot = messages.toList()
                        isSending = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                requestOllamaReply(
                                    context = context,
                                    baseUrl = ollamaUrl,
                                    model = ollamaModel,
                                    systemPrompt = systemPrompt,
                                    history = snapshot
                                )
                            }
                            isSending = false
                            val replyText = result.getOrElse { err ->
                                "Не получилось достучаться до Ollama (${err.message ?: "нет связи"}).\n" +
                                    "Проверь, что ПК и телефон в одном Wi-Fi, Ollama запущена с OLLAMA_HOST=0.0.0.0, а в настройках (шестерёнка) указан верный IP."
                            }
                            messages.add(
                                ChatLine(
                                    id = "ai_${UUID.randomUUID().toString().take(8)}",
                                    text = replyText,
                                    user = false
                                )
                            )
                            saveChatLines(prefs, messages)
                        }
                    }
                }
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Отправить",
                    tint = if (isSending) palette.muted else palette.accent
                )
            }
        }
    }

    if (showOllamaSettings) {
        OllamaSettingsDialog(
            initialUrl = ollamaUrl,
            initialModel = ollamaModel,
            initialSystemPrompt = systemPrompt,
            onDismiss = { showOllamaSettings = false },
            onSave = { newUrl, newModel, newPrompt ->
                val cleanUrl = normalizeOllamaUrl(newUrl)
                val cleanModel = newModel.trim().ifEmpty { DEFAULT_OLLAMA_MODEL }
                val cleanPrompt = newPrompt.trim().ifEmpty { DEFAULT_SYSTEM_PROMPT }
                ollamaUrl = cleanUrl
                ollamaModel = cleanModel
                systemPrompt = cleanPrompt
                prefs.edit()
                    .putString("ollama_url", cleanUrl)
                    .putString("ollama_model", cleanModel)
                    .putString("ollama_system_prompt", cleanPrompt)
                    .apply()
                showOllamaSettings = false
                Toast.makeText(context, "Настройки Ollama сохранены", Toast.LENGTH_SHORT).show()
            }
        )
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

@Composable
private fun OllamaSettingsDialog(
    initialUrl: String,
    initialModel: String,
    initialSystemPrompt: String,
    onDismiss: () -> Unit,
    onSave: (url: String, model: String, systemPrompt: String) -> Unit
) {
    val palette = LocalAppPalette.current
    val scope = rememberCoroutineScope()

    var urlDraft by remember { mutableStateOf(initialUrl) }
    var modelDraft by remember { mutableStateOf(initialModel) }
    var promptDraft by remember { mutableStateOf(initialSystemPrompt) }

    var testing by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var statusOk by remember { mutableStateOf(false) }
    var foundModels by remember { mutableStateOf<List<String>>(emptyList()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .imePadding()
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
                    Text("Настройки Ollama", color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, null, tint = palette.muted)
                    }
                }

                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = urlDraft,
                    onValueChange = { urlDraft = it },
                    label = { Text("Адрес ПК (IP:11434)") },
                    placeholder = { Text("http://192.168.1.42:11434") },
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
                    value = modelDraft,
                    onValueChange = { modelDraft = it },
                    label = { Text("Название модели") },
                    placeholder = { Text("qwen2.5:7b") },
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
                FilledTonalButton(
                    enabled = !testing,
                    onClick = {
                        testing = true
                        statusText = null
                        scope.launch {
                            val res = withContext(Dispatchers.IO) { fetchOllamaModels(urlDraft) }
                            testing = false
                            res.onSuccess { list ->
                                foundModels = list
                                statusOk = true
                                statusText = if (list.isEmpty()) {
                                    "Связь есть! Но на ПК пока не скачано ни одной модели."
                                } else {
                                    "Связь есть! Нажми на модель ниже, чтобы выбрать:"
                                }
                            }.onFailure { err ->
                                foundModels = emptyList()
                                statusOk = false
                                statusText = "Нет связи: ${err.message ?: "проверь IP и Wi-Fi"}"
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = palette.surfaceSoft,
                        contentColor = palette.accent
                    )
                ) {
                    if (testing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = palette.accent)
                        Spacer(Modifier.width(8.dp))
                        Text("Проверяю...", fontWeight = FontWeight.Bold)
                    } else {
                        Text("Проверить связь и загрузить модели", fontWeight = FontWeight.Bold)
                    }
                }

                if (statusText != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        statusText!!,
                        color = if (statusOk) palette.green else palette.danger,
                        fontSize = 12.sp
                    )
                }

                if (foundModels.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        foundModels.forEach { m ->
                            val active = m == modelDraft.trim()
                            Surface(
                                onClick = { modelDraft = m },
                                color = if (active) palette.accent else palette.bg,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (active) palette.accent else palette.divider)
                            ) {
                                Text(
                                    m,
                                    color = if (active) Color.White else palette.ink,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = promptDraft,
                    onValueChange = { promptDraft = it },
                    label = { Text("Характер / системный промпт") },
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

                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("Отмена", color = palette.muted)
                    }
                    Button(
                        onClick = { onSave(urlDraft, modelDraft, promptDraft) },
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
