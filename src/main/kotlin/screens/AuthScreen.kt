package noonewastaken.klock.screens

import dev.tamboui.terminal.*
import dev.tamboui.layout.*
import dev.tamboui.style.*
import dev.tamboui.text.*
import dev.tamboui.widgets.block.*
import dev.tamboui.widgets.input.*
import dev.tamboui.widgets.paragraph.Paragraph
import kotlinx.coroutines.runBlocking

import noonewastaken.klock.ScreenResult
import noonewastaken.klock.controllers.ConfigController
import noonewastaken.klock.controllers.VaultController
import noonewastaken.klock.keymap.Key
import noonewastaken.klock.keymap.readKey

class AuthScreen(private val controller: VaultController, private val configController: ConfigController) {
    companion object {
        const val HEIGHT = 11
    }

    private val passwordState = TextInputState()
    private val maskedPasswordState = TextInputState()

    private var hintRevealed = false

    private var errorMessage: String? = null

    fun render(frame: Frame, rect: Rect) {
        val modalRect = centeredRect(rect, 60, HEIGHT)

        val outerBlock = Block.builder()
            .borders(Borders.ALL)
            .borderType(BorderType.ROUNDED)
            .borderStyle(Style.EMPTY.fg(Color.CYAN))
            .title("Unlock Klock")
            .build()

        frame.renderWidget(outerBlock, modalRect)

        val innerArea = outerBlock.inner(modalRect)
        val fieldLayout = Layout.vertical()
            .constraints(
                Constraint.length(1), // space
                Constraint.length(3), // input
                Constraint.length(1), // space
                Constraint.length(1), // hint
                Constraint.length(1), // space
                Constraint.length(1), // footer/error
            )
            .split(innerArea)

        val input = TextInput.builder()
            .block(
                Block.builder()
                    .borders(Borders.ALL)
                    .borderType(BorderType.ROUNDED)
                    .borderStyle(Style.EMPTY.fg(if (errorMessage != null) Color.RED else Color.YELLOW))
                    .title("Master Password")
                    .build()
            )
            .style(Style.EMPTY.fg(Color.WHITE))
            .cursorStyle(Style.EMPTY.rapidBlink())
            .build()

        input.renderWithCursor(fieldLayout[1], frame.buffer(), maskedPasswordState, frame)

        val hint = configController.current().masterPasswordHint
        if (hint != null) {
            val hintText = if (hintRevealed) hint else "[HIDDEN]"
            val hintLine = Line.from(
                Span.raw("Hint: ").dim(),
                Span.raw(hintText).italic()
            ).centered()
            frame.renderWidget(Paragraph.builder().text(Text.from(hintLine)).build(), fieldLayout[3])
        }

        val footer = errorMessage?.let {
            Line.from(Span.raw(it).bold().red())
        } ?: run {
            val spans = mutableListOf(Span.raw("Enter").bold().yellow(), Span.raw(" Unlock").dim())
            if (hint != null) {
                spans += listOf(Span.raw("  Ctrl+F").bold().yellow(), Span.raw(" Reveal hint").dim())
            }
            Line.from(*spans.toTypedArray())
        }

        frame.renderWidget(Paragraph.builder().text(Text.from(footer.centered())).build(), fieldLayout[5])
    }

    fun handleInput(c: Int, backend: Backend): Pair<Boolean, ScreenResult> {
        when (readKey(c, backend)) {
            is Key.Move, is Key.Ignored -> return false to ScreenResult.None
            is Key.Escape -> return true to ScreenResult.None
            is Key.Char -> {}
        }

        return when (c) {
            6 -> {
                hintRevealed = !hintRevealed; true to ScreenResult.None
            }

            127, 8 -> {
                passwordState.deleteBackward()
                maskedPasswordState.deleteBackward()
                true to ScreenResult.None
            }

            13 -> {
                val password = passwordState.text()
                if (password.isBlank()) {
                    errorMessage = "Enter your master password"
                    return true to ScreenResult.None
                }

                val success = runBlocking { controller.unlock(password.toCharArray()) }
                if (success) {
                    reset()
                    true to ScreenResult.UnlockSuccess
                } else {
                    errorMessage = "Incorrect password"
                    passwordState.clear()
                    maskedPasswordState.clear()
                    true to ScreenResult.None
                }
            }

            else -> {
                if (c in 32..<127) {
                    passwordState.insert(c.toChar())
                    maskedPasswordState.insert("*")
                    errorMessage = null
                    true to ScreenResult.None
                } else false to ScreenResult.None
            }
        }
    }

    private fun reset() {
        passwordState.clear()
        maskedPasswordState.clear()
        errorMessage = null
        hintRevealed = false
    }
}