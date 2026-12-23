package io.astrbot.android

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import io.astrbot.android.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun copyCredentialValue(context: Context, value: String) {
    val clip = ClipData.newPlainText("NotRainMeow", value)
    clip.description.extras = android.os.PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
    Toast.makeText(context, AppText.get(R.string.snow_credentials_copied), Toast.LENGTH_SHORT).show()
}

private enum class SnowPage(val title: Int) {
    HOME(R.string.snow_name), GUIDE(R.string.snow_guide), CREDENTIALS(R.string.snow_credentials),
    OUTPUT(R.string.snow_output), ABOUT(R.string.snow_about)
}

class SnowLumaActivity : LocalizedActivity() {
    private val repository by lazy { SnowLumaRepository(this) }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        disableActivityTransitions()
        setContent { ManagerTheme { CompositionLocalProvider(LocalPageScope provides StickerScope.NRM) { SnowLumaScreen() } } }
    }
    override fun onStart() { super.onStart(); refresh() }
    private fun refresh() { lifecycleScope.launch { withContext(Dispatchers.IO) { repository.refresh() } } }
    private fun external(url: String) { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    private fun desktop() {
        startActivity(Intent(this, DesktopActivity::class.java).putExtra(DesktopActivity.EXTRA_OPEN_QQ, true)
            .addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION))
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
    private fun installQq() {
        startActivity(Intent(this, DesktopActivity::class.java).putExtra(DesktopActivity.EXTRA_INSTALL_QQ, true)
            .addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION))
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
    private fun terminal() { startActivity(Intent(this, TerminalActivity::class.java)) }
    private fun copy(command: String) {
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("NotRainMeow", command))
        Toast.makeText(this, AppText.get(R.string.snow_copied), Toast.LENGTH_SHORT).show()
    }
    private fun copyCredential(value: String) {
        val clip = ClipData.newPlainText("NotRainMeow", value)
        clip.description.extras = android.os.PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
        getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
        Toast.makeText(this, AppText.get(R.string.snow_credentials_copied), Toast.LENGTH_SHORT).show()
    }

    @Composable private fun SnowLumaScreen() {
        val state by SnowLumaStore.state.collectAsStateWithLifecycle()
        val manager by RuntimeStore.state.collectAsStateWithLifecycle()
        val qq by DesktopStore.state.collectAsStateWithLifecycle()
        val output by SnowLumaStore.output.collectAsStateWithLifecycle()
        val initialCredentials by SnowLumaStore.initialCredentials.collectAsStateWithLifecycle()
        var page by rememberSaveable { mutableStateOf(SnowPage.HOME) }
        val credentials = initialCredentials.takeIf { state.active }
        var guideCompleted by rememberSaveable { mutableStateOf(repository.guideCompleted()) }
        var savedStep by rememberSaveable { mutableIntStateOf(0) }
        var editDirectory by remember { mutableStateOf(false) }
        var confirmInstall by remember { mutableStateOf(false) }
        var directory by remember { mutableStateOf(repository.directory()) }
        var directoryError by remember { mutableStateOf<String?>(null) }
        var errorDetail by remember { mutableStateOf<String?>(null) }

        fun back() { if (page == SnowPage.HOME) finish() else page = SnowPage.HOME }
        fun command(action: String) { RuntimeService.command(this, "snowluma-$action") }
        val steps = listOf(R.string.snow_step_environment, R.string.snow_step_package, R.string.snow_step_profile, R.string.snow_step_astrbot)
        val step = savedStep.coerceIn(steps.indices)
        BackHandler { back() }
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = { NrmHeader(page, state) },
            bottomBar = {
                ManagerBottomBar(ManagerPage.NRM) { destination ->
                    if (destination != ManagerPage.NRM) openManagerTab(this@SnowLumaActivity, destination)
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).padding(horizontal = 16.dp)) {
                when (page) {
                    SnowPage.HOME -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        val installEnabled = manager.environmentInstalled && !manager.busy && !state.installing
                        HeroCard(
                            state, manager, qq,
                            onInstall = { confirmInstall = true },
                            onStart = { command("start") },
                            onStop = { command("stop") },
                            onOpen = { openDashboard() },
                        )
                        if (state.installing) InstallProgressCard(output) else RuntimeCard(
                            state, manager, installEnabled,
                            onUpdate = { confirmInstall = true },
                            onCheck = { refresh() },
                            onEditDirectory = { directory = state.directory; directoryError = null; editDirectory = true },
                        )
                        state.error?.let { message ->
                            ManagerNotice(AppText.get(R.string.snow_runtime), message, true) { errorDetail = message }
                        }
                        Text(AppText.get(R.string.snow_quick_actions), Modifier.padding(start = 4.dp, top = 2.dp),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        QuickActions(
                            onDesktop = { desktop() }, onTerminal = { terminal() },
                            onCredentials = { page = SnowPage.CREDENTIALS }, onOutput = { page = SnowPage.OUTPUT },
                            onGuide = { page = SnowPage.GUIDE }, onAbout = { page = SnowPage.ABOUT },
                        )
                        ManagerSection(AppText.get(R.string.snow_status_title)) {
                            StatusRow(qq.configuration.qqInstalled, AppText.get(R.string.snow_qq_installed))
                            StatusRow(qq.qqRunning, AppText.get(R.string.snow_qq_running))
                            StatusRow(state.installed, AppText.get(R.string.snow_nrm_installed))
                            StatusRow(state.ready, AppText.get(R.string.snow_nrm_ready))
                        }
                        if (state.active || credentials != null) ManagerSection(AppText.get(R.string.snow_credentials)) {
                            InitialCredentialFields(credentials, compact = true, emptyText = AppText.get(
                                if (state.active) R.string.snow_guide_credentials_pending else R.string.snow_credentials_unavailable))
                        }
                        Text(AppText.get(R.string.snow_scope), Modifier.padding(horizontal = 4.dp),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    SnowPage.GUIDE -> GuidePage(
                        state, manager, qq, credentials, step, steps,
                        onInstall = { confirmInstall = true }, onStart = { command("start") },
                        onOpen = { openDashboard() }, onDesktop = { desktop() }, onInstallQq = { installQq() },
                        onCopy = { copy(it) }, onTerminal = { terminal() },
                        onStep = { savedStep = it }, onFinish = {
                            repository.completeGuide(); guideCompleted = true; page = SnowPage.HOME
                        },
                    )
                    SnowPage.CREDENTIALS -> CredentialsPage(credentials, state.active)
                    SnowPage.OUTPUT -> OutputPage(output)
                    SnowPage.ABOUT -> AboutPage(state, onRelease = { external(SnowLumaRepository.OFFICIAL_RELEASE) },
                        onLicense = { external(SnowLumaRepository.LICENSE_URL) },
                        onProject = { external(SnowLumaRepository.PROJECT_URL) },
                        onHook = { external(SnowLumaRepository.HOOK_PROJECT_URL) })
                }
            }
        }
        if (editDirectory) AlertDialog(onDismissRequest = { editDirectory = false }, title = { Text(AppText.get(R.string.snow_edit_directory)) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = directory, onValueChange = { directory = it; directoryError = null }, singleLine = true, isError = directoryError != null)
                directoryError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            } }, confirmButton = { TextButton(onClick = {
                runCatching { repository.saveDirectory(directory.trim()) }.onSuccess { editDirectory = false }
                    .onFailure { directoryError = it.message ?: AppText.get(R.string.snow_invalid_directory) }
            }) { Text(AppText.get(R.string.ui_ok)) } }, dismissButton = { TextButton(onClick = { editDirectory = false }) { Text(AppText.get(R.string.ui_cancel)) } })
        if (confirmInstall) AlertDialog(onDismissRequest = { confirmInstall = false }, title = {
            Text(AppText.get(if (state.installed) R.string.snow_reinstall else R.string.snow_install))
        }, text = { Text(AppText.get(if (state.installed) R.string.snow_install_confirm_update else R.string.snow_install_confirm_install)) },
            confirmButton = { TextButton(enabled = manager.environmentInstalled && !manager.busy && !state.installing, onClick = {
                confirmInstall = false; command("install")
            }) { Text(AppText.get(if (state.installed) R.string.snow_reinstall else R.string.snow_install)) } },
            dismissButton = { TextButton(onClick = { confirmInstall = false }) { Text(AppText.get(R.string.ui_cancel)) } })
        errorDetail?.let { error -> AlertDialog(onDismissRequest = { errorDetail = null }, title = { Text(AppText.get(R.string.snow_name)) },
            text = { Text(error) }, confirmButton = { TextButton(onClick = { errorDetail = null; page = SnowPage.OUTPUT }) { Text(AppText.get(R.string.snow_output)) } },
            dismissButton = { TextButton(onClick = { errorDetail = null }) { Text(AppText.get(R.string.ui_close)) } }) }
    }

    private fun openDashboard() { startActivity(Intent(this, WebsiteBrowserActivity::class.java).putExtra("snowluma", true)) }
}

@Composable private fun NrmHeader(page: SnowPage, state: SnowLumaState) {
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (page == SnowPage.HOME) {
                Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(
                    Brush.linearGradient(LocalAccentGradient.current)),
                    contentAlignment = Alignment.Center) {
                    Text("N", style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(AppText.get(page.title), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (page == SnowPage.HOME) Text(AppText.get(R.string.snow_hero_badge), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (page == SnowPage.HOME && state.version != null) {
                Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Text("v${state.version}", Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
    }
}

@Composable private fun HeroCard(state: SnowLumaState, manager: ManagerState, qq: DesktopState,
    onInstall: () -> Unit, onStart: () -> Unit, onStop: () -> Unit, onOpen: () -> Unit) {
    val active = state.active
    val installed = state.installed
    val status = when {
        state.installing -> AppText.get(R.string.snow_installing)
        state.ready -> AppText.get(R.string.snow_ready)
        active -> AppText.get(R.string.snow_starting)
        installed -> AppText.get(R.string.snow_stopped)
        else -> AppText.get(R.string.snow_not_installed)
    }
    val canInstall = manager.environmentInstalled && !manager.busy && !state.installing
    val cardBackground = LocalManagerCardStyle.current.backgrounds[LocalPageScope.current]
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(
        Brush.linearGradient(LocalAccentGradient.current))) {
        cardBackground?.let { background ->
            Image(bitmap = background.image, contentDescription = null, modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop, alpha = background.opacity)
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.28f)))
        }
        Box(Modifier.align(Alignment.TopEnd).offset(x = 54.dp, y = (-74).dp).size(190.dp)
            .background(Color.White.copy(alpha = 0.11f), CircleShape))
        Box(Modifier.align(Alignment.BottomStart).offset(x = (-40).dp, y = 46.dp).size(120.dp)
            .background(Color.White.copy(alpha = 0.08f), CircleShape))
        CardStickers(StickerScope.NRM)
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.16f)) {
                    Text(AppText.get(R.string.snow_hero_badge), Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
                Spacer(Modifier.weight(1f))
                Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.14f)) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(6.dp).background(if (state.ready) Color(0xFF7CF7C1) else Color.White.copy(alpha = 0.7f), CircleShape))
                        Text(status, style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(AppText.get(R.string.snow_name), style = MaterialTheme.typography.headlineSmall,
                    color = Color.White, fontWeight = FontWeight.Bold)
                Text(AppText.get(R.string.snow_hero_tagline), style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.82f))
            }
            if (state.installing) {
                LinearProgressIndicator(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                    color = Color.White, trackColor = Color.White.copy(alpha = 0.22f))
                Text(AppText.get(R.string.snow_installing), style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f))
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!installed) {
                        HeroButton(AppText.get(R.string.snow_install), onInstall, filled = true, enabled = canInstall, modifier = Modifier.weight(1f))
                    } else if (active) {
                        HeroButton(AppText.get(R.string.ui_stop), onStop, filled = true,
                            enabled = !manager.busy, modifier = Modifier.weight(1f))
                        if (state.ready) HeroButton(AppText.get(R.string.snow_open), onOpen, filled = false,
                            enabled = true, modifier = Modifier.weight(1f))
                    } else {
                        HeroButton(AppText.get(R.string.ui_start), onStart, filled = true,
                            enabled = manager.environmentInstalled && !manager.busy, modifier = Modifier.weight(1f))
                        if (state.ready) HeroButton(AppText.get(R.string.snow_open), onOpen, filled = false,
                            enabled = true, modifier = Modifier.weight(1f))
                    }
                }
            }
            if (!manager.environmentInstalled) Text(AppText.get(R.string.snow_install_hint_environment), style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.86f))
            else if (installed && !active && !qq.qqRunning) Text(AppText.get(R.string.snow_launch_hint), style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.86f))
        }
    }
}

@Composable private fun HeroButton(label: String, onClick: () -> Unit, filled: Boolean, enabled: Boolean, modifier: Modifier = Modifier) {
    Button(onClick, modifier.heightIn(min = 46.dp), enabled = enabled, shape = RoundedCornerShape(22.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (filled) Color.White else Color.White.copy(alpha = 0.18f),
            contentColor = if (filled) LocalAccentGradient.current.first() else Color.White,
            disabledContainerColor = Color.White.copy(alpha = 0.10f), disabledContentColor = Color.White.copy(alpha = 0.45f))) {
        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable private fun RuntimeCard(state: SnowLumaState, manager: ManagerState, installEnabled: Boolean,
    onUpdate: () -> Unit, onCheck: () -> Unit, onEditDirectory: () -> Unit) {
    ManagerSection(AppText.get(R.string.snow_runtime)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(AppText.get(R.string.snow_about_version), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(state.version?.let { "v$it" } ?: AppText.get(R.string.snow_version_unknown),
                    style = MaterialTheme.typography.titleMedium)
            }
            Surface(shape = RoundedCornerShape(50), color = if (state.installed) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer) {
                Text(AppText.get(if (state.installed) R.string.snow_files_ready else R.string.snow_files_missing),
                    Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.labelSmall,
                    color = if (state.installed) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        SelectionContainer {
            Text(state.directory, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.installed) ManagerActionButton(AppText.get(R.string.snow_reinstall), onUpdate, Modifier.weight(1f),
                ActionTone.NEUTRAL, installEnabled)
            ManagerActionButton(AppText.get(R.string.snow_check), onCheck, Modifier.weight(1f), ActionTone.NEUTRAL, !manager.busy)
            ManagerActionButton(AppText.get(R.string.snow_edit_directory), onEditDirectory, Modifier.weight(1f),
                ActionTone.NEUTRAL, !state.active && !state.installing && !manager.busy)
        }
        if (state.installed) Text(AppText.get(if (state.legacyHook) R.string.snow_hook_hint else R.string.snow_hook_fallback),
            style = MaterialTheme.typography.bodySmall, color = if (state.legacyHook) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.error)
        if (state.installed) Text(AppText.get(R.string.snow_install_size_hint), style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!manager.environmentInstalled) Text(AppText.get(R.string.snow_install_hint_environment), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error)
    }
}

@Composable private fun InstallProgressCard(output: String) {
    ManagerSection(AppText.get(R.string.snow_installing)) {
        LinearProgressIndicator(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)))
        Text(output.lineSequence().lastOrNull { it.isNotBlank() }.orEmpty(), style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace, maxLines = 3, overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(AppText.get(R.string.snow_install_size_hint), style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable private fun QuickActions(onDesktop: () -> Unit, onTerminal: () -> Unit, onCredentials: () -> Unit,
    onOutput: () -> Unit, onGuide: () -> Unit, onAbout: () -> Unit) {
    val tiles = listOf(
        Triple(AppText.get(R.string.snow_desktop), R.drawable.ic_link, onDesktop),
        Triple(AppText.get(R.string.snow_terminal), R.drawable.ic_terminal, onTerminal),
        Triple(AppText.get(R.string.snow_credentials), R.drawable.ic_visibility, onCredentials),
        Triple(AppText.get(R.string.snow_output), R.drawable.ic_logs, onOutput),
        Triple(AppText.get(R.string.snow_guide), R.drawable.ic_document, onGuide),
        Triple(AppText.get(R.string.snow_about), R.drawable.ic_info, onAbout),
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (label, icon, action) ->
                    QuickTile(label, icon, action, Modifier.weight(1f))
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable private fun QuickTile(label: String, icon: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ManagerCard(modifier.height(82.dp).clickable(onClick = onClick), shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ManagerGlyph(icon)
            Text(label, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.Medium)
        }
    }
}

@Composable private fun StatusRow(ok: Boolean, label: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(22.dp).clip(CircleShape).background(
            if (ok) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainer),
            contentAlignment = Alignment.Center) {
            Text(if (ok) "✓" else "•", style = MaterialTheme.typography.labelSmall,
                color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
            color = if (ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable private fun GuidePage(state: SnowLumaState, manager: ManagerState, qq: DesktopState,
    credentials: SnowLumaInitialCredentials?, step: Int, steps: List<Int>,
    onInstall: () -> Unit, onStart: () -> Unit, onOpen: () -> Unit, onDesktop: () -> Unit, onInstallQq: () -> Unit,
    onCopy: (String) -> Unit, onTerminal: () -> Unit, onStep: (Int) -> Unit, onFinish: () -> Unit) {
    val installEnabled = manager.environmentInstalled && !manager.busy && !state.installing
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            steps.indices.forEach { index ->
                Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(
                    if (index <= step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer))
            }
        }
        Text(AppText.get(R.string.snow_step, step + 1, steps.size, AppText.get(steps[step])),
            style = MaterialTheme.typography.titleSmall)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (step) {
                0 -> ManagerSection(AppText.get(R.string.snow_step_environment)) {
                    GuideText(AppText.get(R.string.snow_environment_detail))
                    ManagerActionButton(AppText.get(R.string.snow_qq_install_page), onInstallQq, Modifier.fillMaxWidth())
                    StatusRow(qq.configuration.qqInstalled, AppText.get(R.string.snow_qq_installed))
                }
                1 -> {
                    ManagerSection(AppText.get(R.string.snow_step_package)) {
                        GuideText(AppText.get(R.string.snow_package_detail))
                        if (state.installing) {
                            LinearProgressIndicator(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)))
                            Text(AppText.get(R.string.snow_installing), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            ManagerActionButton(AppText.get(if (state.installed) R.string.snow_reinstall else R.string.snow_install),
                                onInstall, Modifier.fillMaxWidth(), enabled = installEnabled)
                        }
                        Text(AppText.get(R.string.snow_install_size_hint), style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    ManagerSection(AppText.get(R.string.snow_manual_title)) {
                        Text(AppText.get(R.string.snow_manual_hint), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        CommandCard(SnowLumaRepository.manualCommand(state.directory), onCopy, onTerminal)
                    }
                }
                2 -> ManagerSection(AppText.get(R.string.snow_step_profile)) {
                    GuideText(AppText.get(R.string.snow_profile_detail))
                    if (state.legacyHook) Text(AppText.get(R.string.snow_hook_hint),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ManagerActionButton(AppText.get(R.string.snow_desktop), onDesktop, Modifier.fillMaxWidth(), ActionTone.NEUTRAL)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ManagerActionButton(AppText.get(R.string.snow_guide_start), onStart, Modifier.weight(1f), ActionTone.START,
                            installEnabled && state.installed && !state.active && qq.qqRunning)
                        ManagerActionButton(AppText.get(R.string.snow_open), onOpen, Modifier.weight(1f), enabled = state.ready)
                    }
                    if (state.active && !state.ready) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(AppText.get(R.string.snow_starting), style = MaterialTheme.typography.bodySmall)
                    }
                    if (state.ready) Text(AppText.get(R.string.ui_running), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary)
                    InitialCredentialFields(credentials, compact = true, emptyText = AppText.get(
                        if (state.active) R.string.snow_guide_credentials_missing else R.string.snow_guide_credentials_pending))
                }
                else -> {
                    ManagerSection(AppText.get(R.string.snow_astrbot_dashboard)) {
                        GuideText(AppText.get(R.string.snow_astrbot_detail))
                        GuideValue(R.string.snow_listen, "127.0.0.1:6199")
                        GuideText(AppText.get(R.string.snow_astrbot_token))
                    }
                    ManagerSection(AppText.get(R.string.snow_snowluma_dashboard)) {
                        GuideText(AppText.get(R.string.snow_panel_detail))
                        GuideValue(R.string.snow_connection_url, "ws://127.0.0.1:6199/ws")
                        GuideValue(R.string.snow_connection_role, "Universal")
                        GuideValue(R.string.snow_message_format, "array")
                        GuideText(AppText.get(R.string.snow_connection_token))
                    }
                    GuideText(AppText.get(R.string.snow_verify_reply))
                    GuideText(AppText.get(R.string.snow_keep_running))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (step > 0) ManagerActionButton(AppText.get(R.string.snow_previous), { onStep(step - 1) },
                Modifier.weight(1f), ActionTone.NEUTRAL)
            ManagerActionButton(AppText.get(if (step == steps.lastIndex) R.string.snow_finish_guide else R.string.snow_next), {
                if (step == steps.lastIndex) onFinish() else onStep(step + 1)
            }, Modifier.weight(if (step == steps.lastIndex) 2f else 1f))
        }
    }
}

@Composable private fun CredentialsPage(credentials: SnowLumaInitialCredentials?, active: Boolean) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ManagerSection(AppText.get(R.string.snow_credentials)) {
            Text(AppText.get(R.string.snow_credentials_hint), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            InitialCredentialFields(credentials, compact = false,
                emptyText = AppText.get(if (active) R.string.snow_credentials_unavailable else R.string.snow_credentials_missing))
        }
    }
}

@Composable private fun OutputPage(output: String) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(AppText.get(R.string.snow_output_hint), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        ManagerCard(Modifier.fillMaxWidth().weight(1f), shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            SelectionContainer(Modifier.fillMaxSize().padding(14.dp).verticalScroll(rememberScrollState())) {
                Text(output.ifBlank { AppText.get(R.string.snow_output_empty) },
                    style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable private fun AboutPage(state: SnowLumaState, onRelease: () -> Unit, onLicense: () -> Unit, onProject: () -> Unit,
    onHook: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ManagerSection(AppText.get(R.string.snow_about)) {
            Text(AppText.get(R.string.snow_sources), style = MaterialTheme.typography.bodyMedium)
            Text(AppText.get(R.string.snow_about_scope), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(AppText.get(R.string.snow_about_security), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            GuideValue(R.string.snow_version, state.version?.let { "v$it" } ?: AppText.get(R.string.snow_version_unknown))
        }
        ManagerSection(AppText.get(R.string.snow_open_release)) {
            ManagerActionButton(AppText.get(R.string.snow_open_release), onRelease, Modifier.fillMaxWidth(), ActionTone.NEUTRAL)
            ManagerActionButton(AppText.get(R.string.snow_open_license), onLicense, Modifier.fillMaxWidth(), ActionTone.NEUTRAL)
            ManagerActionButton(AppText.get(R.string.snow_open_project), onProject, Modifier.fillMaxWidth(), ActionTone.NEUTRAL)
            ManagerActionButton(AppText.get(R.string.snow_open_hook), onHook, Modifier.fillMaxWidth(), ActionTone.NEUTRAL)
        }
    }
}

@Composable private fun GuideText(text: String) {
    val codeColor = MaterialTheme.colorScheme.primary
    val highlighted = remember(text, codeColor) {
        buildAnnotatedString {
            val tokens = Regex("\\*\\*(.+?)\\*\\*|`([^`]+)`")
            var offset = 0
            tokens.findAll(text).forEach { match ->
                append(text.substring(offset, match.range.first))
                val bold = match.groups[1]
                withStyle(if (bold != null) SpanStyle(fontWeight = FontWeight.SemiBold)
                    else SpanStyle(fontFamily = FontFamily.Monospace, color = codeColor)) {
                    append(bold?.value ?: match.groups[2]!!.value)
                }
                offset = match.range.last + 1
            }
            append(text.substring(offset))
        }
    }
    Text(highlighted, style = MaterialTheme.typography.bodyMedium)
}

@Composable private fun GuideValue(label: Int, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Text(AppText.get(label), Modifier.width(64.dp), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        SelectionContainer(Modifier.weight(1f)) {
            Text(value, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable private fun CommandCard(command: String, onCopy: (String) -> Unit, onTerminal: () -> Unit) {
    val scroll = rememberScrollState()
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.fillMaxWidth().height(180.dp).verticalScroll(scroll)) {
                SelectionContainer {
                    Text(command, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                        fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ManagerActionButton(AppText.get(R.string.snow_copy), { onCopy(command) }, Modifier.weight(1f), ActionTone.NEUTRAL)
                ManagerActionButton(AppText.get(R.string.snow_terminal), onTerminal, Modifier.weight(1f), ActionTone.NEUTRAL)
            }
            Text(AppText.get(R.string.snow_copy_terminal_hint), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable private fun InitialCredentialFields(credentials: SnowLumaInitialCredentials?, compact: Boolean = false,
    emptyText: String = AppText.get(R.string.snow_credentials_missing)) {
    var revealed by remember(credentials) { mutableStateOf(false) }
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, credentials) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) revealed = false }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    if (credentials == null) {
        Text(emptyText, style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(AppText.get(R.string.snow_username), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            SelectionContainer(Modifier.weight(1f)) {
                Text(credentials.username, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
            }
            if (!compact) IconButton(onClick = { copyCredentialValue(context, credentials.username) }) {
                Icon(painterResource(R.drawable.ic_copy), AppText.get(R.string.snow_copy_username), Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary)
            }
        }
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.small)
            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(AppText.get(R.string.snow_initial_password), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                SelectionContainer {
                    Text(if (revealed) credentials.password else "••••••••••••",
                        style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
                }
            }
            IconButton(onClick = { revealed = !revealed }) {
                Icon(painterResource(if (revealed) R.drawable.ic_visibility_off else R.drawable.ic_visibility),
                    AppText.get(if (revealed) R.string.snow_hide_password else R.string.snow_show_password), Modifier.size(20.dp))
            }
            IconButton(onClick = { copyCredentialValue(context, credentials.password) }) {
                Icon(painterResource(R.drawable.ic_copy), AppText.get(R.string.snow_copy_password), Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary)
            }
        }
        if (compact) Text(AppText.get(R.string.snow_guide_credentials_hint), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        else TextButton(onClick = { SnowLumaStore.forgetInitialCredentials() }) { Text(AppText.get(R.string.snow_forget_credentials)) }
    }
}
