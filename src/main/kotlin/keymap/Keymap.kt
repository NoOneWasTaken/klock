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

    fun conflictFor(action: String, code: Int): String? =
        bindings.entries.find { it.value.code == code && it.key != action }?.key

    fun rebindChar(action: String, code: Int) {
        bindings[action] = KeyBinding(code)
    }

    fun save(file: File) {
        file.parentFile?.mkdirs()
        val body = bindings.entries.joinToString("\n") { (action, binding) ->
            "$action=char:${binding.code}"
        }
        atomicWrite(file, body)
    }

    companion object {
        // Anything outside this never reaches resolveChar: readKey eats Tab/Esc, Main eats Ctrl+C.
        val BINDABLE_CODES = 32..126

        val KNOWN_ACTIONS = setOf("search", "addEntry", "editEntry", "copyPassword", "deleteEntry")
        val MOVEMENT_ACTIONS = setOf("moveUp", "moveDown", "moveLeft", "moveRight", "nextField", "prevField")

        fun default(): Keymap = Keymap(
            mutableMapOf(
                "search" to KeyBinding('/'.code),
                "addEntry" to KeyBinding('a'.code),
                "editEntry" to KeyBinding('e'.code),
                "copyPassword" to KeyBinding('c'.code),
                "deleteEntry" to KeyBinding('d'.code),
            )
        )

        fun defaultFileContents(): String {
            val header = """
                # klock keybinds
                #
                # Format: action=char:<decimal code point>. Anything after a '#' is a comment.
                # Delete a line to put that action back on its default.
                #
                # Movement is fixed and cannot be rebound: arrows, Tab, and Shift+Tab.
                # Neither can Enter, Esc, Ctrl+C, Ctrl+G, or Ctrl+F.
            """.trimIndent()

            val body = default().bindings.entries.joinToString("\n") { (action, binding) ->
                "$action=char:${binding.code}".padEnd(24) + "# ${binding.code.toChar()}"
            }

            return "$header\n\n$body\n"
        }

        fun load(file: File): Keymap {
            val map = default()
            if (!file.exists()) return map

            // Bindings named in the file, in the order they were named -- decides who wins a conflict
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