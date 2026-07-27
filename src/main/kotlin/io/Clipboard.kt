package noonewastaken.klock.io

import java.io.File
import java.util.concurrent.TimeUnit

private const val CLIPBOARD_TIMEOUT_SECONDS = 5L

fun copyToClipboard(text: String) {
    val candidates = clipboardCommands()
    if (candidates.isEmpty()) {
        throw IllegalStateException("No clipboard mechanism available on this platform.")
    }

    for (candidate in candidates) {
        if (runClipboardCommand(candidate, text)) return
    }
    throw IllegalStateException(clipboardFailureHint(candidates))
}

private fun clipboardCommands(): List<List<String>> {
    val os = System.getProperty("os.name").lowercase()
    val isWsl = File("/proc/version").let {
        it.exists() && it.readText().lowercase().contains("microsoft")
    }

    return when {
        isWsl -> listOf(listOf("clip.exe"))
        os.contains("win") -> listOf(listOf("cmd", "/c", "clip"))
        os.contains("mac") || os.contains("darwin") -> listOf(listOf("pbcopy"))
        else -> unixClipboardCommands()
    }
}

// Every backend is tried in turn, not just the one the session variables point at:
// XWayland sets DISPLAY too, and neither variable says which helper is installed.
private fun unixClipboardCommands(): List<List<String>> {
    val wayland = listOf(listOf("wl-copy"))
    val x11 = listOf(
        listOf("xclip", "-selection", "clipboard"),
        listOf("xsel", "--clipboard", "--input"),
    )

    val sessionType = System.getenv("XDG_SESSION_TYPE")?.lowercase()
    val preferWayland = System.getenv("WAYLAND_DISPLAY") != null || sessionType == "wayland"

    return if (preferWayland) wayland + x11 else x11 + wayland
}

private fun runClipboardCommand(command: List<String>, text: String): Boolean {
    val process = try {
        ProcessBuilder(command)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
    } catch (_: Exception) {
        return false
    }

    return try {
        process.outputStream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
        // wl-copy/xclip/xsel fork a selection owner and exit, so a hang means a
        // backend that stayed in the foreground -- don't block the UI on it
        if (!process.waitFor(CLIPBOARD_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            false
        } else {
            process.exitValue() == 0
        }
    } catch (_: Exception) {
        process.destroyForcibly()
        false
    }
}

private fun clipboardFailureHint(candidates: List<List<String>>): String {
    val tried = candidates.joinToString(", ") { it.first() }
    val os = System.getProperty("os.name").lowercase()
    val advice =
        if (os.contains("win") || os.contains("mac") || os.contains("darwin")) ""
        else " Install wl-clipboard (Wayland/Hyprland) or xclip/xsel (X11)."
    return "Could not copy to clipboard (tried: $tried).$advice"
}
