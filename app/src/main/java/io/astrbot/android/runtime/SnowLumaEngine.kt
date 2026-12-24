package io.astrbot.android.runtime

import android.content.Context
import io.astrbot.android.AppText
import io.astrbot.android.R
import io.astrbot.android.checkLocalized
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.TimeUnit

data class SnowLumaState(
    val directory: String = SnowLumaRepository.DEFAULT_DIRECTORY,
    val installed: Boolean = false,
    /** Kept for source compatibility with the manager's service state; NotRainMeow needs no QQ startup profile. */
    val profileReady: Boolean = false,
    val active: Boolean = false,
    val ready: Boolean = false,
    val error: String? = null,
    val installing: Boolean = false,
    val version: String? = null,
    /** True when the legacy hook used by the stock backend is available for Android/PRoot. */
    val legacyHook: Boolean = false,
)

object SnowLumaStore {
    val state = MutableStateFlow(SnowLumaState())
    // Startup credentials may be printed by the user's program. Keep output in memory only.
    val output = MutableStateFlow("")
    private val credentials = MutableStateFlow<SnowLumaInitialCredentials?>(null)
    val initialCredentials = credentials.asStateFlow()
    private var credentialSession: Any? = null

    @Synchronized internal fun beginCredentialSession(): Any = Any().also {
        credentialSession = it; credentials.value = null
    }
    @Synchronized internal fun captureCredentials(session: Any, value: SnowLumaInitialCredentials) {
        if (credentialSession === session) credentials.value = value
    }
    @Synchronized internal fun endCredentialSession(session: Any) {
        if (credentialSession === session) forgetInitialCredentials()
    }
    @Synchronized fun forgetInitialCredentials() { credentialSession = null; credentials.value = null }
}

/** Inspects and installs the user's NotRainMeow runtime; the binary distribution is fetched from its official release. */
class SnowLumaRepository(private val context: Context) {
    private val preferences = context.getSharedPreferences("notrainmeow-extension", Context.MODE_PRIVATE)
    fun directory(): String = preferences.getString("directory", DEFAULT_DIRECTORY) ?: DEFAULT_DIRECTORY
    fun guideCompleted(): Boolean = preferences.getBoolean("guide-completed", false)
    fun completeGuide() { check(preferences.edit().putBoolean("guide-completed", true).commit()) }

    fun saveDirectory(value: String) {
        validateDirectory(value)
        checkLocalized(!SnowLumaStore.state.value.active && !SnowLumaStore.state.value.installing) { AppText.get(R.string.snow_stop_before_edit) }
        check(preferences.edit().putString("directory", value).commit())
        refresh()
    }

    fun validateDirectory(value: String): File {
        checkLocalized(value.length <= 512 && value.startsWith("/persistent/") &&
            value.none { it.isISOControl() } && value.split('/').none { it == ".." || it == "." } && !value.endsWith('/')) {
            AppText.get(R.string.snow_invalid_directory)
        }
        val persistent = File(context.filesDir, "persistent").canonicalFile
        val target = File(persistent, value.removePrefix("/persistent/")).canonicalFile
        checkLocalized(target.path.startsWith(persistent.path + File.separator)) { AppText.get(R.string.snow_invalid_directory) }
        return target
    }

    fun refresh() {
        val path = directory()
        val folder = runCatching { validateDirectory(path) }.getOrNull()
        val installed = folder != null && REQUIRED_FILES.all { File(folder, it).isFile }
        val version = folder?.let {
            runCatching { JSONObject(File(it, "package.json").readText()).optString("version").takeIf { value -> value.isNotBlank() } }.getOrNull()
        }
        val legacyHook = folder != null && listOf(
            "native/notrainmeow-linux-arm64.node",
            "native/notrainmeow-linux-arm64.so",
        ).all { File(folder, it).isFile }
        SnowLumaStore.state.update {
            it.copy(directory = path, installed = installed, profileReady = installed, version = version, legacyHook = legacyHook)
        }
    }

    /** The stock backend uses the old SnowLuma hook that guest-compat can load into QQ without ptrace. */
    fun legacyHookInstalled(): Boolean {
        val folder = runCatching { validateDirectory(directory()) }.getOrNull() ?: return false
        return listOf(
            "native/notrainmeow-linux-arm64.node",
            "native/notrainmeow-linux-arm64.so",
        ).all { File(folder, it).isFile }
    }

    companion object {
        const val DEFAULT_DIRECTORY = "/persistent/NotRainMeow"
        const val WEB_UI_URL = "http://127.0.0.1:5099"
        const val RELEASE_VERSION = "0.18.1"
        const val OFFICIAL_RELEASE = "https://rainmeow.de/slowsnowwww/NotRainMeow/releases/tag/v0.18.1"
        const val RELEASES_URL = "https://rainmeow.de/slowsnowwww/NotRainMeow/releases"
        const val PROJECT_URL = "https://rainmeow.de/slowsnowwww/NotRainMeow"
        const val HOOK_PROJECT_URL = "https://github.com/nofficalfs-legacy/SnowLuma-Archive/tree/v2.2.1"
        const val LICENSE_URL = "https://rainmeow.de/slowsnowwww/NotRainMeow/src/branch/v0.18.1/EULA.md"
        const val ARCHIVE_URL = "https://rainmeow.de/slowsnowwww/NotRainMeow/releases/download/v0.18.1/NotRainMeow-v0.18.1-lite.zip"
        const val ARCHIVE_FALLBACK_URL = "https://git.snownative.dpdns.org/slowsnowwww/NotRainMeow/releases/download/v0.18.1/NotRainMeow-v0.18.1-lite.zip"
        const val ARCHIVE_SHA256 = "dbeec62f459125b02c7594e27ae930086f33ffda89acf0e983dee8cf49d28a7b"
        const val NODE_VERSION = "24.22.2"
        const val NODE_URL = "https://nodejs.org/dist/v24.22.2/node-v24.22.2-linux-arm64.tar.xz"
        const val NODE_MIRROR_URL = "https://cdn.npmmirror.com/binaries/node/v24.22.2/node-v24.22.2-linux-arm64.tar.xz"
        const val NODE_SHA256 = "eb187837a2230d4047161ac0be008584e16b46f726e9c9490ee35dc6b17d9ba8"
        const val HOOK_NODE_URL = "https://fastly.jsdelivr.net/gh/nofficalfs-legacy/SnowLuma-Archive@v2.2.1/packages/runtime/native/snowluma-linux-arm64.node"
        const val HOOK_SO_URL = "https://fastly.jsdelivr.net/gh/nofficalfs-legacy/SnowLuma-Archive@v2.2.1/packages/runtime/native/snowluma-linux-arm64.so"
        const val HOOK_NODE_FALLBACK_URL = "https://raw.githubusercontent.com/nofficalfs-legacy/SnowLuma-Archive/v2.2.1/packages/runtime/native/snowluma-linux-arm64.node"
        const val HOOK_SO_FALLBACK_URL = "https://raw.githubusercontent.com/nofficalfs-legacy/SnowLuma-Archive/v2.2.1/packages/runtime/native/snowluma-linux-arm64.so"
        const val HOOK_NODE_SHA256 = "b1473272d00fc96aab106e8f170022b3f88c1d7cd0a4e7307c0932ef23f6f746"
        const val HOOK_SO_SHA256 = "8f8838b909bb55f9bd146e6ecd8114e4b6e94284627e5295f2003651fc320a51"
        val REQUIRED_FILES = listOf(
            "node",
            "index.mjs",
            "client/index.html",
            "native/snownative-linux-arm64/qq-native",
            "native/snownative-linux-arm64/libqq_native_payload.so",
        )
        fun quote(value: String): String = "'" + value.replace("'", "'\"'\"'") + "'"

        fun installScript(directory: String): String {
            val dir = quote(directory)
            val hookLib = quote("$directory/native/notrainmeow-linux-arm64.so")
            return """
                ulimit -u 8192 2>/dev/null || true
                set -eu
                mkdir -p -- $dir
                cd -- $dir
                echo '[NRM] Downloading NotRainMeow v$RELEASE_VERSION ...'
                curl -fL --retry 5 --retry-delay 2 --retry-all-errors --connect-timeout 30 --speed-time 60 --speed-limit 1024 -o NotRainMeow.zip '$ARCHIVE_URL' || \
                curl -fL --retry 5 --retry-delay 2 --retry-all-errors --connect-timeout 30 --speed-time 60 --speed-limit 1024 -o NotRainMeow.zip '$ARCHIVE_FALLBACK_URL'
                printf '%s  %s\n' '$ARCHIVE_SHA256' 'NotRainMeow.zip' | sha256sum -c -
                echo '[NRM] Extracting NotRainMeow ...'
                python3 -m zipfile -e NotRainMeow.zip .
                chmod +x native/snownative-linux-arm64/qq-native
                rm -f NotRainMeow.zip
                echo '[NRM] Downloading Node.js v$NODE_VERSION ...'
                curl -fL --retry 5 --retry-delay 2 --retry-all-errors --connect-timeout 30 --speed-time 60 --speed-limit 1024 -o node.tar.xz '$NODE_MIRROR_URL' || \
                curl -fL --retry 5 --retry-delay 2 --retry-all-errors --connect-timeout 30 --speed-time 60 --speed-limit 1024 -o node.tar.xz '$NODE_URL'
                printf '%s  %s\n' '$NODE_SHA256' 'node.tar.xz' | sha256sum -c -
                echo '[NRM] Extracting Node.js ...'
                tar -xJf node.tar.xz --strip-components=2 'node-v$NODE_VERSION-linux-arm64/bin/node'
                chmod +x ./node
                rm -f node.tar.xz
                echo '[NRM] Preparing PRoot compatibility hook ...'
                rm -f notrainmeow-hook.node notrainmeow-hook.so
                curl -fL --retry 3 --retry-delay 2 --retry-all-errors --connect-timeout 30 -o notrainmeow-hook.node '$HOOK_NODE_URL' || curl -fL --retry 3 --retry-delay 2 --connect-timeout 30 -o notrainmeow-hook.node '$HOOK_NODE_FALLBACK_URL' || true
                curl -fL --retry 3 --retry-delay 2 --retry-all-errors --connect-timeout 30 -o notrainmeow-hook.so '$HOOK_SO_URL' || curl -fL --retry 3 --retry-delay 2 --connect-timeout 30 -o notrainmeow-hook.so '$HOOK_SO_FALLBACK_URL' || true
                if [ -f notrainmeow-hook.node ] && [ -f notrainmeow-hook.so ] && \
                   printf '%s  %s\n' '$HOOK_NODE_SHA256' 'notrainmeow-hook.node' | sha256sum -c - && \
                   printf '%s  %s\n' '$HOOK_SO_SHA256' 'notrainmeow-hook.so' | sha256sum -c -; then
                    mv -f notrainmeow-hook.node native/notrainmeow-linux-arm64.node
                    mv -f notrainmeow-hook.so native/notrainmeow-linux-arm64.so
                    cp -f native/notrainmeow-linux-arm64.node native/snowluma-linux-arm64.node
                    cp -f native/notrainmeow-linux-arm64.so native/snowluma-linux-arm64.so
                    if /usr/bin/python3 /manager/extensions/desktop/guest-compat configure --library $hookLib --symbol snowluma_linux_hook_start_dynamic --wait-module wrapper.node; then
                        echo '[NRM] PRoot hook configured.'
                    else
                        rm -f native/notrainmeow-linux-arm64.node native/notrainmeow-linux-arm64.so native/snowluma-linux-arm64.node native/snowluma-linux-arm64.so
                        /usr/bin/python3 /manager/extensions/desktop/guest-compat clear-profile || true
                        echo '[NRM] PRoot hook setup failed; SnowNative backend will be used.'
                    fi
                else
                    rm -f notrainmeow-hook.node notrainmeow-hook.so
                    rm -f native/notrainmeow-linux-arm64.node native/notrainmeow-linux-arm64.so native/snowluma-linux-arm64.node native/snowluma-linux-arm64.so
                    /usr/bin/python3 /manager/extensions/desktop/guest-compat clear-profile || true
                    echo '[NRM] PRoot hook unavailable; SnowNative backend will be used.'
                fi
                echo '[NRM] Installation complete.'
            """.trimIndent() + "\n"
        }

        fun manualCommand(directory: String): String {
            val hookLib = quote("$directory/native/notrainmeow-linux-arm64.so")
            return listOf(
                "mkdir -p ${quote(directory)} && cd ${quote(directory)}",
                "curl -fL --retry 5 --retry-delay 2 --retry-all-errors --connect-timeout 30 -o NotRainMeow.zip $ARCHIVE_URL || curl -fL --retry 5 --retry-delay 2 --retry-all-errors --connect-timeout 30 -o NotRainMeow.zip $ARCHIVE_FALLBACK_URL",
                "printf '%s  %s\\n' '$ARCHIVE_SHA256' 'NotRainMeow.zip' | sha256sum -c -",
                "python3 -m zipfile -e NotRainMeow.zip . && chmod +x native/snownative-linux-arm64/qq-native && rm NotRainMeow.zip",
                "curl -fL --retry 5 --retry-delay 2 --retry-all-errors --connect-timeout 30 -o node.tar.xz $NODE_MIRROR_URL || curl -fL --retry 5 --retry-delay 2 --retry-all-errors --connect-timeout 30 -o node.tar.xz $NODE_URL",
                "printf '%s  %s\\n' '$NODE_SHA256' 'node.tar.xz' | sha256sum -c -",
                "tar -xJf node.tar.xz --strip-components=2 'node-v$NODE_VERSION-linux-arm64/bin/node' && chmod +x ./node && rm node.tar.xz",
                "curl -fL -o notrainmeow-hook.node $HOOK_NODE_URL || curl -fL -o notrainmeow-hook.node $HOOK_NODE_FALLBACK_URL || true",
                "curl -fL -o notrainmeow-hook.so $HOOK_SO_URL || curl -fL -o notrainmeow-hook.so $HOOK_SO_FALLBACK_URL || true",
                "if [ -f notrainmeow-hook.node ] && [ -f notrainmeow-hook.so ] && printf '%s  %s\\n' '$HOOK_NODE_SHA256' 'notrainmeow-hook.node' | sha256sum -c - && printf '%s  %s\\n' '$HOOK_SO_SHA256' 'notrainmeow-hook.so' | sha256sum -c -; then mv -f notrainmeow-hook.node native/notrainmeow-linux-arm64.node; mv -f notrainmeow-hook.so native/notrainmeow-linux-arm64.so; cp -f native/notrainmeow-linux-arm64.node native/snowluma-linux-arm64.node; cp -f native/notrainmeow-linux-arm64.so native/snowluma-linux-arm64.so; /usr/bin/python3 /manager/extensions/desktop/guest-compat configure --library $hookLib --symbol snowluma_linux_hook_start_dynamic --wait-module wrapper.node; else rm -f notrainmeow-hook.node notrainmeow-hook.so native/notrainmeow-linux-arm64.node native/notrainmeow-linux-arm64.so native/snowluma-linux-arm64.node native/snowluma-linux-arm64.so; /usr/bin/python3 /manager/extensions/desktop/guest-compat clear-profile || true; fi",
            ).joinToString("\n")
        }
    }
}

/** Owns only the process tree created here, using the existing native session runner. */
class SnowLumaEngine(private val context: Context, private val scope: CoroutineScope) {
    private val repository = SnowLumaRepository(context)
    private val lifecycle = Mutex()
    private val installation = Mutex()
    private val client = OkHttpClient.Builder().connectTimeout(1, TimeUnit.SECONDS).readTimeout(2, TimeUnit.SECONDS)
        .callTimeout(3, TimeUnit.SECONDS).followRedirects(false).build()
    @Volatile private var process: Process? = null
    @Volatile private var installing: Process? = null
    private var output: Job? = null
    private var monitor: Job? = null

    suspend fun start() = withContext(Dispatchers.IO) { lifecycle.withLock {
        if (process?.isAlive == true) return@withLock
        stopLocked()
        repository.refresh()
        val state = SnowLumaStore.state.value
        checkLocalized(!state.installing) { AppText.get(R.string.snow_install_running) }
        checkLocalized(state.installed) { AppText.get(R.string.snow_finish_setup) }
        checkLocalized(File(context.filesDir, "manager/extensions/desktop/libguest-compat.so").isFile) { AppText.get(R.string.desktop_install_first) }
        checkLocalized(runCatching { ServerSocket(5099, 1, InetAddress.getByName("127.0.0.1")).use { true } }.getOrDefault(false)) {
            AppText.get(R.string.snow_port_busy)
        }
        // Fixed shell code: the user-selected directory is an argv value, never interpolated.
        val legacyHook = repository.legacyHookInstalled()
        val backendEnv = if (legacyHook) "NOTRAINMEOW_NATIVE_BACKEND=stock NOTRAINMEOW_HOOK_AUTOLOAD=0"
            else "NOTRAINMEOW_NATIVE_BACKEND=snownative NOTRAINMEOW_HOOK_AUTOLOAD=1"
        val hookProfile = if (legacyHook) {
            "/usr/bin/python3 /manager/extensions/desktop/guest-compat configure --library ${SnowLumaRepository.quote("${state.directory}/native/notrainmeow-linux-arm64.so")} --symbol snowluma_linux_hook_start_dynamic --wait-module wrapper.node && "
        } else ""
        val owned = BootstrapRuntime(context).processBuilder("/bin/sh", "-c",
            "set -e; cd -- \"\$1\" && ${hookProfile}/manager/extensions/desktop/guest-compat ./node ./check-node-version.cjs && exec /usr/bin/env $backendEnv NOTRAINMEOW_WEBUI_HOST=127.0.0.1 NOTRAINMEOW_WEBUI_PORT=5099 /manager/extensions/desktop/guest-compat ./node ./index.mjs",
            "notrainmeow-session", state.directory).start()
        process = owned
        val credentialSession = SnowLumaStore.beginCredentialSession()
        SnowLumaStore.output.value = ""
        SnowLumaStore.state.update { it.copy(active = true, ready = false, error = null) }
        event("started")
        output = scope.launch(Dispatchers.IO) {
            val parser = SnowLumaCredentialParser()
            runCatching { owned.inputStream.reader(Charsets.UTF_8).use { reader ->
                val buffer = CharArray(2048)
                while (isActive) {
                    val count = reader.read(buffer)
                    if (count < 0) break
                    if (process === owned) {
                        val chunk = String(buffer, 0, count)
                        parser.append(chunk)?.let { SnowLumaStore.captureCredentials(credentialSession, it) }
                        SnowLumaStore.output.update { (it + chunk).takeLast(32768) }
                    }
                }
            } }
        }
        monitor = scope.launch(Dispatchers.IO) {
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60)
            while (isActive && process === owned && owned.isAlive) {
                val ready = runCatching { client.newCall(Request.Builder().url(SnowLumaRepository.WEB_UI_URL).build()).execute().use {
                    it.isSuccessful || it.code in setOf(301, 302, 303, 307, 308, 401, 403)
                } }.getOrDefault(false)
                if (process === owned) SnowLumaStore.state.update { it.copy(ready = ready,
                    error = if (ready) null else if (System.nanoTime() > deadline) AppText.get(R.string.snow_not_ready) else it.error) }
                delay(1500)
            }
            if (process === owned && !owned.isAlive) {
                SnowLumaStore.endCredentialSession(credentialSession)
                val code = owned.exitValue()
                SnowLumaStore.state.update { it.copy(active = false, ready = false, error = AppText.get(R.string.snow_exited, code)) }
                event("exited code=$code")
            }
        }
    } }

    /** Downloads the pinned official release and Node.js runtime, verifies both, then refreshes the installed state. */
    suspend fun install() = withContext(Dispatchers.IO) {
        if (process?.isAlive == true) stop()
        installation.withLock {
            if (SnowLumaStore.state.value.installing) return@withLock
            checkLocalized(File(context.filesDir, "manager/extensions/desktop/libguest-compat.so").isFile) {
                AppText.get(R.string.desktop_install_first)
            }
            val directory = repository.directory()
            SnowLumaStore.output.value = ""
            SnowLumaStore.state.update { it.copy(installing = true, error = null, ready = false) }
            val owned = BootstrapRuntime(context).processBuilder("/bin/sh", "-c",
                SnowLumaRepository.installScript(directory), "notrainmeow-install").start()
            installing = owned
            event("install started")
            try {
                owned.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                    lines.forEach { line ->
                        SnowLumaStore.output.update { (it + line + "\n").takeLast(32768) }
                    }
                }
                val code = owned.waitFor()
                checkLocalized(code == 0) { AppText.get(R.string.snow_install_failed, code) }
                repository.refresh()
                event("install completed")
            } finally {
                if (installing === owned) installing = null
                SnowLumaStore.state.update { it.copy(installing = false) }
            }
        }
    }

    suspend fun stop() = withContext(NonCancellable + Dispatchers.IO) { lifecycle.withLock { stopLocked() } }

    private suspend fun stopLocked() {
        SnowLumaStore.forgetInitialCredentials()
        val owned = process
        process = null
        monitor?.cancelAndJoin(); monitor = null
        if (owned != null) {
            if (owned.isAlive) {
                owned.destroy()
                if (!owned.waitFor(8, TimeUnit.SECONDS)) { owned.destroyForcibly(); owned.waitFor(3, TimeUnit.SECONDS) }
            }
            runCatching { owned.inputStream.close() }
            event("stopped")
        }
        output?.cancelAndJoin(); output = null
        SnowLumaStore.state.update { it.copy(active = false, ready = false) }
    }

    suspend fun close() { stop(); client.dispatcher.executorService.shutdown(); client.connectionPool.evictAll() }
    private fun event(value: String) { RuntimeStore.log(context, LogCategory.MANAGER).append("${java.time.Instant.now()} notrainmeow-session $value") }
}
