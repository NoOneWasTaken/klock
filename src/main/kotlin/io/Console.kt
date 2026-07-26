package noonewastaken.klock.io

import java.io.FileDescriptor
import java.io.FileOutputStream
import java.io.PrintStream
import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

private const val CP_UTF8 = 65001

private val isWindows: Boolean
    get() = System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)

private var unicodeOutput: Boolean? = null

fun enableUnicodeOutput(): Boolean = unicodeOutput ?: run {
    val enabled = if (isWindows) enableWindowsUtf8() else stdoutCharset() == StandardCharsets.UTF_8
    unicodeOutput = enabled
    enabled
}

private fun stdoutCharset(): Charset = try {
    Charset.forName(System.getProperty("stdout.encoding") ?: System.getProperty("file.encoding"))
} catch (_: Exception) {
    Charset.defaultCharset()
}

private fun enableWindowsUtf8(): Boolean = try {
    val linker = Linker.nativeLinker()
    val kernel32 = SymbolLookup.libraryLookup("kernel32", Arena.global())
    val getCp = linker.downcallHandle(
        kernel32.findOrThrow("GetConsoleOutputCP"),
        FunctionDescriptor.of(ValueLayout.JAVA_INT)
    )
    val setCp = linker.downcallHandle(
        kernel32.findOrThrow("SetConsoleOutputCP"),
        FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT)
    )

    val previous = getCp.invokeExact() as Int
    val switched = previous == 0 || previous == CP_UTF8 || (setCp.invokeExact(CP_UTF8) as Int) != 0

    if (switched && previous != 0 && previous != CP_UTF8) {
        Runtime.getRuntime().addShutdownHook(Thread {
            System.out.flush()
            runCatching { setCp.invokeExact(previous) as Int }
        })
    }

    if (switched) {
        System.out.flush()
        System.setOut(PrintStream(FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8))
    }

    switched
} catch (_: Throwable) {
    false
}
