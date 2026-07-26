package noonewastaken.klock.keymap

import java.io.File
import noonewastaken.klock.io.atomicWrite

data class KeyBinding(val code: Int)

class Keymap private constructor(
    private val bindings: MutableMap<String, KeyBinding>
) {
    val warnings: List<String>
        field = mutableListOf<String>()

    fun resolveChar(code: Int): String? =
        bindings.entries.find { it.value.code == code }?.key

    fun keyFor(action: String): KeyBinding? = bindings[action]

    fun unbind(action: String) {
        bindings.remove(action)
    }

    fun rebindChar(action: String, code: Int): String? {
        val displaced = bindings.entries.find { it.value.code == code && it.key != action }?.key
        displaced?.let { bindings.remove(it) }
        bindings[action] = KeyBinding(code)
        return displaced
    }

    fun save(file: File): Boolean = try {
        file.parentFile?.mkdirs()
        atomicWrite(file, serialize())
        true
    } catch (_: Exception) {
        false
    }

    private fun serialize(): String {
        val body = KNOWN_ACTIONS.joinToString("\n") { action ->
            val binding = bindings[action]
            if (binding == null) "$action=none".padEnd(24) + "# unbound"
            else "$action=char:${binding.code}".padEnd(24) + "# ${binding.code.toChar()}"
        }

        return "$FILE_HEADER\n\n$body\n"
    }

    companion object {
        // Anything outside this never reaches resolveChar: readKey eats Tab/Esc, Main eats Ctrl+C.
        val BINDABLE_CODES = 32..126

        val KNOWN_ACTIONS =
            setOf("search", "addEntry", "editEntry", "openSettings", "copyPassword", "deleteEntry", "help")
        val MOVEMENT_ACTIONS = setOf("moveUp", "moveDown", "moveLeft", "moveRight", "nextField", "prevField")

        fun default(): Keymap = Keymap(
            mutableMapOf(
                "search" to KeyBinding('/'.code),
                "addEntry" to KeyBinding('a'.code),
                "editEntry" to KeyBinding('e'.code),
                "openSettings" to KeyBinding('s'.code),
                "copyPassword" to KeyBinding('c'.code),
                "deleteEntry" to KeyBinding('d'.code),
                "help" to KeyBinding('?'.code),
            )
        )

        private val FILE_HEADER = """
            # klock keybinds
            #
            # Format: action=char:<decimal code point>, or action=none to leave it unbound.
            # Anything after a '#' is a comment.
            # Delete a line to put that action back on its default.
            #
            # Movement is fixed and cannot be rebound: arrows, Tab, and Shift+Tab.
            # Neither can Enter, Esc, Ctrl+C, Ctrl+G, or Ctrl+F.
        """.trimIndent()

        fun defaultFileContents(): String = default().serialize()

        fun load(file: File): Keymap {
            val map = default()
            if (!file.exists()) return map

            val specified = mutableListOf<String>()

            file.readLines().forEachIndexed { index, rawLine ->
                val line = rawLine.trim()
                val lineNum = index + 1
                if (line.isEmpty() || line.startsWith("#")) return@forEachIndexed

                val eqIndex = line.indexOf('=')
                if (eqIndex == -1) {
                    map.warnings.add("keybinds.properties line $lineNum: missing '=', skipped (\"$line\")")
                    return@forEachIndexed
                }

                val action = line.substring(0, eqIndex).trim()
                val spec = line.substring(eqIndex + 1).substringBefore('#').trim()

                if (action in MOVEMENT_ACTIONS) {
                    map.warnings.add("keybinds.properties line $lineNum: \"$action\" is not rebindable — arrows and Tab are fixed")
                    return@forEachIndexed
                }

                if (action !in KNOWN_ACTIONS) {
                    map.warnings.add("keybinds.properties line $lineNum: unknown action \"$action\", skipped")
                    return@forEachIndexed
                }

                if (spec == "none") {
                    map.bindings.remove(action)
                    specified.remove(action)
                    return@forEachIndexed
                }

                val parts = spec.split(":")
                if (parts.size != 2 || parts[0] != "char") {
                    map.warnings.add("keybinds.properties line $lineNum: invalid binding \"$spec\" for \"$action\", skipped")
                    return@forEachIndexed
                }

                val code = parts[1].toIntOrNull()
                if (code == null) {
                    map.warnings.add("keybinds.properties line $lineNum: invalid key code \"${parts[1]}\" for \"$action\", skipped")
                    return@forEachIndexed
                }

                if (code !in BINDABLE_CODES) {
                    map.warnings.add("keybinds.properties line $lineNum: key code $code for \"$action\" is not a printable character (${BINDABLE_CODES.first}-${BINDABLE_CODES.last}), skipped — Enter, Esc, Tab and the Ctrl combinations are reserved")
                    return@forEachIndexed
                }

                map.bindings[action] = KeyBinding(code)
                specified.remove(action)
                specified.add(action)
            }

            val conflicts = map.bindings.entries.groupBy { it.value.code }.values.filter { it.size > 1 }
            conflicts.forEach { entries ->
                val code = entries.first().value.code
                val actions = entries.map { it.key }

                // Last one named in the file keeps the key; an untouched default ranks lowest at -1.
                val winner = actions.maxBy { specified.indexOf(it) }
                val losers = actions - winner

                losers.forEach { map.bindings.remove(it) }
                map.warnings.add(
                    "keybinds.properties conflict: key '${code.toChar()}' is bound to ${actions.joinToString(", ")} — " +
                            "keeping \"$winner\", leaving ${losers.joinToString(", ")} with no key"
                )
            }

            return map
        }
    }
}