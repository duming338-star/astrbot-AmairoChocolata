package io.astrbot.android

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.astrbot.android.core.ProcessState
import io.astrbot.android.core.ServiceId
import io.astrbot.android.runtime.ManagerState
import io.astrbot.android.runtime.NetworkSnapshot
import io.astrbot.android.runtime.InternetState
import io.astrbot.android.runtime.ResourceSnapshot
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import android.app.Activity
import android.graphics.BitmapFactory
import android.text.format.Formatter
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

internal enum class ManagerPage(private val labelResource: Int, val icon: Int) {
    HOME(R.string.ui_home, R.drawable.tab_home),
    LINUXQQ(R.string.ui_tab_linuxqq, R.drawable.tab_linuxqq),
    NRM(R.string.ui_tab_nrm, R.drawable.tab_nrm),
    WEBSITES(R.string.websites_title, R.drawable.tab_websites),
    SETTINGS(R.string.ui_settings, R.drawable.tab_settings),
;
    val label: String get() = AppText.get(labelResource)
}

internal val LocalAppDark = staticCompositionLocalOf { false }
internal val LocalAccentGradient = staticCompositionLocalOf { AccentColor.VIOLET.gradient }
internal val LocalManagerBackgroundVisible = staticCompositionLocalOf { false }

internal data class CardDecorationRender(
    val image: ImageBitmap,
    val size: Float,
    val x: Float,
    val y: Float,
    val rotation: Float,
)

internal data class CardBackgroundRender(
    val image: ImageBitmap,
    val opacity: Float,
)

internal data class ManagerCardStyle(
    val backgrounds: Map<StickerScope, CardBackgroundRender> = emptyMap(),
    val surfaceOpacities: Map<StickerScope, Float> = emptyMap(),
    val stickerSets: Map<StickerScope, List<CardDecorationRender>> = emptyMap(),
    val stickerOpacities: Map<StickerScope, Float> = emptyMap(),
)
internal val LocalManagerCardStyle = staticCompositionLocalOf { ManagerCardStyle() }
internal val LocalPageScope = staticCompositionLocalOf { StickerScope.SETTINGS }
internal val LocalTaskbarOpacity = staticCompositionLocalOf { 1f }

private data class AccentPalette(
    val primary: Color, val onPrimary: Color, val primaryContainer: Color, val onPrimaryContainer: Color,
    val secondary: Color, val onSecondary: Color, val secondaryContainer: Color, val onSecondaryContainer: Color,
)

private fun customAccentPalette(seed: Color, dark: Boolean): AccentPalette {
    val hsv = colorToHsv(seed)
    val hue = hsv[0]
    val saturation = hsv[1].coerceIn(0.15f, 1f)
    return if (dark) {
        val primary = hsvColor(hue, saturation * 0.85f, 0.92f)
        val secondaryHue = hue + 32f
        val secondary = hsvColor(secondaryHue, (saturation * 0.7f).coerceIn(0.25f, 0.8f), 0.86f)
        AccentPalette(
            primary = primary, onPrimary = contrastOnColor(primary),
            primaryContainer = hsvColor(hue, saturation * 0.8f, 0.34f),
            onPrimaryContainer = hsvColor(hue, saturation * 0.3f, 0.92f),
            secondary = secondary, onSecondary = contrastOnColor(secondary),
            secondaryContainer = hsvColor(secondaryHue, saturation * 0.65f, 0.30f),
            onSecondaryContainer = hsvColor(secondaryHue, saturation * 0.25f, 0.92f),
        )
    } else {
        val primary = hsvColor(hue, (saturation * 0.95f).coerceIn(0.4f, 1f), 0.72f)
        val secondaryHue = hue + 32f
        val secondary = hsvColor(secondaryHue, (saturation * 0.8f).coerceIn(0.3f, 0.95f), 0.68f)
        AccentPalette(
            primary = primary, onPrimary = contrastOnColor(primary),
            primaryContainer = hsvColor(hue, (saturation * 0.45f).coerceIn(0.15f, 0.6f), 0.95f),
            onPrimaryContainer = hsvColor(hue, (saturation * 0.75f).coerceIn(0.35f, 1f), 0.25f),
            secondary = secondary, onSecondary = contrastOnColor(secondary),
            secondaryContainer = hsvColor(secondaryHue, (saturation * 0.4f).coerceIn(0.15f, 0.6f), 0.93f),
            onSecondaryContainer = hsvColor(secondaryHue, (saturation * 0.7f).coerceIn(0.35f, 1f), 0.24f),
        )
    }
}

private fun customAccentGradient(seed: Color): List<Color> {
    val hsv = colorToHsv(seed)
    val hue = hsv[0]
    val saturation = hsv[1].coerceIn(0.35f, 1f)
    return listOf(
        hsvColor(hue, saturation, 0.45f),
        hsvColor(hue + 32f, saturation * 0.85f, 0.40f),
        hsvColor(hue + 110f, saturation * 0.75f, 0.42f),
    )
}

private fun accentPalette(accent: AccentColor, dark: Boolean): AccentPalette = when (accent) {
    AccentColor.VIOLET -> if (dark) AccentPalette(
        Color(0xFFB9B4FF), Color(0xFF241E7A), Color(0xFF332B7A), Color(0xFFE5E2FF),
        Color(0xFF67E8D5), Color(0xFF003B36), Color(0xFF104B46), Color(0xFFB9FFF5),
    ) else AccentPalette(
        Color(0xFF4F46E5), Color.White, Color(0xFFE7E3FF), Color(0xFF2B218C),
        Color(0xFF0D9488), Color.White, Color(0xFFCCFBF1), Color(0xFF0F5C55),
    )
    AccentColor.OCEAN -> if (dark) AccentPalette(
        Color(0xFF93C5FD), Color(0xFF0B2A5B), Color(0xFF1E3A8A), Color(0xFFDBEAFE),
        Color(0xFF67E8F9), Color(0xFF00363D), Color(0xFF164E63), Color(0xFFCFFAFE),
    ) else AccentPalette(
        Color(0xFF2563EB), Color.White, Color(0xFFDBEAFE), Color(0xFF1E3A8A),
        Color(0xFF0891B2), Color.White, Color(0xFFCFFAFE), Color(0xFF164E63),
    )
    AccentColor.SAKURA -> if (dark) AccentPalette(
        Color(0xFFFF9BC8), Color(0xFF5B0B35), Color(0xFF7A1746), Color(0xFFFFD7E8),
        Color(0xFFFDA4AF), Color(0xFF4C0519), Color(0xFF7F1D1D), Color(0xFFFFE4E6),
    ) else AccentPalette(
        Color(0xFFDB2777), Color.White, Color(0xFFFCE7F3), Color(0xFF831843),
        Color(0xFFE11D48), Color.White, Color(0xFFFFE4E6), Color(0xFF881337),
    )
    AccentColor.MINT -> if (dark) AccentPalette(
        Color(0xFF6EE7B7), Color(0xFF003B2A), Color(0xFF065F46), Color(0xFFD1FAE5),
        Color(0xFF5EEAD4), Color(0xFF003B36), Color(0xFF104B46), Color(0xFFB9FFF5),
    ) else AccentPalette(
        Color(0xFF059669), Color.White, Color(0xFFD1FAE5), Color(0xFF064E3B),
        Color(0xFF0D9488), Color.White, Color(0xFFCCFBF1), Color(0xFF0F5C55),
    )
    AccentColor.AMBER -> if (dark) AccentPalette(
        Color(0xFFFBBF24), Color(0xFF4A2C00), Color(0xFF78350F), Color(0xFFFEF3C7),
        Color(0xFFFDBA74), Color(0xFF4A1D00), Color(0xFF7C2D12), Color(0xFFFFEDD5),
    ) else AccentPalette(
        Color(0xFFD97706), Color.White, Color(0xFFFEF3C7), Color(0xFF78350F),
        Color(0xFFDC2626), Color.White, Color(0xFFFEE2E2), Color(0xFF7F1D1D),
    )
}

@Composable internal fun ManagerTheme(content: @Composable () -> Unit) {
    val personalization by PersonalizationStore.state.collectAsState()
    val context = LocalContext.current
    val background = remember(personalization.backgroundVersion, personalization.backgroundFile) {
        personalization.backgroundFile?.let { BackgroundImageStore.load(it) }
            ?: runCatching { BitmapFactory.decodeResource(context.resources, R.drawable.default_background) }.getOrNull()
    }
    val cardBackgrounds = remember(personalization.cardBackgrounds) {
        personalization.cardBackgrounds.mapNotNull { (scope, spec) ->
            val image = when {
                spec.custom != null -> CardBackgroundStore.load(spec.custom)?.asImageBitmap()
                spec.art != null -> runCatching {
                    BitmapFactory.decodeResource(context.resources, spec.art.drawableRes)
                }.getOrNull()?.asImageBitmap()
                else -> null
            }
            image?.let { scope to CardBackgroundRender(it, spec.opacity) }
        }.toMap()
    }
    val stickerSets = remember(personalization.stickerSets) {
        personalization.stickerSets.mapValues { (_, specs) ->
            specs.mapNotNull { spec ->
                runCatching { BitmapFactory.decodeResource(context.resources, spec.art.drawableRes) }
                    .getOrNull()?.let { bitmap ->
                        CardDecorationRender(bitmap.asImageBitmap(), spec.size, spec.x, spec.y, spec.rotation)
                    }
            }
        }
    }
    val cardStyle = ManagerCardStyle(backgrounds = cardBackgrounds,
        surfaceOpacities = personalization.cardBackgrounds.mapValues { it.value.surfaceOpacity },
        stickerSets = stickerSets, stickerOpacities = personalization.stickerOpacities)
    val dark = when (personalization.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !dark
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !dark
        }
    }
    val baseColors = if (dark) darkColorScheme(
        primary = Color(0xFFB9B4FF), onPrimary = Color(0xFF241E7A),
        primaryContainer = Color(0xFF332B7A), onPrimaryContainer = Color(0xFFE5E2FF),
        secondary = Color(0xFF67E8D5), onSecondary = Color(0xFF003B36),
        secondaryContainer = Color(0xFF104B46), onSecondaryContainer = Color(0xFFB9FFF5),
        tertiary = Color(0xFFFF8AC6), onTertiary = Color(0xFF63003A),
        tertiaryContainer = Color(0xFF6B1248), onTertiaryContainer = Color(0xFFFFD7E8),
        background = Color(0xFF0B0A13), surface = Color(0xFF0B0A13),
        onSurface = Color(0xFFECEAFA), onSurfaceVariant = Color(0xFFA8A3C0),
        surfaceContainer = Color(0xFF1D1A2B), surfaceContainerLow = Color(0xFF151320),
        surfaceContainerHigh = Color(0xFF27233A), outline = Color(0xFF3B3652),
        outlineVariant = Color(0xFF2A2740), error = Color(0xFFFF8E8E), onError = Color(0xFF5B1010),
        errorContainer = Color(0xFF641D1D), onErrorContainer = Color(0xFFFFDAD6),
        inverseSurface = Color(0xFFECEAFA), inverseOnSurface = Color(0xFF2B2840), inversePrimary = Color(0xFF4F46E5),
    ) else lightColorScheme(
        primary = Color(0xFF4F46E5), onPrimary = Color.White,
        primaryContainer = Color(0xFFE7E3FF), onPrimaryContainer = Color(0xFF2B218C),
        secondary = Color(0xFF0D9488), onSecondary = Color.White,
        secondaryContainer = Color(0xFFCCFBF1), onSecondaryContainer = Color(0xFF0F5C55),
        tertiary = Color(0xFFDB2777), onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFCE7F3), onTertiaryContainer = Color(0xFF7A1746),
        background = Color(0xFFF7F5FC), surface = Color(0xFFF7F5FC),
        onSurface = Color(0xFF171529), onSurfaceVariant = Color(0xFF6B6682),
        surfaceContainer = Color(0xFFEDE9F8), surfaceContainerLow = Color.White,
        surfaceContainerHigh = Color(0xFFE4DFF4), outline = Color(0xFFD6D0E8),
        outlineVariant = Color(0xFFE8E3F3), error = Color(0xFFDC2626), onError = Color.White,
        errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF7F1D1D),
        inverseSurface = Color(0xFF2B2840), inverseOnSurface = Color(0xFFF3F0FA), inversePrimary = Color(0xFFC3C0FF),
    )
    val typography = Typography(
        headlineSmall = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold),
        titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 27.sp, fontWeight = FontWeight.SemiBold),
        titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
        titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium),
        bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 23.sp),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
        bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 19.sp),
        labelLarge = TextStyle(fontSize = 13.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium),
        labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
        labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 16.sp),
    )
    val customAccentSeed = personalization.customAccent?.let { Color(it) }
    val palette = if (customAccentSeed != null) customAccentPalette(customAccentSeed, dark)
        else accentPalette(personalization.accent, dark)
    val accentGradient = if (customAccentSeed != null) customAccentGradient(customAccentSeed)
        else personalization.accent.gradient
    val themedColors = baseColors.copy(
        primary = palette.primary, onPrimary = palette.onPrimary,
        primaryContainer = palette.primaryContainer, onPrimaryContainer = palette.onPrimaryContainer,
        secondary = palette.secondary, onSecondary = palette.onSecondary,
        secondaryContainer = palette.secondaryContainer, onSecondaryContainer = palette.onSecondaryContainer,
        tertiary = palette.secondary, onTertiary = palette.onSecondary,
        tertiaryContainer = palette.secondaryContainer, onTertiaryContainer = palette.onSecondaryContainer,
    )
    val colors = if (background != null) themedColors.copy(background = Color.Transparent) else themedColors
    CompositionLocalProvider(LocalAppDark provides dark, LocalAccentGradient provides accentGradient,
        LocalManagerBackgroundVisible provides (background != null), LocalManagerCardStyle provides cardStyle,
        LocalTaskbarOpacity provides personalization.taskbarOpacity) {
        MaterialTheme(colorScheme = colors, typography = typography,
            shapes = Shapes(small = RoundedCornerShape(14.dp), medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(28.dp))) {
            Box(Modifier.fillMaxSize()) {
                if (background != null) {
                    Image(bitmap = background.asImageBitmap(), contentDescription = null,
                        modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Box(Modifier.fillMaxSize().background(
                        if (dark) Color.Black.copy(alpha = personalization.dim) else Color.White.copy(alpha = personalization.dim)))
                }
                content()
            }
        }
    }
}

/** A root Surface that lets the personalized background show through while keeping content colors correct. */
@Composable internal fun ManagerRootSurface(modifier: Modifier = Modifier.fillMaxSize(), content: @Composable () -> Unit) {
    Surface(modifier = modifier,
        color = if (LocalManagerBackgroundVisible.current) Color.Transparent else MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground) {
        content()
    }
}

@Composable internal fun ManagerCard(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    border: BorderStroke? = null,
    tonalElevation: Dp = 0.dp,
    stickerScope: StickerScope? = null,
    content: @Composable () -> Unit,
) {
    val style = LocalManagerCardStyle.current
    val pageScope = LocalPageScope.current
    val background = style.backgrounds[pageScope]
    val surfaceOpacity = style.surfaceOpacities[pageScope] ?: 1f
    val surfaceColor = if (background == null) color.copy(alpha = color.alpha * surfaceOpacity) else color
    Box(modifier.clip(shape).background(surfaceColor)) {
        background?.let { cardBackground ->
            Image(bitmap = cardBackground.image, contentDescription = null, modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop, alpha = cardBackground.opacity)
            Box(Modifier.matchParentSize().background(color.copy(alpha = 0.38f)))
        }
        CardStickers(stickerScope)
        Surface(modifier = Modifier.fillMaxWidth(), shape = shape, color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface, border = border, tonalElevation = tonalElevation) {
            content()
        }
    }
}

@Composable internal fun BoxScope.CardStickers(scope: StickerScope?) {
    if (scope == null) return
    val style = LocalManagerCardStyle.current
    val decorations = style.stickerSets[scope].orEmpty()
    if (decorations.isEmpty()) return
    Canvas(Modifier.matchParentSize()) {
        decorations.forEach { decoration ->
            val side = size.width * decoration.size
            val left = size.width * decoration.x
            val top = size.height * decoration.y
            rotate(degrees = decoration.rotation, pivot = Offset(left + side / 2, top + side / 2)) {
                drawImage(
                    image = decoration.image,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(decoration.image.width, decoration.image.height),
                    dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                    dstSize = IntSize(side.roundToInt(), side.roundToInt()),
                    alpha = style.stickerOpacities[scope] ?: 0.9f,
                    filterQuality = FilterQuality.High,
                )
            }
        }
    }
}

@Composable internal fun ManagerHeader(page: ManagerPage, state: ManagerState, title: String? = null, onBack: (() -> Unit)? = null,
    onNotRainMeow: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = if (onBack == null) 20.dp else 8.dp, vertical = if (onBack == null) 14.dp else 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (onBack != null) Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), AppText.get(R.string.ui_go_back), Modifier.size(20.dp)) }
            }
            if (page == ManagerPage.HOME && title == null) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(
                    Brush.linearGradient(LocalAccentGradient.current)),
                    contentAlignment = Alignment.Center) {
                    ManagerAppLogo(Modifier.size(34.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("AstrBot", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.headlineSmall)
                    Text(AppText.get(R.string.ui_manager), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (onNotRainMeow != null) {
                    Surface(Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onNotRainMeow),
                        color = MaterialTheme.colorScheme.primaryContainer) {
                        Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(6.dp).background(MaterialTheme.colorScheme.secondary, CircleShape))
                            Text(AppText.get(R.string.snow_name), style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1)
                        }
                    }
                }
            } else {
                Text(title ?: if (page == ManagerPage.HOME) "AstrBot" else page.label, Modifier.weight(1f), maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = if (title == null) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge)
                if (page == ManagerPage.HOME && title == null) Text(AppText.get(R.string.ui_manager),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (state.busy) {
            Text(if (state.executing) state.phase else AppText.get(R.string.ui_preparing_runtime_tasks), Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp).height(3.dp).clip(RoundedCornerShape(2.dp)))
        }
    }
}

@Composable internal fun ManagerBottomBar(page: ManagerPage, onSelect: (ManagerPage) -> Unit) {
    val taskbarOpacity = LocalTaskbarOpacity.current
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Surface(shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = taskbarOpacity),
            tonalElevation = if (taskbarOpacity >= 0.999f) 2.dp else 0.dp,
            shadowElevation = 10.dp, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Row(Modifier.fillMaxWidth().padding(6.dp).selectableGroup()) {
                ManagerPage.entries.forEach { destination ->
                    val active = page == destination
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).selectable(active, role = Role.Tab, onClick = { onSelect(destination) })
                        .background(if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Image(painterResource(destination.icon), null, Modifier.size(27.dp).clip(CircleShape),
                            contentScale = ContentScale.Crop, alpha = if (active) 1f else 0.78f)
                        Text(destination.label, Modifier.clearAndSetSemantics { contentDescription = AppText.get(R.string.ui_page, destination.label) },
                            style = MaterialTheme.typography.labelSmall, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable internal fun ManagerGlyph(icon: Int, color: Color = MaterialTheme.colorScheme.primary) {
    Box(Modifier.size(36.dp).background(color.copy(alpha = 0.12f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), null, Modifier.size(19.dp), tint = color)
    }
}

@Composable internal fun ManagerAppLogo(modifier: Modifier = Modifier.size(32.dp)) {
    val personalization by PersonalizationStore.state.collectAsState()
    val customIcon = remember(personalization.customIconFile, personalization.customIconVersion) {
        personalization.customIconFile?.let { CustomIconStore.load(it) }
    }
    if (customIcon != null) {
        Image(bitmap = customIcon.asImageBitmap(), contentDescription = AppText.get(R.string.ui_app_icon),
            modifier = modifier.clip(MaterialTheme.shapes.small), contentScale = ContentScale.Crop)
    } else {
        Image(painterResource(R.drawable.app_logo), AppText.get(R.string.ui_app_icon),
            modifier.clip(MaterialTheme.shapes.small), contentScale = ContentScale.Crop)
    }
}

@Composable internal fun ManagerServiceLogo(id: ServiceId) {
    val color = if (id == ServiceId.ASTRBOT) Color(0xFF2F86BD) else Color(0xFF9270D7)
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.08f)),
        contentAlignment = Alignment.Center) {
        Image(painterResource(if (id == ServiceId.ASTRBOT) R.drawable.logo_astrbot else R.drawable.logo_napcat),
            contentDescription = AppText.get(R.string.ui_logo, id.label), contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().padding(if (id == ServiceId.ASTRBOT) 2.dp else 1.dp))
    }
}

@Composable internal fun ManagerNotice(title: String, text: String, error: Boolean = false, onClick: () -> Unit) {
    val color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Surface(Modifier.fillMaxWidth().clickable(onClick = onClick), shape = MaterialTheme.shapes.medium, color = color.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.18f))) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(painterResource(R.drawable.ic_info), null, Modifier.size(17.dp), tint = color)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelMedium, color = color)
                Text(text, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = color)
            }
            Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(14.dp), tint = color)
        }
    }
}

@Composable internal fun ManagerSection(title: String, padded: Boolean = true, stickerScope: StickerScope? = null,
    content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, Modifier.padding(start = 4.dp, top = 4.dp), style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        ManagerCard(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 1.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), stickerScope = stickerScope) {
            Column(if (padded) Modifier.padding(16.dp) else Modifier,
                verticalArrangement = Arrangement.spacedBy(if (padded) 10.dp else 0.dp), content = content)
        }
    }
}

@Composable internal fun ManagerSettingsRow(title: String, icon: Int, subtitle: String? = null, value: String? = null,
    enabled: Boolean = true, divider: Boolean = true, onClick: () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ManagerGlyph(icon, if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.bodyMedium,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            value?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (divider) HorizontalDivider(Modifier.padding(start = 60.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable internal fun ManagerProcessBadge(process: ProcessState) {
    val color = when (process) {
        ProcessState.RUNNING -> if (LocalAppDark.current) Color(0xFF73D6AE) else Color(0xFF159B71)
        ProcessState.CRASHED -> MaterialTheme.colorScheme.error
        ProcessState.STARTING, ProcessState.STOPPING -> Color(0xFFC68B27)
        ProcessState.STOPPED -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = RoundedCornerShape(6.dp), color = color.copy(alpha = 0.09f)) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.size(5.dp).background(color, RoundedCornerShape(5.dp)))
            Text(when (process) {
                ProcessState.STOPPED -> AppText.get(R.string.ui_stopped); ProcessState.STARTING -> AppText.get(R.string.ui_starting); ProcessState.RUNNING -> AppText.get(R.string.ui_running)
                ProcessState.STOPPING -> AppText.get(R.string.ui_stopping); ProcessState.CRASHED -> AppText.get(R.string.ui_crashed)
            }, style = MaterialTheme.typography.labelSmall, color = color)
        }
    }
}

@Composable internal fun ManagerOverview(state: ManagerState, network: NetworkSnapshot, onCommand: (String) -> Unit) {
    val running = if (state.services.getValue(ServiceId.ASTRBOT).ready) 1 else 0
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp))) {
        Image(painterResource(R.drawable.overview_chocolate_logo), contentDescription = null,
            modifier = Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        Box(Modifier.matchParentSize().background(Color.White.copy(alpha = 0.18f)))
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(AppText.get(R.string.ui_service_overview), style = MaterialTheme.typography.titleMedium, color = Color.Black)
                    Text(if (running == 1) AppText.get(R.string.ui_astrbot_service_running) else AppText.get(R.string.ui_start_astrbot_on_this_phone),
                        style = MaterialTheme.typography.bodySmall, color = Color.Black.copy(alpha = 0.72f))
                }
                ManagerRunningCount(running)
            }
            Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.50f)) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(6.dp).background(if (network.state == InternetState.VALIDATED) Color(0xFF7CF7C1) else Color(0xFFFFD166), CircleShape))
                    Text(network.title, Modifier.semantics { contentDescription = AppText.get(R.string.ui_system_network_status) },
                        style = MaterialTheme.typography.labelSmall, color = Color.Black)
                }
            }
            if (network.state != InternetState.VALIDATED) Text(network.detail, style = MaterialTheme.typography.bodySmall,
                color = Color.Black.copy(alpha = 0.72f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val font = MaterialTheme.typography.labelMedium.fontSize
                val labelWidth = with(LocalDensity.current) { font.toDp() * 4 }
                val column = maxWidth < labelWidth * 3 + 16.dp
                val stackedIcons = !column && maxWidth < (labelWidth + 18.dp) * 3 + 16.dp
                val commands = listOf(Triple("start", AppText.get(R.string.ui_start), R.drawable.ic_play), Triple("stop", AppText.get(R.string.ui_stop), R.drawable.ic_stop),
                    Triple("restart", AppText.get(R.string.ui_restart), R.drawable.ic_restart))
                if (column) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    commands.forEach { (operation, label, icon) ->
                        ManagerOverviewCommand(operation, label, icon, state, false, Modifier.fillMaxWidth(), onCommand)
                    }
                } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    commands.forEach { (operation, label, icon) ->
                        ManagerOverviewCommand(operation, label, icon, state, stackedIcons, Modifier.weight(1f), onCommand)
                    }
                }
            }
        }
    }
}

@Composable internal fun ManagerRunningCount(running: Int, compact: Boolean = false) {
    Row(Modifier.padding(start = 12.dp).semantics(mergeDescendants = true) {
        contentDescription = AppText.get(R.string.ui_running_services_1, running)
    }, verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("$running", style = MaterialTheme.typography.headlineSmall.copy(
            fontSize = if (compact) 28.sp else 34.sp, lineHeight = if (compact) 32.sp else 38.sp), color = Color.Black)
        Text("/ 1", Modifier.padding(bottom = 3.dp), style = MaterialTheme.typography.bodySmall,
            color = Color.Black.copy(alpha = 0.65f))
    }
}

@Composable internal fun ManagerResources(snapshot: ResourceSnapshot, compact: Boolean = false) {
    val context = LocalContext.current
    var details by remember { mutableStateOf(false) }
    fun size(bytes: Long?) = bytes?.let { Formatter.formatShortFileSize(context, it) } ?: "—"
    val memory = snapshot.memory
    val amount = memory.totalKiB ?: memory.partialKiB
    ManagerCard(Modifier.fillMaxWidth().clickable { details = true }, shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(if (compact) 12.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(AppText.get(R.string.ui_app_memory), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(size(amount?.let { it * 1024 }), style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(AppText.get(R.string.ui_device_ram), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(size(snapshot.physicalMemoryBytes), style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(AppText.get(R.string.ui_app_share), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(snapshot.memoryPercent?.let { String.format(AppText.locale, "%.1f%%", it) } ?: "—",
                        style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge)
                }
            }
            val usage = snapshot.memoryPercent?.coerceIn(0.0, 100.0) ?: 0.0
            LinearProgressIndicator(progress = { (usage / 100.0).toFloat() }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                color = MaterialTheme.colorScheme.secondary, trackColor = MaterialTheme.colorScheme.surfaceContainer)
            val status = when {
                snapshot.checkedAtMillis == null -> AppText.get(R.string.ui_reading_resource_usage)
                memory.complete -> AppText.get(R.string.ui_measured_processes, memory.measured)
                memory.partialKiB != null -> AppText.get(R.string.ui_partial_processes, memory.measured, memory.observed)
                else -> AppText.get(R.string.ui_memory_usage_unavailable)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(status, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                snapshot.checkedAtMillis?.takeIf { !compact }?.let {
                    Text(DateFormat.getTimeInstance(DateFormat.SHORT, AppText.locale).format(Date(it)), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(painterResource(R.drawable.ic_info), AppText.get(R.string.ui_about_resource_usage), Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (details) AlertDialog(onDismissRequest = { details = false }, title = { Text(AppText.get(R.string.ui_about_resource_usage)) }, text = {
        Text(AppText.get(R.string.ui_app_memory_is_the_total_pss_of_the_manager))
    }, confirmButton = { TextButton(onClick = { details = false }) { Text(AppText.get(R.string.ui_ok)) } })
}

@Composable internal fun ManagerOverviewCommand(operation: String, label: String, icon: Int, state: ManagerState,
    stackedIcons: Boolean, modifier: Modifier, onCommand: (String) -> Unit) {
    val enabled = if (operation == "stop") state.canStop(ServiceId.ASTRBOT)
        else (state.componentsReady || operation == "start" && BuildConfig.BUNDLED_RUNTIME) && !state.busy
    Button(onClick = { onCommand(operation) }, modifier.heightIn(min = 46.dp), enabled = enabled,
        shape = RoundedCornerShape(22.dp), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (operation == "start") Color.White else Color.White.copy(alpha = .55f),
            contentColor = if (operation == "start") LocalAccentGradient.current.first() else Color.Black,
            disabledContainerColor = Color.Black.copy(alpha = .06f), disabledContentColor = Color.Black.copy(alpha = .35f))) {
        if (stackedIcons) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(painterResource(icon), null, Modifier.size(16.dp))
            Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium)
        } else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(painterResource(icon), null, Modifier.size(14.dp))
            Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium, overflow = TextOverflow.Ellipsis)
        }
    }
}
