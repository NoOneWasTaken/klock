package noonewastaken.klock.keymap

import dev.tamboui.terminal.Backend

enum class Movement { UP, DOWN, LEFT, RIGHT, NEXT_FIELD, PREV_FIELD }

sealed class Key {
    data class Move(val movement: Movement) : Key()
    data class Char(val code: Int) : Key()
    object Escape : Key()
    object Ignored : Key()
}

fun readKey(c: Int, backend: Backend): Key {
    if (c == 9) return Key.Move(Movement.NEXT_FIELD) // Tab
    if (c != 27) return Key.Char(c)

    val next = backend.read(150)
    if (next != 91 && next != 79) return Key.Escape // CSI/SS3 never started, so it was a bare Esc

    return when (val code = backend.read(150)) {
        65 -> Key.Move(Movement.UP)
        66 -> Key.Move(Movement.DOWN)
        67 -> Key.Move(Movement.RIGHT)
        68 -> Key.Move(Movement.LEFT)
        90 -> Key.Move(Movement.PREV_FIELD) // Shift+Tab
        else -> {
            drain(backend, code)
            Key.Ignored
        }
    }
}

private fun drain(backend: Backend, first: Int) {
    var c = first
    while (c != -1 && c != -2 && c !in 64..126) {
        c = backend.read(50)
    }
}
