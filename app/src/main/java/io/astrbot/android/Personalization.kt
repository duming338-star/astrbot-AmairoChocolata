package io.astrbot.android

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

enum class ThemeMode(val labelRes: Int) {
    SYSTEM(R.string.personalization_theme_system),
    LIGHT(R.string.personalization_theme_light),
    DARK(R.string.personalization_theme_dark),
}

enum class AccentColor(val labelRes: Int, val gradient: List<Color>) {
    VIOLET(R.string.personalization_accent_violet, listOf(Color(0xFF4338CA), Color(0xFF6D28D9), Color(0xFF0891B2))),
    OCEAN(R.string.personalization_accent_ocean, listOf(Color(0xFF1D4ED8), Color(0xFF0369A1), Color(0xFF0E7490))),
    SAKURA(R.string.personalization_accent_sakura, listOf(Color(0xFFBE185D), Color(0xFFC026D3), Color(0xFF7C3AED))),
    MINT(R.string.personalization_accent_mint, listOf(Color(0xFF047857), Color(0xFF0D9488), Color(0xFF0369A1))),
    AMBER(R.string.personalization_accent_amber, listOf(Color(0xFFB45309), Color(0xFFC2410C), Color(0xFF9F1239))),
}

enum class CardArtwork(val key: String, val labelRes: Int, val drawableRes: Int) {
    Q4("4", R.string.card_art_4, R.drawable.q_art_4),
    Q5("5", R.string.card_art_5, R.drawable.q_art_5),
    Q6("6", R.string.card_art_6, R.drawable.q_art_6),
    Q7("7", R.string.card_art_7, R.drawable.q_art_7),
    Q8("8", R.string.card_art_8, R.drawable.q_art_8),
    Q9("9", R.string.card_art_9, R.drawable.q_art_9),
    ;

    companion object {
        fun fromKey(key: String?): CardArtwork? = entries.firstOrNull { it.key == key }
    }
}

data class CardDecorationSpec(
    val art: CardArtwork,
    val size: Float = 0.32f,
    val x: Float = 0.62f,
    val y: Float = 0.06f,
    val rotation: Float = 0f,
)

enum class StickerScope(val key: String, val labelRes: Int) {
    HOME_ASTRBOT("home_astrbot", R.string.personalization_sticker_scope_home),
    LINUXQQ("linuxqq", R.string.personalization_sticker_scope_linuxqq),
    NRM("nrm", R.string.personalization_sticker_scope_nrm),
    WEBSITES("websites", R.string.personalization_sticker_scope_websites),
    SETTINGS("settings", R.string.personalization_sticker_scope_settings),
}

data class CardBackgroundSpec(
    val art: CardArtwork? = null,
    val custom: String? = null,
    val version: Long = 0L,
    val opacity: Float = 0.55f,
    val surfaceOpacity: Float = 0.35f,
)

internal fun cardBackgroundFileName(scope: StickerScope): String =
    if (scope == StickerScope.HOME_ASTRBOT) "card_background.png" else "card_background_${scope.key}.png"

private fun encodeCardDecorations(decorations: List<CardDecorationSpec>): String =
    decorations.joinToString(";") { "${it.art.key}:${it.size}:${it.x}:${it.y}:${it.rotation}" }

private fun decodeCardDecorations(raw: String?): List<CardDecorationSpec>? {
    if (raw == null) return null
    if (raw.isBlank()) return emptyList()
    return raw.split(';').mapNotNull { part ->
        val fields = part.split(':')
        if (fields.size != 4 && fields.size != 5) return@mapNotNull null
        val art = CardArtwork.fromKey(fields[0]) ?: return@mapNotNull null
        val size = fields[1].toFloatOrNull()?.coerceIn(0.05f, 1f) ?: return@mapNotNull null
        val x = fields[2].toFloatOrNull()?.coerceIn(-0.5f, 1.5f) ?: return@mapNotNull null
        val y = fields[3].toFloatOrNull()?.coerceIn(-0.5f, 1.5f) ?: return@mapNotNull null
        val rotation = fields.getOrNull(4)?.toFloatOrNull()?.coerceIn(0f, 360f) ?: 0f
        CardDecorationSpec(art, size, x, y, rotation)
    }.distinctBy { it.art }
}

enum class AppIconVariant(val alias: String, val labelRes: Int, val previewRes: Int) {
    PHOTO1("IconPhoto1", R.string.personalization_icon_photo1, R.drawable.icon_photo1_bg),
    PHOTO2("IconPhoto2", R.string.personalization_icon_photo2, R.drawable.icon_photo2_bg),
    PHOTO3("IconPhoto3", R.string.personalization_icon_photo3, R.drawable.icon_photo3_bg),
    BRAND("IconBrand", R.string.personalization_icon_brand, R.drawable.icon_brand_option),
    ;

    companion object {
        val DEFAULT = PHOTO3
    }
}

data class PersonalizationState(
    val icon: AppIconVariant = AppIconVariant.DEFAULT,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accent: AccentColor = AccentColor.VIOLET,
    val customAccent: Int? = null,
    val cardBackgrounds: Map<StickerScope, CardBackgroundSpec> = emptyMap(),
    val stickerSets: Map<StickerScope, List<CardDecorationSpec>> = emptyMap(),
    val stickerOpacities: Map<StickerScope, Float> = emptyMap(),
    val taskbarOpacity: Float = 0.30f,
    val stickerScope: StickerScope = StickerScope.HOME_ASTRBOT,
    val customIconFile: String? = null,
    val customIconVersion: Long = 0L,
    val backgroundFile: String? = null,
    val dim: Float = 0.55f,
    val backgroundVersion: Long = 0L,
)

object PersonalizationStore {
    private const val PREFS = "personalization"
    private const val KEY_ICON = "icon"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_ACCENT = "accent"
    private const val KEY_CUSTOM_ACCENT = "custom_accent"
    private const val KEY_CARD_BACKGROUND_ART = "card_background_art"
    private const val KEY_CARD_BACKGROUND_VERSION = "card_background_version"
    private const val KEY_CARD_BACKGROUND_OPACITY = "card_background_opacity"
    private const val KEY_CARD_DECORATION = "card_decoration"
    private const val KEY_CARD_DECORATIONS = "card_decorations"
    private const val KEY_CARD_DECORATION_OPACITY = "card_decoration_opacity"
    private const val KEY_CARD_SURFACE_OPACITY = "card_surface_opacity"
    private const val KEY_STICKER_SCOPE = "sticker_scope"
    private const val KEY_TASKBAR_OPACITY = "taskbar_opacity"
    private const val KEY_CUSTOM_ICON_VERSION = "custom_icon_version"
    private const val KEY_BACKGROUND_VERSION = "background_version"
    private const val KEY_DIM = "dim"
    private const val BACKGROUND_DIR = "personalization"
    private const val BACKGROUND_FILE = "background.jpg"
    private const val CUSTOM_ICON_FILE = "custom_icon.png"

    val state = MutableStateFlow(PersonalizationState())

    fun load(context: Context) {
        val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val icon = preferences.getString(KEY_ICON, null)?.let { name -> AppIconVariant.entries.firstOrNull { it.name == name } }
            ?: AppIconVariant.DEFAULT
        val theme = preferences.getString(KEY_THEME_MODE, null)?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
            ?: ThemeMode.SYSTEM
        val accent = preferences.getString(KEY_ACCENT, null)?.let { name -> AccentColor.entries.firstOrNull { it.name == name } }
            ?: AccentColor.VIOLET
        val customAccent = if (preferences.contains(KEY_CUSTOM_ACCENT)) preferences.getInt(KEY_CUSTOM_ACCENT, 0) else null
        val cardBackgrounds = StickerScope.entries.associateWith { scope ->
            val art = CardArtwork.fromKey(preferences.getString(cardBackgroundArtKey(scope), null))
            val file = File(File(context.filesDir, BACKGROUND_DIR), cardBackgroundFileName(scope))
            val custom = file.takeIf { it.isFile }?.absolutePath
            val version = preferences.getLong(cardBackgroundVersionKey(scope),
                custom?.let { File(it).lastModified() } ?: 0L)
            val opacity = preferences.getFloat(cardBackgroundOpacityKey(scope), 0.55f).coerceIn(0f, 1f)
            val surfaceOpacity = preferences.getFloat(cardSurfaceOpacityKey(scope), 0.35f).coerceIn(0f, 1f)
            CardBackgroundSpec(art = art, custom = custom, version = version, opacity = opacity,
                surfaceOpacity = surfaceOpacity)
        }
        val legacyDecoration = CardArtwork.fromKey(preferences.getString(KEY_CARD_DECORATION, null))
        val stickerSets = StickerScope.entries.associateWith { scope ->
            val stored = decodeCardDecorations(preferences.getString(stickerKey(scope), null))
            if (scope == StickerScope.HOME_ASTRBOT) {
                stored ?: legacyDecoration?.let { listOf(CardDecorationSpec(it)) } ?: emptyList()
            } else {
                stored ?: emptyList()
            }
        }
        val stickerScope = preferences.getString(KEY_STICKER_SCOPE, null)
            ?.let { key -> StickerScope.entries.firstOrNull { it.key == key } }
            ?: StickerScope.HOME_ASTRBOT
        val stickerOpacities = StickerScope.entries.associateWith { scope ->
            preferences.getFloat(stickerOpacityKey(scope), 0.9f).coerceIn(0f, 1f)
        }
        val taskbarOpacity = preferences.getFloat(KEY_TASKBAR_OPACITY, 0.30f).coerceIn(0f, 1f)
        val customIcon = File(File(context.filesDir, BACKGROUND_DIR), CUSTOM_ICON_FILE).takeIf { it.isFile }?.absolutePath
        val customVersion = preferences.getLong(KEY_CUSTOM_ICON_VERSION,
            customIcon?.let { File(it).lastModified() } ?: 0L)
        val file = File(File(context.filesDir, BACKGROUND_DIR), BACKGROUND_FILE)
        val background = file.takeIf { it.isFile }?.absolutePath
        val version = preferences.getLong(KEY_BACKGROUND_VERSION, background?.let { file.lastModified() } ?: 0L)
        val dim = preferences.getFloat(KEY_DIM, 0.55f).coerceIn(0f, 0.9f)
        state.value = PersonalizationState(icon = icon, themeMode = theme, accent = accent, customAccent = customAccent,
            cardBackgrounds = cardBackgrounds,
            stickerSets = stickerSets, stickerOpacities = stickerOpacities,
            taskbarOpacity = taskbarOpacity, stickerScope = stickerScope,
            customIconFile = customIcon, customIconVersion = customVersion,
            backgroundFile = background, dim = dim, backgroundVersion = version)
    }

    fun setIcon(context: Context, variant: AppIconVariant) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_ICON, variant.name).apply()
        state.update { it.copy(icon = variant) }
    }

    fun setThemeMode(context: Context, mode: ThemeMode) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_THEME_MODE, mode.name).apply()
        state.update { it.copy(themeMode = mode) }
    }

    fun setAccent(context: Context, accent: AccentColor) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_ACCENT, accent.name).remove(KEY_CUSTOM_ACCENT).apply()
        state.update { it.copy(accent = accent, customAccent = null) }
    }

    fun setCustomAccent(context: Context, color: Color?) {
        val editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (color == null) editor.remove(KEY_CUSTOM_ACCENT) else editor.putInt(KEY_CUSTOM_ACCENT, color.toArgb())
        editor.apply()
        state.update { it.copy(customAccent = color?.toArgb()) }
    }

    private fun cardBackgroundArtKey(scope: StickerScope): String =
        if (scope == StickerScope.HOME_ASTRBOT) KEY_CARD_BACKGROUND_ART
        else "${KEY_CARD_BACKGROUND_ART}_${scope.key}"

    private fun cardBackgroundVersionKey(scope: StickerScope): String =
        if (scope == StickerScope.HOME_ASTRBOT) KEY_CARD_BACKGROUND_VERSION
        else "${KEY_CARD_BACKGROUND_VERSION}_${scope.key}"

    private fun cardBackgroundOpacityKey(scope: StickerScope): String =
        if (scope == StickerScope.HOME_ASTRBOT) KEY_CARD_BACKGROUND_OPACITY
        else "${KEY_CARD_BACKGROUND_OPACITY}_${scope.key}"

    private fun cardSurfaceOpacityKey(scope: StickerScope): String =
        if (scope == StickerScope.HOME_ASTRBOT) KEY_CARD_SURFACE_OPACITY
        else "${KEY_CARD_SURFACE_OPACITY}_${scope.key}"

    private fun stickerOpacityKey(scope: StickerScope): String =
        if (scope == StickerScope.HOME_ASTRBOT) KEY_CARD_DECORATION_OPACITY
        else "${KEY_CARD_DECORATION_OPACITY}_${scope.key}"

    private fun updateCardBackground(scope: StickerScope,
        transform: (CardBackgroundSpec) -> CardBackgroundSpec) {
        state.update { current ->
            val existing = current.cardBackgrounds[scope] ?: CardBackgroundSpec()
            current.copy(cardBackgrounds = current.cardBackgrounds + (scope to transform(existing)))
        }
    }

    fun setCardBackgroundArt(context: Context, scope: StickerScope, art: CardArtwork?) {
        File(File(context.filesDir, BACKGROUND_DIR), cardBackgroundFileName(scope)).delete()
        val editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        val artKey = cardBackgroundArtKey(scope)
        if (art == null) editor.remove(artKey) else editor.putString(artKey, art.key)
        editor.remove(cardBackgroundVersionKey(scope)).apply()
        updateCardBackground(scope) { it.copy(art = art, custom = null,
            version = System.currentTimeMillis()) }
    }

    fun setCardBackgroundCustom(context: Context, scope: StickerScope, file: File) {
        val version = System.currentTimeMillis()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .remove(cardBackgroundArtKey(scope)).putLong(cardBackgroundVersionKey(scope), version).apply()
        updateCardBackground(scope) { it.copy(art = null, custom = file.absolutePath, version = version) }
    }

    fun clearCardBackground(context: Context, scope: StickerScope) {
        File(File(context.filesDir, BACKGROUND_DIR), cardBackgroundFileName(scope)).delete()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .remove(cardBackgroundArtKey(scope)).remove(cardBackgroundVersionKey(scope)).apply()
        updateCardBackground(scope) { it.copy(art = null, custom = null,
            version = System.currentTimeMillis()) }
    }

    fun setCardBackgroundOpacity(context: Context, scope: StickerScope, value: Float) {
        val opacity = value.coerceIn(0f, 1f)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putFloat(cardBackgroundOpacityKey(scope), opacity).apply()
        updateCardBackground(scope) { it.copy(opacity = opacity) }
    }

    private fun stickerKey(scope: StickerScope): String =
        if (scope == StickerScope.HOME_ASTRBOT) KEY_CARD_DECORATIONS else "card_decorations_${scope.key}"

    fun setStickerSet(context: Context, scope: StickerScope, decorations: List<CardDecorationSpec>) {
        val editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        val key = stickerKey(scope)
        if (decorations.isEmpty()) editor.remove(key)
        else editor.putString(key, encodeCardDecorations(decorations))
        if (scope == StickerScope.HOME_ASTRBOT) editor.remove(KEY_CARD_DECORATION)
        editor.apply()
        state.update { it.copy(stickerSets = it.stickerSets + (scope to decorations)) }
    }

    fun setStickerScope(context: Context, scope: StickerScope) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_STICKER_SCOPE, scope.key).apply()
        state.update { it.copy(stickerScope = scope) }
    }

    fun setCardSurfaceOpacity(context: Context, scope: StickerScope, value: Float) {
        val opacity = value.coerceIn(0f, 1f)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putFloat(cardSurfaceOpacityKey(scope), opacity).apply()
        updateCardBackground(scope) { it.copy(surfaceOpacity = opacity) }
    }

    fun setCardDecorationOpacity(context: Context, scope: StickerScope, value: Float) {
        val opacity = value.coerceIn(0f, 1f)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putFloat(stickerOpacityKey(scope), opacity).apply()
        state.update { it.copy(stickerOpacities = it.stickerOpacities + (scope to opacity)) }
    }

    fun setTaskbarOpacity(context: Context, value: Float) {
        val opacity = value.coerceIn(0f, 1f)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putFloat(KEY_TASKBAR_OPACITY, opacity).apply()
        state.update { it.copy(taskbarOpacity = opacity) }
    }

    fun setDim(context: Context, value: Float) {
        val dim = value.coerceIn(0f, 0.9f)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putFloat(KEY_DIM, dim).apply()
        state.update { it.copy(dim = dim) }
    }

    fun setCustomIconFile(context: Context, file: File) {
        val version = System.currentTimeMillis()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(KEY_CUSTOM_ICON_VERSION, version).apply()
        state.update { it.copy(customIconFile = file.absolutePath, customIconVersion = version) }
    }

    fun clearCustomIcon(context: Context) {
        File(File(context.filesDir, BACKGROUND_DIR), CUSTOM_ICON_FILE).delete()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_CUSTOM_ICON_VERSION).apply()
        state.update { it.copy(customIconFile = null, customIconVersion = System.currentTimeMillis()) }
    }

    fun setBackgroundFile(context: Context, file: File) {
        val version = System.currentTimeMillis()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(KEY_BACKGROUND_VERSION, version).apply()
        state.update { it.copy(backgroundFile = file.absolutePath, backgroundVersion = version) }
    }

    fun clearBackground(context: Context) {
        File(File(context.filesDir, BACKGROUND_DIR), BACKGROUND_FILE).delete()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_BACKGROUND_VERSION).apply()
        state.update { it.copy(backgroundFile = null, backgroundVersion = System.currentTimeMillis()) }
    }
}

object IconManager {
    /** Android can only switch between manifest-defined activity aliases; these four are prebuilt. */
    fun apply(context: Context, variant: AppIconVariant, persist: Boolean = true): Boolean = runCatching {
        val packages = context.packageManager
        val components = components(context)
        packages.setComponentEnabledSetting(
            components.getValue(variant),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
        AppIconVariant.entries.filter { it != variant }.forEach { other ->
            packages.setComponentEnabledSetting(
                components.getValue(other),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
        if (persist) PersonalizationStore.setIcon(context, variant)
    }.isSuccess

    /** Repairs the manifest alias states after an update or a partial system reset. */
    fun ensure(context: Context, variant: AppIconVariant) {
        runCatching { if (!matches(context, variant)) apply(context, variant) }
    }

    private fun components(context: Context): Map<AppIconVariant, ComponentName> {
        // The APK owns components under its applicationId, while the generated alias
        // class names use the Kotlin namespace.
        val owner = context.packageName
        val classPackage = MainActivity::class.java.name.substringBeforeLast('.')
        return AppIconVariant.entries.associateWith { ComponentName(owner, "$classPackage.${it.alias}") }
    }

    private fun matches(context: Context, variant: AppIconVariant): Boolean {
        val packages = context.packageManager
        return AppIconVariant.entries.all { candidate ->
            val state = packages.getComponentEnabledSetting(components(context).getValue(candidate))
            val enabled = when (state) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> false
                else -> candidate == AppIconVariant.DEFAULT
            }
            enabled == (candidate == variant)
        }
    }
}

object CustomIconStore {
    private const val MAX_SOURCE = 2048

    fun load(context: Context): Bitmap? = load(File(File(context.filesDir, "personalization"), "custom_icon.png").absolutePath)

    fun load(path: String): Bitmap? = runCatching {
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        })
    }.getOrNull()

    suspend fun decodeSource(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SOURCE) sample *= 2
            var bitmap = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                })
            } ?: return@runCatching null
            val orientation = runCatching {
                resolver.openInputStream(uri)?.use {
                    ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                } ?: ExifInterface.ORIENTATION_NORMAL
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            val degrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
            if (degrees != 0) {
                val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height,
                    Matrix().apply { postRotate(degrees.toFloat()) }, true)
                if (rotated !== bitmap) bitmap.recycle()
                bitmap = rotated
            }
            val largest = max(bitmap.width, bitmap.height)
            if (largest > MAX_SOURCE) {
                val ratio = MAX_SOURCE.toFloat() / largest
                val scaled = Bitmap.createScaledBitmap(bitmap, (bitmap.width * ratio).toInt().coerceAtLeast(1),
                    (bitmap.height * ratio).toInt().coerceAtLeast(1), true)
                if (scaled !== bitmap) bitmap.recycle()
                bitmap = scaled
            }
            bitmap
        }.getOrNull()
    }

    fun save(context: Context, bitmap: Bitmap): Boolean = runCatching {
        if (bitmap.width <= 0 || bitmap.height <= 0) return@runCatching false
        val directory = File(context.filesDir, "personalization").apply { mkdirs() }
        val target = File(directory, "custom_icon.png")
        val temporary = File(directory, "custom_icon.tmp")
        val wrote = FileOutputStream(temporary).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (!wrote) {
            temporary.delete()
            return@runCatching false
        }
        if (!temporary.renameTo(target)) {
            temporary.copyTo(target, overwrite = true)
            temporary.delete()
        }
        PersonalizationStore.setCustomIconFile(context, target)
        true
    }.getOrDefault(false)

    fun clear(context: Context) {
        PersonalizationStore.clearCustomIcon(context)
        CustomIconShortcut.removeDynamic(context)
    }
}

object CustomIconShortcut {
    private const val SHORTCUT_ID = "nrm_custom_icon"

    /** Adds a long-press shortcut and asks the launcher to pin it when supported. */
    fun publishAndPin(context: Context, bitmap: Bitmap): Boolean = runCatching {
        val shortcut = build(context, bitmap)
        runCatching { ShortcutManagerCompat.setDynamicShortcuts(context, listOf(shortcut)) }
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return@runCatching false
        ShortcutManagerCompat.requestPinShortcut(context, build(context, bitmap), null)
    }.getOrDefault(false)

    fun removeDynamic(context: Context) {
        runCatching { ShortcutManagerCompat.removeDynamicShortcuts(context, listOf(SHORTCUT_ID)) }
    }

    private fun build(context: Context, bitmap: Bitmap): ShortcutInfoCompat {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_LAUNCHER)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return ShortcutInfoCompat.Builder(context, SHORTCUT_ID)
            .setShortLabel(AppText.get(R.string.app_name))
            .setLongLabel(AppText.get(R.string.app_name))
            .setIcon(IconCompat.createWithBitmap(bitmap))
            .setIntent(intent)
            .setLongLived(true)
            .build()
    }
}

object CardBackgroundStore {
    private const val MAX_DIMENSION = 1280

    fun load(path: String): Bitmap? = runCatching {
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        })
    }.getOrNull()

    suspend fun import(context: Context, uri: Uri, scope: StickerScope): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching false
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_DIMENSION) sample *= 2
            var bitmap = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                })
            } ?: return@runCatching false
            val orientation = runCatching {
                resolver.openInputStream(uri)?.use {
                    ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                } ?: ExifInterface.ORIENTATION_NORMAL
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            val degrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
            if (degrees != 0) {
                val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height,
                    Matrix().apply { postRotate(degrees.toFloat()) }, true)
                if (rotated !== bitmap) bitmap.recycle()
                bitmap = rotated
            }
            val largest = max(bitmap.width, bitmap.height)
            if (largest > MAX_DIMENSION) {
                val ratio = MAX_DIMENSION.toFloat() / largest
                val scaled = Bitmap.createScaledBitmap(bitmap, (bitmap.width * ratio).toInt().coerceAtLeast(1),
                    (bitmap.height * ratio).toInt().coerceAtLeast(1), true)
                if (scaled !== bitmap) bitmap.recycle()
                bitmap = scaled
            }
            val directory = File(context.filesDir, "personalization").apply { mkdirs() }
            val target = File(directory, cardBackgroundFileName(scope))
            val temporary = File(directory, "card_background_${scope.key}.tmp")
            val wrote = FileOutputStream(temporary).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            if (!wrote) {
                temporary.delete()
                return@runCatching false
            }
            if (!temporary.renameTo(target)) {
                temporary.copyTo(target, overwrite = true)
                temporary.delete()
            }
            PersonalizationStore.setCardBackgroundCustom(context, scope, target)
            true
        }.getOrDefault(false)
    }
}

object BackgroundImageStore {
    private const val MAX_DIMENSION = 1920

    fun load(path: String): Bitmap? = runCatching {
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        })
    }.getOrNull()

    suspend fun import(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching false
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_DIMENSION) sample *= 2
            var bitmap = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                })
            } ?: return@runCatching false
            val orientation = runCatching {
                resolver.openInputStream(uri)?.use {
                    ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                } ?: ExifInterface.ORIENTATION_NORMAL
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            val degrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
            if (degrees != 0) {
                val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height,
                    Matrix().apply { postRotate(degrees.toFloat()) }, true)
                if (rotated !== bitmap) bitmap.recycle()
                bitmap = rotated
            }
            val largest = max(bitmap.width, bitmap.height)
            if (largest > MAX_DIMENSION) {
                val ratio = MAX_DIMENSION.toFloat() / largest
                val scaled = Bitmap.createScaledBitmap(bitmap, (bitmap.width * ratio).toInt().coerceAtLeast(1),
                    (bitmap.height * ratio).toInt().coerceAtLeast(1), true)
                if (scaled !== bitmap) bitmap.recycle()
                bitmap = scaled
            }
            val directory = File(context.filesDir, "personalization").apply { mkdirs() }
            val target = File(directory, "background.jpg")
            val temporary = File(directory, "background.tmp")
            val wrote = FileOutputStream(temporary).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            bitmap.recycle()
            if (!wrote) {
                temporary.delete()
                return@runCatching false
            }
            if (!temporary.renameTo(target)) {
                temporary.copyTo(target, overwrite = true)
                temporary.delete()
            }
            PersonalizationStore.setBackgroundFile(context, target)
            true
        }.getOrDefault(false)
    }
}
