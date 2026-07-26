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
import noonewastaken.klock.controllers.VaultController
import noonewastaken.klock.keymap.Key
import noonewastaken.klock.keymap.Movement
import noonewastaken.klock.keymap.readKey

class SetupScreen(private val controller: VaultController) {
    companion object {
        const val HEIGHT = 12
    }

    enum class Field { PASSWORD, CONFIRM }

    private var focusedField = Field.PASSWORD
    private val passwordState = TextInputState()
    private val maskedPasswordState = TextInputState()
    private val confirmState = TextInputState()
    private val maskedConfirmState = TextInputState()

    private var errorMessage: String? = null

    fun render(frame: Frame, rect: Rect) {
        val modalRect = centeredRect(rect, 60, HEIGHT)

        val outerBlock = Block.builder()
            .borders(Borders.ALL)
            .borderType(BorderType.ROUNDED)
            .borderStyle(Style.EMPTY.fg(Color.CYAN))
            .title("Set Master Password")
            .build()

        frame.renderWidget(outerBlock, modalRect)

        val innerArea = outerBlock.inner(modalRect)
        val fieldLayout = Layout.vertical()
            .constraints(
                Constraint.length(1), // buffer
                Constraint.length(3), // password
                Constraint.length(3), // confirm
                Constraint.length(1), // buffer
                Constraint.length(2), // error/hint text
            )
            .split(innerArea)

        renderTextInput(frame, fieldLayout[1], "Master Password", maskedPasswordState, Field.PASSWORD)
        renderTextInput(frame, fieldLayout[2], "Confirm Password", maskedConfirmState, Field.CONFIRM)

        val hint = errorMessage?.let {
            Line.from(Span.raw(it).bold().red()).centered()
        } ?: Line.from(
            Span.raw("Tab").bold().yellow(), Span.raw(" Switch  ").dim(),
            Span.raw("Enter").bold().yellow(), Span.raw(" Confirm").dim()
        ).centered()

        val hintParagraph = Paragraph.builder().text(Text.from(hint)).build()
        frame.renderWidget(hintParagraph, fieldLayout[4])
    }

    private fun renderTextInput(frame: Frame, rect: Rect, label: String, state: TextInputState, field: Field) {
        val focused = focusedField == field
        val input = TextInput.builder()
            .block(
                Block.builder()
                    .borders(Borders.ALL)
                    .borderType(BorderType.ROUNDED)
                    .borderStyle(Style.EMPTY.fg(if (focused) Color.YELLOW else Color.DARK_GRAY))
                    .title(label)
                    .build()
            )
            .style(Style.EMPTY.fg(Color.WHITE))
            .cursorStyle(Style.EMPTY.rapidBlink())
            .build()

        if (focused) input.renderWithCursor(rect, frame.buffer(), state, frame)
        else frame.renderStatefulWidget(input, rect, state)
    }

    fun handleInput(c: Int, backend: Backend): Pair<Boolean, ScreenResult> {
        when (val key = readKey(c, backend)) {
            is Key.Ignored -> return false to ScreenResult.None
            is Key.Escape -> return true to ScreenResult.None
            is Key.Move -> return when (key.movement) {
                Movement.LEFT, Movement.RIGHT -> false to ScreenResult.None
                else -> {
                    toggleField(); true to ScreenResult.None
                }
            }

            is Key.Char -> {}
        }

        return when (c) {
            127, 8 -> {
                if (focusedField == Field.PASSWORD) {
                    passwordState.deleteBackward()
                    maskedPasswordState.deleteBackward()
                } else {
                    confirmState.deleteBackward()
                    maskedConfirmState.deleteBackward()
                }
                true to ScreenResult.None
            }

            13 -> {
                val pass = passwordState.text()
                val confirm = confirmState.text()

                when {
                    pass.isBlank() -> {
                        errorMessage = "Password cannot be empty"
                        true to ScreenResult.None
                    }

                    pass.length < 8 -> {
                        errorMessage = "Password must be at least 8 characters"
                        true to ScreenResult.None
                    }

                    pass != confirm -> {
                        errorMessage = "Passwords do not match"
                        true to ScreenResult.None
                    }

                    else -> {
                        errorMessage = null
                        val success = runBlocking { controller.setup(pass.toCharArray()) }
                        if (success) {
                            reset()
                            true to ScreenResult.SetupSuccess
                        } else {
                            errorMessage = "Setup failed, try again"
                            true to ScreenResult.None
                        }
                    }
                }
            }

            else -> {
                if (c in 32..<127) {
                    if (focusedField == Field.PASSWORD) {
                        passwordState.insert(c.toChar())
                        maskedPasswordState.insert("*")
                    } else {
                        confirmState.insert(c.toChar())
                        maskedConfirmState.insert("*")
                    }
                    errorMessage = null
                    true to ScreenResult.None
                } else false to ScreenResult.None
            }
        }
    }

    private fun toggleField() {
        focusedField = if (focusedField == Field.PASSWORD) Field.CONFIRM else Field.PASSWORD
    }

    private fun reset() {
        passwordState.clear(); maskedPasswordState.clear()
        confirmState.clear(); maskedConfirmState.clear()
        focusedField = Field.PASSWORD
        errorMessage = null
    }
}