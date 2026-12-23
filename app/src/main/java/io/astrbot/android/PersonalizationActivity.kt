package io.astrbot.android

import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

class PersonalizationActivity : LocalizedActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { ManagerTheme { CompositionLocalProvider(LocalPageScope provides StickerScope.SETTINGS) { PersonalizationScreen() } } }
    }

    @Composable private fun PersonalizationScreen() {
        val context = LocalContext.current
        val state by PersonalizationStore.state.collectAsStateWithLifecycle()
        val scope = rememberCoroutineScope()
        val customIcon = remember(state.customIconFile, state.customIconVersion) {
            state.customIconFile?.let { CustomIconStore.load(it) }
        }
        val currentBackground = state.cardBackgrounds[state.stickerScope] ?: CardBackgroundSpec()
        val customCardBackground = remember(currentBackground.custom, currentBackground.version) {
            currentBackground.custom?.let { CardBackgroundStore.load(it) }
        }
        var importing by remember { mutableStateOf(false) }
        var iconImporting by remember { mutableStateOf(false) }
        var cardImporting by remember { mutableStateOf(false) }
        var cropSource by remember { mutableStateOf<Bitmap?>(null) }
        var customIconReady by remember { mutableStateOf(false) }
        var showAccentPicker by remember { mutableStateOf(false) }
        var showCardBackgroundPicker by remember { mutableStateOf(false) }
        var showDecorationEditor by remember { mutableStateOf(false) }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                importing = true
                scope.launch {
                    val imported = BackgroundImageStore.import(context, uri)
                    importing = false
                    Toast.makeText(context, AppText.get(if (imported) R.string.personalization_background_applied
                        else R.string.personalization_background_failed), Toast.LENGTH_SHORT).show()
                }
            }
        }
        val iconPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                iconImporting = true
                scope.launch {
                    val bitmap = CustomIconStore.decodeSource(context, uri)
                    iconImporting = false
                    if (bitmap != null) cropSource = bitmap else Toast.makeText(context,
                        AppText.get(R.string.personalization_custom_icon_decode_failed), Toast.LENGTH_SHORT).show()
                }
            }
        }
        val cardBackgroundPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                cardImporting = true
                scope.launch {
                    val imported = CardBackgroundStore.import(context, uri, state.stickerScope)
                    cardImporting = false
                    Toast.makeText(context, AppText.get(if (imported) R.string.personalization_card_uploaded
                        else R.string.personalization_card_upload_failed), Toast.LENGTH_SHORT).show()
                }
            }
        }
        BackHandler { finish() }
        Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = { PersonalizationTopBar() }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
                .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ManagerSection(AppText.get(R.string.personalization_appearance_section)) {
                    Text(AppText.get(R.string.personalization_appearance_hint), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(AppText.get(R.string.personalization_theme_mode), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(selected = state.themeMode == mode, onClick = {
                                PersonalizationStore.setThemeMode(context, mode)
                            }, label = { Text(AppText.get(mode.labelRes), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.weight(1f))
                        }
                    }
                    Text(AppText.get(R.string.personalization_accent), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val accentOptions: List<AccentColor?> = listOf<AccentColor?>(null) + AccentColor.entries
                    accentOptions.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { accent ->
                                if (accent == null) {
                                    CustomAccentOption(state.customAccent != null, state.customAccent,
                                        Modifier.weight(1f)) { showAccentPicker = true }
                                } else {
                                    AccentOption(accent, state.customAccent == null && state.accent == accent,
                                        Modifier.weight(1f)) {
                                        PersonalizationStore.setAccent(context, accent)
                                    }
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                ManagerSection(AppText.get(R.string.personalization_icon_section)) {
                    Text(AppText.get(R.string.personalization_icon_hint), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    AppIconVariant.entries.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { variant ->
                                IconOption(variant, state.icon == variant, Modifier.weight(1f)) {
                                    val applied = IconManager.apply(context, variant)
                                    Toast.makeText(context, AppText.get(if (applied) R.string.personalization_icon_applied
                                        else R.string.personalization_icon_failed), Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                }
                ManagerSection(AppText.get(R.string.personalization_custom_icon_section)) {
                    Text(AppText.get(R.string.personalization_custom_icon_hint), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(Modifier.size(64.dp), shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                            if (customIcon != null) {
                                Image(bitmap = customIcon.asImageBitmap(),
                                    contentDescription = AppText.get(R.string.personalization_custom_icon_current),
                                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)),
                                    contentScale = ContentScale.Crop)
                            } else {
                                Image(painterResource(R.drawable.app_logo),
                                    contentDescription = AppText.get(R.string.personalization_custom_icon_none),
                                    modifier = Modifier.fillMaxSize().padding(10.dp), contentScale = ContentScale.Fit)
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(AppText.get(if (customIcon != null) R.string.personalization_custom_icon_current
                                else R.string.personalization_custom_icon_none), style = MaterialTheme.typography.bodyMedium)
                            Text(AppText.get(R.string.personalization_custom_icon_shortcut_hint),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ManagerActionButton(AppText.get(R.string.personalization_custom_icon_choose), {
                            iconPicker.launch("image/*")
                        }, Modifier.weight(1f), enabled = !iconImporting)
                        if (customIcon != null) ManagerActionButton(
                            AppText.get(R.string.personalization_custom_icon_pin_short), {
                                pinCustomIcon(context, customIcon)
                            }, Modifier.weight(1f), ActionTone.ACCENT, enabled = !iconImporting)
                    }
                    if (customIcon != null) ManagerActionButton(AppText.get(R.string.personalization_custom_icon_clear), {
                        CustomIconStore.clear(context)
                        Toast.makeText(context, AppText.get(R.string.personalization_custom_icon_cleared),
                            Toast.LENGTH_SHORT).show()
                    }, Modifier.fillMaxWidth(), ActionTone.NEUTRAL, enabled = !iconImporting)
                    if (iconImporting) LinearProgressIndicator(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)))
                }
                ManagerSection(AppText.get(R.string.personalization_card_section)) {
                    Text(AppText.get(R.string.personalization_card_hint), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val currentStickers = state.stickerSets[state.stickerScope].orEmpty()
                    val currentStickerOpacity = state.stickerOpacities[state.stickerScope] ?: 0.9f
                    val hasCardBackground = currentBackground.custom != null || currentBackground.art != null
                    Text(AppText.get(R.string.personalization_sticker_scope_title), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StickerScope.entries.forEach { scope ->
                            FilterChip(selected = state.stickerScope == scope,
                                onClick = { PersonalizationStore.setStickerScope(context, scope) },
                                label = { Text(AppText.get(scope.labelRes)) })
                        }
                    }
                    Text(AppText.get(R.string.personalization_sticker_scope_hint), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val backgroundLabel = when {
                        customCardBackground != null -> AppText.get(R.string.personalization_card_custom)
                        currentBackground.art != null -> AppText.get(currentBackground.art.labelRes)
                        else -> AppText.get(R.string.personalization_card_none)
                    }
                    val decorationLabel = if (currentStickers.isEmpty()) AppText.get(R.string.personalization_card_none)
                        else AppText.get(R.string.personalization_card_decor_summary, currentStickers.size)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(72.dp).clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)) {
                            if (customCardBackground != null) {
                                Image(bitmap = customCardBackground.asImageBitmap(), contentDescription = null,
                                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                                    alpha = currentBackground.opacity)
                            } else {
                                currentBackground.art?.let { art ->
                                    Image(painterResource(art.drawableRes), contentDescription = null,
                                        modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                                        alpha = currentBackground.opacity)
                                }
                            }
                            if (customCardBackground != null || currentBackground.art != null) {
                                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.38f)))
                            }
                            currentStickers.forEach { decoration ->
                                Image(painterResource(decoration.art.drawableRes), contentDescription = null,
                                    modifier = Modifier.offset(x = 72.dp * decoration.x, y = 72.dp * decoration.y)
                                        .size(72.dp * decoration.size)
                                        .graphicsLayer { rotationZ = decoration.rotation },
                                    contentScale = ContentScale.Crop, alpha = currentStickerOpacity)
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(AppText.get(R.string.personalization_card_background) + ": " + backgroundLabel,
                                style = MaterialTheme.typography.bodySmall)
                            Text(AppText.get(R.string.personalization_card_decor) + ": " + decorationLabel,
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ManagerActionButton(AppText.get(R.string.personalization_card_choose_art), {
                            showCardBackgroundPicker = true
                        }, Modifier.weight(1f), enabled = !cardImporting)
                        ManagerActionButton(AppText.get(R.string.personalization_card_upload), {
                            cardBackgroundPicker.launch("image/*")
                        }, Modifier.weight(1f), enabled = !cardImporting)
                    }
                    if (hasCardBackground) {
                        ManagerActionButton(AppText.get(R.string.personalization_card_clear), {
                            PersonalizationStore.clearCardBackground(context, state.stickerScope)
                        }, Modifier.fillMaxWidth(), ActionTone.NEUTRAL, enabled = !cardImporting)
                        Text(AppText.get(R.string.personalization_card_background_opacity), style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Slider(value = currentBackground.opacity,
                            onValueChange = { PersonalizationStore.setCardBackgroundOpacity(context, state.stickerScope, it) }, valueRange = 0f..1f)
                        Text(AppText.get(R.string.personalization_card_percent, (currentBackground.opacity * 100).roundToInt()),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text(AppText.get(R.string.personalization_card_surface_opacity), style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Slider(value = currentBackground.surfaceOpacity,
                            onValueChange = { PersonalizationStore.setCardSurfaceOpacity(context, state.stickerScope, it) }, valueRange = 0f..1f)
                        Text(AppText.get(R.string.personalization_card_percent, (currentBackground.surfaceOpacity * 100).roundToInt()),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(AppText.get(R.string.personalization_card_decor), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(decorationLabel, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ManagerActionButton(AppText.get(R.string.personalization_card_decor_editor_title), {
                        showDecorationEditor = true
                    }, Modifier.fillMaxWidth(), ActionTone.NEUTRAL, enabled = !cardImporting)
                    Text(AppText.get(R.string.personalization_card_decor_opacity), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(value = currentStickerOpacity,
                        onValueChange = { PersonalizationStore.setCardDecorationOpacity(context, state.stickerScope, it) }, valueRange = 0f..1f)
                    Text(AppText.get(R.string.personalization_card_percent, (currentStickerOpacity * 100).roundToInt()),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (cardImporting) LinearProgressIndicator(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)))
                }
                ManagerSection(AppText.get(R.string.personalization_taskbar_section)) {
                    Text(AppText.get(R.string.personalization_taskbar_hint), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(AppText.get(R.string.personalization_taskbar_opacity), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(value = state.taskbarOpacity, onValueChange = {
                        PersonalizationStore.setTaskbarOpacity(context, it)
                    }, valueRange = 0f..1f)
                    Text(AppText.get(R.string.personalization_card_percent, (state.taskbarOpacity * 100).roundToInt()),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                ManagerSection(AppText.get(R.string.personalization_background_section)) {
                    Text(AppText.get(R.string.personalization_background_hint), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(AppText.get(if (state.backgroundFile != null) R.string.personalization_background_current
                        else R.string.personalization_background_default), style = MaterialTheme.typography.bodyMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ManagerActionButton(AppText.get(R.string.personalization_choose), { picker.launch("image/*") },
                            Modifier.weight(1f), enabled = !importing)
                        if (state.backgroundFile != null) ManagerActionButton(AppText.get(R.string.personalization_clear), {
                            PersonalizationStore.clearBackground(context)
                        }, Modifier.weight(1f), ActionTone.NEUTRAL, enabled = !importing)
                    }
                    if (importing) LinearProgressIndicator(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)))
                    Text(AppText.get(R.string.personalization_scrim), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(value = state.dim, onValueChange = { PersonalizationStore.setDim(context, it) }, valueRange = 0f..0.9f)
                    Text(AppText.get(R.string.personalization_scrim_value, (state.dim * 100).roundToInt()),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(AppText.get(R.string.personalization_scrim_hint), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (showCardBackgroundPicker) {
            CardArtPickerDialog(
                title = AppText.get(R.string.personalization_card_art_title),
                selected = currentBackground.art,
                allowNone = true,
                onDismiss = { showCardBackgroundPicker = false },
                onSelect = { art ->
                    PersonalizationStore.setCardBackgroundArt(context, state.stickerScope, art)
                    showCardBackgroundPicker = false
                },
            )
        }
        if (showDecorationEditor) {
            QArtDecorationEditorDialog(
                initial = state.stickerSets[state.stickerScope].orEmpty(),
                onDismiss = { showDecorationEditor = false },
                onApply = { decorations ->
                    PersonalizationStore.setStickerSet(context, state.stickerScope, decorations)
                    showDecorationEditor = false
                },
            )
        }
        if (showAccentPicker) {
            AccentColorPickerDialog(
                initialColor = state.customAccent?.let { Color(it) } ?: state.accent.gradient.last(),
                onDismiss = { showAccentPicker = false },
                onApply = { color ->
                    PersonalizationStore.setCustomAccent(context, color)
                    showAccentPicker = false
                },
            )
        }
        cropSource?.let { source ->
            CustomIconCropDialog(source, onDismiss = { cropSource = null }, onApply = { result ->
                cropSource = null
                iconImporting = true
                scope.launch {
                    val saved = withContext(Dispatchers.IO) { CustomIconStore.save(context, result) }
                    iconImporting = false
                    if (saved) {
                        customIconReady = true
                    } else {
                        Toast.makeText(context, AppText.get(R.string.personalization_custom_icon_save_failed),
                            Toast.LENGTH_SHORT).show()
                    }
                }
            })
        }
        if (customIconReady) {
            AlertDialog(
                onDismissRequest = { customIconReady = false },
                title = { Text(AppText.get(R.string.personalization_custom_icon_saved)) },
                text = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (customIcon != null) Image(bitmap = customIcon.asImageBitmap(),
                            contentDescription = AppText.get(R.string.personalization_custom_icon_current),
                            modifier = Modifier.size(72.dp).clip(RoundedCornerShape(18.dp)),
                            contentScale = ContentScale.Crop)
                        Text(AppText.get(R.string.personalization_custom_icon_saved_hint))
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        customIconReady = false
                        pinCustomIcon(context, customIcon)
                    }) { Text(AppText.get(R.string.personalization_custom_icon_pin)) }
                },
                dismissButton = {
                    TextButton(onClick = { customIconReady = false }) {
                        Text(AppText.get(R.string.personalization_custom_icon_later))
                    }
                },
            )
        }
    }

    @Composable private fun PersonalizationTopBar() {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                IconButton(onClick = { finish() }) {
                    Icon(painterResource(R.drawable.ic_back), AppText.get(R.string.ui_back), Modifier.size(20.dp))
                }
            }
            Text(AppText.get(R.string.personalization_title), style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable private fun CustomAccentOption(selected: Boolean, customColor: Int?, modifier: Modifier = Modifier,
    onClick: () -> Unit) {
    Surface(modifier.height(62.dp).clickable(onClick = onClick), shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Box(Modifier.size(24.dp).clip(CircleShape).background(
                if (customColor != null) Brush.linearGradient(listOf(Color(customColor), Color(customColor)))
                else Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red))
            ))
            Text(AppText.get(R.string.personalization_accent_custom), style = MaterialTheme.typography.bodySmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
        }
    }
}

@Composable private fun AccentOption(accent: AccentColor, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(modifier.height(62.dp).clickable(onClick = onClick), shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Box(Modifier.size(24.dp).background(Brush.linearGradient(accent.gradient), CircleShape))
            Text(AppText.get(accent.labelRes), style = MaterialTheme.typography.bodySmall, maxLines = 1,
                overflow = TextOverflow.Ellipsis, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
        }
    }
}

private fun pinCustomIcon(context: Context, bitmap: Bitmap?) {
    val icon = bitmap ?: CustomIconStore.load(context)
    if (icon == null) {
        Toast.makeText(context, AppText.get(R.string.personalization_custom_icon_decode_failed), Toast.LENGTH_SHORT).show()
        return
    }
    val requested = CustomIconShortcut.publishAndPin(context, icon)
    Toast.makeText(context, AppText.get(if (requested) R.string.personalization_custom_icon_pin_success
        else R.string.personalization_custom_icon_pin_unavailable), Toast.LENGTH_LONG).show()
}

@Composable private fun IconOption(variant: AppIconVariant, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(modifier.height(136.dp).clickable(onClick = onClick), shape = RoundedCornerShape(22.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.fillMaxSize().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Image(painterResource(variant.previewRes), contentDescription = AppText.get(variant.labelRes),
                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)), contentScale = ContentScale.Crop)
            Text(AppText.get(variant.labelRes), style = MaterialTheme.typography.bodySmall, maxLines = 1,
                overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            if (selected) Text(AppText.get(R.string.personalization_current), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
    }
}
