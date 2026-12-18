package com.lifequest.app

import android.content.SharedPreferences
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import kotlin.random.Random

// ---------------- Модель персонажа (стиль Toca Boca / Avatar World) ----------------

data class CharacterConfig(
    val skinIndex: Int = 1,
    val hairStyle: Int = 1,
    val hairColorIndex: Int = 1,
    val eyeStyle: Int = 0,
    val eyeColorIndex: Int = 0,
    val mouthStyle: Int = 0,
    val blushEnabled: Boolean = true,
    val topStyle: Int = 0,
    val topColorIndex: Int = 0,
    val bottomStyle: Int = 0,
    val bottomColorIndex: Int = 0,
    val accessoryStyle: Int = 0
)

private val CharOutline = Color(0xFF1E1826)

private val SkinTones = listOf(
    Color(0xFFFFF0E5),
    Color(0xFFFFDFC8),
    Color(0xFFF3C6A5),
    Color(0xFFD99E76),
    Color(0xFFA9714B),
    Color(0xFF6F4730)
)

private val HairColors = listOf(
    Color(0xFF231F29), // чёрный
    Color(0xFF5A3B2E), // каштановый
    Color(0xFFA66B43), // карамельный
    Color(0xFFF2D28B), // блонд
    Color(0xFFD96B52), // рыжий
    Color(0xFFF2A6C2), // розовый
    Color(0xFFA892E6), // лавандовый
    Color(0xFF7EC4E8), // голубой
    Color(0xFFF4F1F8)  // белый
)

private val EyeColors = listOf(
    Color(0xFF231F29),
    Color(0xFF5C4033),
    Color(0xFF4A78B8),
    Color(0xFF4D946A),
    Color(0xFF8A68C8),
    Color(0xFFC47A3D)
)

private val OutfitColors = listOf(
    Color(0xFF8E7CC3), // лаванда
    Color(0xFFE58A9E), // розовый
    Color(0xFF332E3D), // тёмный графит
    Color(0xFFF5EFEA), // молочный
    Color(0xFF6BB39B), // мята
    Color(0xFF74A8D8), // голубой
    Color(0xFFF2C26B), // горчичный
    Color(0xFFD96B6B)  // коралловый
)

private val BottomColors = listOf(
    Color(0xFF3D4966), // деним
    Color(0xFF282430), // чёрный
    Color(0xFFD8CFC4), // беж
    Color(0xFF7B6B9E), // фиолетовый
    Color(0xFFD98A9C), // розовый
    Color(0xFF56786B)  // хаки
)

private val HairStyleNames = listOf("Короткие", "Каре", "Длинные", "Хвостики", "Пучок", "Кудри", "Шторка")
private val EyeStyleNames = listOf("Классика", "Блики", "Кошачьи", "Улыбка", "Звёздочки")
private val MouthStyleNames = listOf("Улыбка", "Котик :3", "Удивление", "Хитрый", "Спокойный")
private val TopStyleNames = listOf("Худи", "Свитер", "Футболка", "Платье", "Бомбер", "Рубашка")
private val BottomStyleNames = listOf("Джинсы", "Юбка", "Шорты", "Брюки")
private val AccessoryNames = listOf("Нет", "Очки", "Ушки", "Бантик", "Берет", "Наушники")

// ---------------- Сохранение и загрузка ----------------

internal fun saveCharacterConfig(prefs: SharedPreferences, cfg: CharacterConfig) {
    val obj = JSONObject().apply {
        put("skin", cfg.skinIndex)
        put("hairStyle", cfg.hairStyle)
        put("hairColor", cfg.hairColorIndex)
        put("eyeStyle", cfg.eyeStyle)
        put("eyeColor", cfg.eyeColorIndex)
        put("mouthStyle", cfg.mouthStyle)
        put("blush", cfg.blushEnabled)
        put("topStyle", cfg.topStyle)
        put("topColor", cfg.topColorIndex)
        put("bottomStyle", cfg.bottomStyle)
        put("bottomColor", cfg.bottomColorIndex)
        put("acc", cfg.accessoryStyle)
    }
    prefs.edit().putString("character_config_json", obj.toString()).apply()
}

internal fun loadCharacterConfig(prefs: SharedPreferences): CharacterConfig {
    val raw = prefs.getString("character_config_json", null) ?: return CharacterConfig()
    return try {
        val obj = JSONObject(raw)
        CharacterConfig(
            skinIndex = obj.optInt("skin", 1).coerceIn(0, SkinTones.lastIndex),
            hairStyle = obj.optInt("hairStyle", 1).coerceIn(0, HairStyleNames.lastIndex),
            hairColorIndex = obj.optInt("hairColor", 1).coerceIn(0, HairColors.lastIndex),
            eyeStyle = obj.optInt("eyeStyle", 0).coerceIn(0, EyeStyleNames.lastIndex),
            eyeColorIndex = obj.optInt("eyeColor", 0).coerceIn(0, EyeColors.lastIndex),
            mouthStyle = obj.optInt("mouthStyle", 0).coerceIn(0, MouthStyleNames.lastIndex),
            blushEnabled = obj.optBoolean("blush", true),
            topStyle = obj.optInt("topStyle", 0).coerceIn(0, TopStyleNames.lastIndex),
            topColorIndex = obj.optInt("topColor", 0).coerceIn(0, OutfitColors.lastIndex),
            bottomStyle = obj.optInt("bottomStyle", 0).coerceIn(0, BottomStyleNames.lastIndex),
            bottomColorIndex = obj.optInt("bottomColor", 0).coerceIn(0, BottomColors.lastIndex),
            accessoryStyle = obj.optInt("acc", 0).coerceIn(0, AccessoryNames.lastIndex)
        )
    } catch (_: Exception) {
        CharacterConfig()
    }
}

private fun randomCharacter(): CharacterConfig = CharacterConfig(
    skinIndex = Random.nextInt(SkinTones.size),
    hairStyle = Random.nextInt(HairStyleNames.size),
    hairColorIndex = Random.nextInt(HairColors.size),
    eyeStyle = Random.nextInt(EyeStyleNames.size),
    eyeColorIndex = Random.nextInt(EyeColors.size),
    mouthStyle = Random.nextInt(MouthStyleNames.size),
    blushEnabled = Random.nextBoolean(),
    topStyle = Random.nextInt(TopStyleNames.size),
    topColorIndex = Random.nextInt(OutfitColors.size),
    bottomStyle = Random.nextInt(BottomStyleNames.size),
    bottomColorIndex = Random.nextInt(BottomColors.size),
    accessoryStyle = Random.nextInt(AccessoryNames.size)
)

// ---------------- Экран редактора персонажа ----------------

@Composable
fun CharacterEditorScreen(
    initialConfig: CharacterConfig,
    hapticsEnabled: Boolean = true,
    onConfigChanged: (CharacterConfig) -> Unit
) {
    val palette = LocalAppPalette.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    var cfg by remember { mutableStateOf(initialConfig) }
    val categories = listOf("Волосы", "Лицо", "Кожа", "Одежда", "Аксессуары")
    var selectedTab by remember { mutableStateOf(0) }

    fun update(transform: (CharacterConfig) -> CharacterConfig) {
        cfg = transform(cfg)
        onConfigChanged(cfg)
    }

    Column(Modifier.fillMaxSize()) {
        // Шапка
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Редактор персонажа",
                    color = palette.ink,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Настрой внешность в стиле Toca Boca",
                    color = palette.muted,
                    fontSize = 11.sp
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        update { randomCharacter() }
                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                ) {
                    Icon(Icons.Default.Shuffle, contentDescription = "Случайный образ", tint = palette.accent)
                }
                Button(
                    onClick = {
                        onConfigChanged(cfg)
                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        Toast.makeText(context, "Персонаж сохранён!", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Готово", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Превью персонажа
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.95f)
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(palette.surface)
                .border(2.dp, CharOutline, RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
        ) {
            // Мягкий декоративный круг-фон за персонажем
            Box(
                modifier = Modifier
                    .size(210.dp)
                    .clip(CircleShape)
                    .background(palette.accent.copy(alpha = 0.14f))
            )
            TocaCharacterCanvas(
                config = cfg,
                modifier = Modifier
                    .fillMaxHeight(0.90f)
                    .aspectRatio(0.76f)
            )
        }

        // Вкладки категорий
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.forEachIndexed { idx, title ->
                val active = idx == selectedTab
                Surface(
                    onClick = { selectedTab = idx },
                    color = if (active) palette.accent else palette.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (active) palette.accent else palette.divider)
                ) {
                    Text(
                        text = title,
                        color = if (active) Color.White else palette.ink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Панель настроек выбранной категории
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1.0f)
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                when (selectedTab) {
                    0 -> { // Волосы
                        Text("Цвет волос", color = palette.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(8.dp))
                        ColorSwatchRow(
                            colors = HairColors,
                            selectedIndex = cfg.hairColorIndex,
                            onSelect = { idx -> update { it.copy(hairColorIndex = idx) } }
                        )
                        Spacer(Modifier.height(14.dp))
                        Text("Причёска", color = palette.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(8.dp))
                        OptionGrid(
                            items = HairStyleNames,
                            selectedIndex = cfg.hairStyle,
                            onSelect = { idx -> update { it.copy(hairStyle = idx) } }
                        )
                    }

                    1 -> { // Лицо
                        Text("Цвет глаз", color = palette.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(8.dp))
                        ColorSwatchRow(
                            colors = EyeColors,
                            selectedIndex = cfg.eyeColorIndex,
                            onSelect = { idx -> update { it.copy(eyeColorIndex = idx) } }
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("Глаза", color = palette.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(6.dp))
                        OptionChipRow(
                            items = EyeStyleNames,
                            selectedIndex = cfg.eyeStyle,
                            onSelect = { idx -> update { it.copy(eyeStyle = idx) } }
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("Рот", color = palette.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(6.dp))
                        OptionChipRow(
                            items = MouthStyleNames,
                            selectedIndex = cfg.mouthStyle,
                            onSelect = { idx -> update { it.copy(mouthStyle = idx) } }
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.bg)
                                .clickable { update { it.copy(blushEnabled = !it.blushEnabled) } }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Румянец", color = palette.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Switch(
                                checked = cfg.blushEnabled,
                                onCheckedChange = { v -> update { it.copy(blushEnabled = v) } },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = palette.accent
                                )
                            )
                        }
                    }

                    2 -> { // Кожа
                        Text("Оттенок кожи", color = palette.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(12.dp))
                        ColorSwatchRow(
                            colors = SkinTones,
                            selectedIndex = cfg.skinIndex,
                            swatchSizeDp = 42,
                            onSelect = { idx -> update { it.copy(skinIndex = idx) } }
                        )
                    }

                    3 -> { // Одежда
                        Text("Верх", color = palette.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(6.dp))
                        OptionChipRow(
                            items = TopStyleNames,
                            selectedIndex = cfg.topStyle,
                            onSelect = { idx -> update { it.copy(topStyle = idx) } }
                        )
                        Spacer(Modifier.height(8.dp))
                        ColorSwatchRow(
                            colors = OutfitColors,
                            selectedIndex = cfg.topColorIndex,
                            onSelect = { idx -> update { it.copy(topColorIndex = idx) } }
                        )
                        if (cfg.topStyle != 3) { // если не платье — показываем низ
                            Spacer(Modifier.height(12.dp))
                            Text("Низ", color = palette.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(6.dp))
                            OptionChipRow(
                                items = BottomStyleNames,
                                selectedIndex = cfg.bottomStyle,
                                onSelect = { idx -> update { it.copy(bottomStyle = idx) } }
                            )
                            Spacer(Modifier.height(8.dp))
                            ColorSwatchRow(
                                colors = BottomColors,
                                selectedIndex = cfg.bottomColorIndex,
                                onSelect = { idx -> update { it.copy(bottomColorIndex = idx) } }
                            )
                        }
                    }

                    else -> { // Аксессуары
                        Text("Аксессуары", color = palette.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(10.dp))
                        OptionGrid(
                            items = AccessoryNames,
                            selectedIndex = cfg.accessoryStyle,
                            onSelect = { idx -> update { it.copy(accessoryStyle = idx) } }
                        )
                    }
                }
            }
        }
    }
}

// ---------------- UI-компоненты выбора ----------------

@Composable
private fun ColorSwatchRow(
    colors: List<Color>,
    selectedIndex: Int,
    swatchSizeDp: Int = 34,
    onSelect: (Int) -> Unit
) {
    val palette = LocalAppPalette.current
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        colors.forEachIndexed { idx, col ->
            val active = idx == selectedIndex
            Box(
                modifier = Modifier
                    .size(swatchSizeDp.dp)
                    .clip(CircleShape)
                    .background(col)
                    .border(
                        width = if (active) 3.dp else 1.5.dp,
                        color = if (active) palette.accent else CharOutline.copy(alpha = 0.65f),
                        shape = CircleShape
                    )
                    .clickable { onSelect(idx) },
                contentAlignment = Alignment.Center
            ) {
                if (active) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        tint = if (col == Color(0xFF231F29) || col == Color(0xFF332E3D) || col == Color(0xFF282430)) Color.White else CharOutline,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OptionChipRow(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val palette = LocalAppPalette.current
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEachIndexed { idx, label ->
            val active = idx == selectedIndex
            Surface(
                onClick = { onSelect(idx) },
                color = if (active) palette.accent else palette.bg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (active) palette.accent else palette.divider)
            ) {
                Text(
                    label,
                    color = if (active) Color.White else palette.ink,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
private fun OptionGrid(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val palette = LocalAppPalette.current
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(items) { idx, label ->
            val active = idx == selectedIndex
            Surface(
                onClick = { onSelect(idx) },
                color = if (active) palette.accent else palette.bg,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, if (active) palette.accent else palette.divider)
            ) {
                Box(
                    Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        color = if (active) Color.White else palette.ink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

// ---------------- Отрисовка 2D-персонажа в стиле Toca Boca ----------------

@Composable
fun TocaCharacterCanvas(
    config: CharacterConfig,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = (minOf(w, h) * 0.022f).coerceIn(2.dp.toPx(), 4.dp.toPx())
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)

        val skin = SkinTones.getOrElse(config.skinIndex) { SkinTones[1] }
        val hair = HairColors.getOrElse(config.hairColorIndex) { HairColors[1] }
        val eyeCol = EyeColors.getOrElse(config.eyeColorIndex) { EyeColors[0] }
        val topCol = OutfitColors.getOrElse(config.topColorIndex) { OutfitColors[0] }
        val bottomCol = BottomColors.getOrElse(config.bottomColorIndex) { BottomColors[0] }

        fun rr(col: Color, x: Float, y: Float, rw: Float, rh: Float, r: Float) {
            drawRoundRect(col, Offset(x, y), Size(rw, rh), CornerRadius(r))
            drawRoundRect(CharOutline, Offset(x, y), Size(rw, rh), CornerRadius(r), style = stroke)
        }

        fun circ(col: Color, cx: Float, cy: Float, rad: Float) {
            drawCircle(col, rad, Offset(cx, cy))
            drawCircle(CharOutline, rad, Offset(cx, cy), style = stroke)
        }

        val cx = w * 0.50f
        val headCy = h * 0.34f
        val headR = w * 0.27f

        // 1. Задний слой волос (за головой и плечами)
        when (config.hairStyle) {
            1 -> { // Каре
                rr(hair, cx - headR * 1.15f, headCy - headR * 0.75f, headR * 2.30f, headR * 1.85f, headR * 0.65f)
            }
            2 -> { // Длинные
                rr(hair, cx - headR * 1.18f, headCy - headR * 0.70f, headR * 2.36f, h * 0.50f, headR * 0.75f)
            }
            3 -> { // Два хвостика
                circ(hair, cx - headR * 1.15f, headCy + headR * 0.20f, headR * 0.52f)
                circ(hair, cx + headR * 1.15f, headCy + headR * 0.20f, headR * 0.52f)
                rr(hair, cx - headR * 1.05f, headCy - headR * 0.85f, headR * 2.10f, headR * 1.40f, headR * 0.70f)
            }
            4 -> { // Пучок сверху
                circ(hair, cx, headCy - headR * 1.15f, headR * 0.44f)
            }
            5 -> { // Кудри
                listOf(
                    Offset(-1.05f, -0.35f), Offset(1.05f, -0.35f),
                    Offset(-1.12f, 0.25f), Offset(1.12f, 0.25f),
                    Offset(-0.85f, 0.78f), Offset(0.85f, 0.78f)
                ).forEach { off ->
                    circ(hair, cx + headR * off.x, headCy + headR * off.y, headR * 0.46f)
                }
            }
            6 -> { // Шторка (средняя длина)
                rr(hair, cx - headR * 1.12f, headCy - headR * 0.75f, headR * 2.24f, headR * 1.75f, headR * 0.60f)
            }
        }

        // 2. Тень под ногами
        drawOval(
            color = Color.Black.copy(alpha = 0.14f),
            topLeft = Offset(cx - w * 0.22f, h * 0.90f),
            size = Size(w * 0.44f, h * 0.055f)
        )

        // 3. Ноги и ботинки
        val legW = w * 0.115f
        val legTop = h * 0.72f
        val legH = h * 0.18f
        val leftLegX = cx - w * 0.145f
        val rightLegX = cx + w * 0.03f

        val legColor = when {
            config.topStyle == 3 -> skin // платье
            config.bottomStyle == 1 || config.bottomStyle == 2 -> skin // юбка или шорты
            else -> bottomCol
        }
        rr(legColor, leftLegX, legTop, legW, legH, legW * 0.4f)
        rr(legColor, rightLegX, legTop, legW, legH, legW * 0.4f)

        // Ботиночки
        rr(Color(0xFF2B2635), leftLegX - w * 0.02f, h * 0.855f, legW + w * 0.035f, h * 0.065f, h * 0.03f)
        rr(Color(0xFF2B2635), rightLegX - w * 0.015f, h * 0.855f, legW + w * 0.035f, h * 0.065f, h * 0.03f)

        // 4. Ручки (за туловищем по бокам)
        val armW = w * 0.105f
        val armH = h * 0.21f
        val armY = h * 0.545f
        val sleeveCol = if (config.topStyle == 2) skin else topCol
        rr(skin, cx - w * 0.275f, armY + armH * 0.55f, armW, armH * 0.48f, armW * 0.5f)
        rr(skin, cx + w * 0.170f, armY + armH * 0.55f, armW, armH * 0.48f, armW * 0.5f)
        rr(sleeveCol, cx - w * 0.275f, armY, armW, armH * 0.70f, armW * 0.48f)
        rr(sleeveCol, cx + w * 0.170f, armY, armW, armH * 0.70f, armW * 0.48f)

        // 5. Туловище и одежда
        val bodyW = w * 0.36f
        val bodyLeft = cx - bodyW / 2f
        val bodyTop = h * 0.53f
        val bodyH = h * 0.22f

        if (config.topStyle == 3) {
            // Платье (трапеция)
            val dress = Path().apply {
                moveTo(bodyLeft + bodyW * 0.10f, bodyTop)
                lineTo(bodyLeft + bodyW * 0.90f, bodyTop)
                lineTo(bodyLeft + bodyW * 1.18f, h * 0.80f)
                lineTo(bodyLeft - bodyW * 0.18f, h * 0.80f)
                close()
            }
            drawPath(dress, topCol)
            drawPath(dress, CharOutline, style = stroke)
        } else {
            // Низ (юбка / шорты / верх брюк)
            if (config.bottomStyle == 1) {
                val skirt = Path().apply {
                    moveTo(bodyLeft + bodyW * 0.05f, h * 0.70f)
                    lineTo(bodyLeft + bodyW * 0.95f, h * 0.70f)
                    lineTo(bodyLeft + bodyW * 1.14f, h * 0.82f)
                    lineTo(bodyLeft - bodyW * 0.14f, h * 0.82f)
                    close()
                }
                drawPath(skirt, bottomCol)
                drawPath(skirt, CharOutline, style = stroke)
            } else {
                rr(bottomCol, bodyLeft + bodyW * 0.04f, h * 0.69f, bodyW * 0.92f, h * 0.095f, w * 0.04f)
            }

            // Верх
            rr(topCol, bodyLeft, bodyTop, bodyW, bodyH, w * 0.09f)

            // Детали верха
            when (config.topStyle) {
                0 -> { // Худи: карман-кенгуру и завязки
                    rr(topCol.copy(alpha = 0.85f), cx - bodyW * 0.26f, bodyTop + bodyH * 0.56f, bodyW * 0.52f, bodyH * 0.30f, w * 0.04f)
                    drawLine(Color.White, Offset(cx - bodyW * 0.12f, bodyTop + bodyH * 0.12f), Offset(cx - bodyW * 0.12f, bodyTop + bodyH * 0.40f), strokeWidth = sw * 0.8f, cap = StrokeCap.Round)
                    drawLine(Color.White, Offset(cx + bodyW * 0.12f, bodyTop + bodyH * 0.12f), Offset(cx + bodyW * 0.12f, bodyTop + bodyH * 0.40f), strokeWidth = sw * 0.8f, cap = StrokeCap.Round)
                }
                1 -> { // Свитер: полоска по центру
                    rr(Color.White.copy(alpha = 0.35f), bodyLeft + sw, bodyTop + bodyH * 0.36f, bodyW - sw * 2, bodyH * 0.20f, 4f)
                }
                4 -> { // Бомбер: молния и воротник
                    drawLine(CharOutline, Offset(cx, bodyTop), Offset(cx, bodyTop + bodyH), strokeWidth = sw)
                }
                5 -> { // Рубашка: белый воротничок
                    val collar = Path().apply {
                        moveTo(cx - bodyW * 0.24f, bodyTop)
                        lineTo(cx, bodyTop + bodyH * 0.26f)
                        lineTo(cx + bodyW * 0.24f, bodyTop)
                        close()
                    }
                    drawPath(collar, Color.White)
                    drawPath(collar, CharOutline, style = stroke)
                }
            }
        }

        // 6. Шея и ушки
        rr(skin, cx - w * 0.065f, headCy + headR * 0.78f, w * 0.13f, h * 0.08f, w * 0.04f)
        circ(skin, cx - headR * 0.96f, headCy + headR * 0.08f, headR * 0.20f)
        circ(skin, cx + headR * 0.96f, headCy + headR * 0.08f, headR * 0.20f)

        // 7. Голова
        circ(skin, cx, headCy, headR)

        // 8. Румянец
        if (config.blushEnabled) {
            val blushCol = Color(0xFFFF8FA3).copy(alpha = 0.45f)
            drawOval(blushCol, Offset(cx - headR * 0.68f, headCy + headR * 0.14f), Size(headR * 0.34f, headR * 0.18f))
            drawOval(blushCol, Offset(cx + headR * 0.34f, headCy + headR * 0.14f), Size(headR * 0.34f, headR * 0.18f))
        }

        // 9. Глаза
        val eyeY = headCy + headR * 0.04f
        val eyeDx = headR * 0.36f
        val eyeR = headR * 0.125f

        when (config.eyeStyle) {
            0 -> { // Классика
                drawCircle(eyeCol, eyeR, Offset(cx - eyeDx, eyeY))
                drawCircle(eyeCol, eyeR, Offset(cx + eyeDx, eyeY))
                drawCircle(Color.White, eyeR * 0.36f, Offset(cx - eyeDx - eyeR * 0.25f, eyeY - eyeR * 0.28f))
                drawCircle(Color.White, eyeR * 0.36f, Offset(cx + eyeDx - eyeR * 0.25f, eyeY - eyeR * 0.28f))
            }
            1 -> { // Милые с двойным бликом
                drawCircle(eyeCol, eyeR * 1.15f, Offset(cx - eyeDx, eyeY))
                drawCircle(eyeCol, eyeR * 1.15f, Offset(cx + eyeDx, eyeY))
                drawCircle(Color.White, eyeR * 0.42f, Offset(cx - eyeDx - eyeR * 0.25f, eyeY - eyeR * 0.32f))
                drawCircle(Color.White, eyeR * 0.42f, Offset(cx + eyeDx - eyeR * 0.25f, eyeY - eyeR * 0.32f))
                drawCircle(Color.White, eyeR * 0.20f, Offset(cx - eyeDx + eyeR * 0.30f, eyeY + eyeR * 0.30f))
                drawCircle(Color.White, eyeR * 0.20f, Offset(cx + eyeDx + eyeR * 0.30f, eyeY + eyeR * 0.30f))
            }
            2 -> { // Кошачьи / сонные
                drawCircle(eyeCol, eyeR, Offset(cx - eyeDx, eyeY))
                drawCircle(eyeCol, eyeR, Offset(cx + eyeDx, eyeY))
                drawLine(CharOutline, Offset(cx - eyeDx - eyeR * 1.3f, eyeY - eyeR * 0.7f), Offset(cx - eyeDx + eyeR * 1.1f, eyeY - eyeR * 0.5f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(CharOutline, Offset(cx + eyeDx - eyeR * 1.1f, eyeY - eyeR * 0.5f), Offset(cx + eyeDx + eyeR * 1.3f, eyeY - eyeR * 0.7f), strokeWidth = sw, cap = StrokeCap.Round)
            }
            3 -> { // Улыбка ^ ^
                drawArc(CharOutline, 200f, 140f, false, Offset(cx - eyeDx - eyeR, eyeY - eyeR), Size(eyeR * 2, eyeR * 1.8f), style = stroke)
                drawArc(CharOutline, 200f, 140f, false, Offset(cx + eyeDx - eyeR, eyeY - eyeR), Size(eyeR * 2, eyeR * 1.8f), style = stroke)
            }
            4 -> { // Звёздочки
                drawCircle(eyeCol, eyeR * 1.1f, Offset(cx - eyeDx, eyeY))
                drawCircle(eyeCol, eyeR * 1.1f, Offset(cx + eyeDx, eyeY))
                drawCircle(Color(0xFFFFEE99), eyeR * 0.45f, Offset(cx - eyeDx, eyeY))
                drawCircle(Color(0xFFFFEE99), eyeR * 0.45f, Offset(cx + eyeDx, eyeY))
            }
        }

        // 10. Рот
        val mouthY = headCy + headR * 0.34f
        when (config.mouthStyle) {
            0 -> { // Улыбка
                drawArc(CharOutline, 15f, 150f, false, Offset(cx - headR * 0.16f, mouthY - headR * 0.10f), Size(headR * 0.32f, headR * 0.22f), style = stroke)
            }
            1 -> { // Котик :3
                drawArc(CharOutline, 0f, 180f, false, Offset(cx - headR * 0.18f, mouthY - headR * 0.06f), Size(headR * 0.18f, headR * 0.14f), style = stroke)
                drawArc(CharOutline, 0f, 180f, false, Offset(cx, mouthY - headR * 0.06f), Size(headR * 0.18f, headR * 0.14f), style = stroke)
            }
            2 -> { // Удивление
                drawCircle(Color(0xFFD97282), headR * 0.09f, Offset(cx, mouthY + headR * 0.04f))
                drawCircle(CharOutline, headR * 0.09f, Offset(cx, mouthY + headR * 0.04f), style = stroke)
            }
            3 -> { // Хитрый
                drawLine(CharOutline, Offset(cx - headR * 0.12f, mouthY + headR * 0.04f), Offset(cx + headR * 0.14f, mouthY - headR * 0.02f), strokeWidth = sw, cap = StrokeCap.Round)
            }
            4 -> { // Спокойный
                drawLine(CharOutline, Offset(cx - headR * 0.11f, mouthY + headR * 0.02f), Offset(cx + headR * 0.11f, mouthY + headR * 0.02f), strokeWidth = sw, cap = StrokeCap.Round)
            }
        }

        // 11. Чёлка (передний слой волос)
        val bangTop = headCy - headR * 1.06f
        when (config.hairStyle) {
            0 -> { // Короткие
                drawArc(hair, 180f, 180f, true, Offset(cx - headR * 1.04f, bangTop), Size(headR * 2.08f, headR * 1.45f))
                drawArc(CharOutline, 180f, 180f, true, Offset(cx - headR * 1.04f, bangTop), Size(headR * 2.08f, headR * 1.45f), style = stroke)
            }
            6 -> { // Чёлка-шторка
                val leftBang = Path().apply {
                    moveTo(cx, bangTop)
                    quadraticTo(cx - headR * 1.10f, bangTop + headR * 0.15f, cx - headR * 1.05f, headCy + headR * 0.25f)
                    quadraticTo(cx - headR * 0.45f, headCy - headR * 0.10f, cx, headCy - headR * 0.42f)
                    close()
                }
                val rightBang = Path().apply {
                    moveTo(cx, bangTop)
                    quadraticTo(cx + headR * 1.10f, bangTop + headR * 0.15f, cx + headR * 1.05f, headCy + headR * 0.25f)
                    quadraticTo(cx + headR * 0.45f, headCy - headR * 0.10f, cx, headCy - headR * 0.42f)
                    close()
                }
                drawPath(leftBang, hair); drawPath(leftBang, CharOutline, style = stroke)
                drawPath(rightBang, hair); drawPath(rightBang, CharOutline, style = stroke)
            }
            else -> { // Прямая уютная чёлка
                drawArc(hair, 185f, 170f, true, Offset(cx - headR * 1.05f, bangTop), Size(headR * 2.10f, headR * 1.65f))
                drawArc(CharOutline, 185f, 170f, true, Offset(cx - headR * 1.05f, bangTop), Size(headR * 2.10f, headR * 1.65f), style = stroke)
            }
        }

        // 12. Аксессуары
        when (config.accessoryStyle) {
            1 -> { // Круглые очки
                val gr = headR * 0.26f
                drawCircle(Color.White.copy(alpha = 0.25f), gr, Offset(cx - eyeDx, eyeY))
                drawCircle(Color.White.copy(alpha = 0.25f), gr, Offset(cx + eyeDx, eyeY))
                drawCircle(CharOutline, gr, Offset(cx - eyeDx, eyeY), style = stroke)
                drawCircle(CharOutline, gr, Offset(cx + eyeDx, eyeY), style = stroke)
                drawLine(CharOutline, Offset(cx - eyeDx + gr, eyeY), Offset(cx + eyeDx - gr, eyeY), strokeWidth = sw)
            }
            2 -> { // Кошачьи ушки
                val ears = Path().apply {
                    moveTo(cx - headR * 0.72f, headCy - headR * 0.78f)
                    lineTo(cx - headR * 0.85f, headCy - headR * 1.32f)
                    lineTo(cx - headR * 0.28f, headCy - headR * 0.96f)
                    close()
                    moveTo(cx + headR * 0.72f, headCy - headR * 0.78f)
                    lineTo(cx + headR * 0.85f, headCy - headR * 1.32f)
                    lineTo(cx + headR * 0.28f, headCy - headR * 0.96f)
                    close()
                }
                drawPath(ears, Color(0xFF2B2635))
                drawPath(ears, CharOutline, style = stroke)
            }
            3 -> { // Бантик
                val bowY = headCy - headR * 0.95f
                val bowX = cx + headR * 0.42f
                circ(Color(0xFFFF9EB5), bowX - headR * 0.18f, bowY, headR * 0.18f)
                circ(Color(0xFFFF9EB5), bowX + headR * 0.18f, bowY, headR * 0.18f)
                circ(Color(0xFFE06D88), bowX, bowY, headR * 0.11f)
            }
            4 -> { // Берет
                drawOval(Color(0xFFD96B7C), Offset(cx - headR * 0.95f, headCy - headR * 1.28f), Size(headR * 1.90f, headR * 0.62f))
                drawOval(CharOutline, Offset(cx - headR * 0.95f, headCy - headR * 1.28f), Size(headR * 1.90f, headR * 0.62f), style = stroke)
                drawLine(CharOutline, Offset(cx, headCy - headR * 1.28f), Offset(cx + headR * 0.08f, headCy - headR * 1.44f), strokeWidth = sw, cap = StrokeCap.Round)
            }
            5 -> { // Наушники
                drawArc(
                    CharOutline, 185f, 170f, false,
                    Offset(cx - headR * 1.12f, headCy - headR * 1.14f),
                    Size(headR * 2.24f, headR * 2.10f),
                    style = Stroke(width = sw * 1.8f, cap = StrokeCap.Round)
                )
                rr(Color(0xFF8E7CC3), cx - headR * 1.24f, headCy - headR * 0.18f, headR * 0.28f, headR * 0.56f, headR * 0.14f)
                rr(Color(0xFF8E7CC3), cx + headR * 0.96f, headCy - headR * 0.18f, headR * 0.28f, headR * 0.56f, headR * 0.14f)
            }
        }
    }
}
