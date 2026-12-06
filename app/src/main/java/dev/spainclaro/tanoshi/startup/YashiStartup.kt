package dev.spainclaro.tanoshi.startup

import android.content.Context
import dev.spainclaro.tanoshi.server.ConfigManager
import java.net.InetSocketAddress
import java.net.ServerSocket

/**
 * Prepares the embedded server for launch.
 *
 * Yashi has no settings screen, so it must pick its own port. The default
 * (8080) can already be in use on a device (another app, a second server, a
 * developer tool); in that case the first start would fail with
 * "could not start the reader". Before starting, this picks a free loopback
 * port and rewrites `config.yml` accordingly.
 */
object YashiStartup {
    private const val FALLBACK_PORT = 18084

    /** Ensures the config exists and returns a port that can be bound. */
    fun prepare(context: Context): Int {
        ConfigManager.ensureSeeded(context)
        var port = ConfigManager.currentPort(context)
        if (!isPortFree(port)) {
            port = findFreePort(excluding = port)
            ConfigManager.setPort(context, port).getOrThrow()
        }
        return port
    }

    /** Forces a different free port (used by the retry after a start failure). */
    fun forceNewPort(context: Context): Int {
        ConfigManager.ensureSeeded(context)
        val current = ConfigManager.currentPort(context)
        val replacement = findFreePort(excluding = current)
        ConfigManager.setPort(context, replacement).getOrThrow()
        return replacement
    }

    private fun isPortFree(port: Int): Boolean = try {
        ServerSocket().use { socket ->
            socket.reuseAddress = true
            socket.bind(InetSocketAddress("127.0.0.1", port))
        }
        true
    } catch (_: Throwable) {
        false
    }

    private fun findFreePort(excluding: Int = -1): Int {
        repeat(25) {
            ServerSocket(0).use { socket ->
                val candidate = socket.localPort
                if (candidate != excluding && candidate in 1024..65535) {
                    return candidate
                }
            }
        }
        return FALLBACK_PORT
    }
}
