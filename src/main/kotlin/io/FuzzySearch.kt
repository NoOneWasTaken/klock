package noonewastaken.klock.io

import java.io.File

fun fuzzyMatch(query: String, target: String): Boolean {
    var i = 0
    val q = query.lowercase()
    val t = target.lowercase()
    for (char in t) {
        if (i < q.length && char == q[i]) i++
    }
    return i == q.length
}

fun copyToClipboard(text: String) {
    val os = System.getProperty("os.name").lowercase()
    val isWsl = File("/proc/version").let {
        it.exists() && it.readText().lowercase().contains("microsoft")
    }

    val command = when {
        isWsl -> listOf("clip.exe")
        os.contains("win") -> listOf("cmd", "/c", "clip")
        os.contains("mac") -> listOf("pbcopy")
        os.contains("linux") -> listOf("xclip", "-selection", "clipboard")
        else -> throw IllegalStateException("No clipboard mechanism available on this platform.")
    }

    val process = ProcessBuilder(command)
        .redirectErrorStream(true)
        .start()
    process.outputStream.use { it.write(text.toByteArray()) }
    process.waitFor()
}