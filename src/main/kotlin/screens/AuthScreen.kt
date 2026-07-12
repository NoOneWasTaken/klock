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
import noonewastaken.klock.VaultController

class AuthScreen(private val controller: VaultController) {
    private val passwordState = TextInputState()
    private val maskedPasswordState = TextInputState()

    private var errorMessage: String? = null

    fun render(frame: Frame, rect: Rect) {
        val modalRect = centeredRect(rect, 60, 10)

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
                Constraint.length(1),
                Constraint.length(3), // password field
                Constraint.length(1),
                Constraint.length(2), // error/hint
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

        val hint = errorMessage?.let {
            Line.from(Span.raw(it).bold().red()).centered()
        } ?: Line.from(Span.raw("Enter").bold().yellow(), Span.raw(" Unlock").dim()).centered()

        val hintParagraph = Paragraph.builder().text(Text.from(hint)).build()
        frame.renderWidget(hintParagraph, fieldLayout[3])
    }

    fun handleInput(c: Int, backend: Backend): Pair<Boolean, ScreenResult> {
        if (c == 27) {
            backend.read(150) // drain any escape sequence, nothing actionable here
            return true to ScreenResult.None
        }

        return when (c) {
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
    }
}