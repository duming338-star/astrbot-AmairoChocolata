package io.astrbot.android.runtime

import android.content.Context
import android.net.ConnectivityManager
import java.io.File

/**
 * PRoot uses the guest's /etc/resolv.conf directly. A fixed public DNS list works
 * on some Wi-Fi networks but can be unreachable on cellular data, so use the
 * DNS servers Android selected for the active default network and refresh them
 * before every guest process starts.
 */
internal object GuestDns {
    private val fallback = listOf("1.1.1.1", "8.8.8.8")

    @Synchronized
    fun update(context: Context, rootfs: File) {
        val servers = runCatching {
            val manager = context.getSystemService(ConnectivityManager::class.java)
            manager.activeNetwork?.let { manager.getLinkProperties(it) }?.dnsServers
                .orEmpty()
                .mapNotNull { it.hostAddress }
                .filter { it.isNotBlank() && it != "0.0.0.0" && it != "::" }
                .distinct()
        }.getOrDefault(emptyList())
        val text = servers.ifEmpty { fallback }.joinToString("") { "nameserver $it\n" }
        runCatching {
            val file = File(rootfs, "etc/resolv.conf")
            file.parentFile?.mkdirs()
            if (!file.isFile || file.readText() != text) file.writeText(text)
        }
    }
}
