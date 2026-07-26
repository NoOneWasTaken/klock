package noonewastaken.klock.screens

import dev.tamboui.layout.*
import dev.tamboui.style.Color
import dev.tamboui.style.Style
import dev.tamboui.terminal.*
import dev.tamboui.text.Line
import dev.tamboui.text.Span
import dev.tamboui.text.Text
import dev.tamboui.widgets.block.Block
import dev.tamboui.widgets.block.BorderType
import dev.tamboui.widgets.block.Borders
import dev.tamboui.widgets.input.*
import dev.tamboui.widgets.paragraph.Paragraph
import noonewastaken.klock.controllers.ConfigController
import noonewastaken.klock.keymap.Key
import noonewastaken.klock.keymap.Movement
import noonewastaken.klock.keymap.readKey

import noonewastaken.klock.ScreenResult

class SetupHintScreen(private val configController: ConfigController) {
    companion object {
        const val HEIGHT = 9
    }

    private val hintState = TextInputState()

    private var errorMessage: String? = null

    fun render(frame: Frame, rect: Rect) {
        val modalRect = centeredRect(rect, 60, HEIGHT)

        val outerBlock = Block.builder()
            .borders(Borders.ALL)
            .borderType(BorderType.ROUNDED)
            .borderStyle(Style.EMPTY.fg(Color.CYAN))
            .title("Set Master Password Hint")
            .build()

        frame.renderWidget(outerBlock, modalRect)

        val innerArea = outerBlock.inner(modalRect)
        val fieldLayout = Layout.vertical()
            .constraints(
                Constraint.length(1), // buffer
                Constraint.length(3), // hint input
                Constraint.length(1), // buffer
                Constraint.length(2), // hint text / footer
            )
            .split(innerArea)

        renderTextInput(frame, fieldLayout[1], "Password Hint (optional)", hintState)

        val helperLine = errorMessage?.let { Line.from(Span.raw("✗ $it").bold().red()).centered() }
            ?: Line.from(
                Span.raw("Keep it short and memorable -- never the password itself.").dim().italic()
            ).centered()

        val footerLine = Line.from(
            Span.raw("Enter").bold().yellow(), Span.raw(" Save  ").dim(),
            Span.raw("Esc").bold().yellow(), Span.raw(" Skip").dim(),
        ).centered()

        val hintParagraph = Paragraph.builder()
            .text(Text.from(helperLine, footerLine))
            .build()

        frame.renderWidget(hintParagraph, fieldLayout[3])
    }

    private fun renderTextInput(frame: Frame, rect: Rect, label: String, state: TextInputState) {
        val input = TextInput.builder()
            .block(
                Block.builder()
                    .borders(Borders.ALL)
                    .borderType(BorderType.ROUNDED)
                    .borderStyle(Style.EMPTY.fg(Color.YELLOW))
                    .title(label)
                    .build()
            )
            .style(Style.EMPTY.fg(Color.WHITE))
            .cursorStyle(Style.EMPTY.rapidBlink())
            .build()

        input.renderWithCursor(rect, frame.buffer(), state, frame)
    }

    fun handleInput(c: Int, backend: Backend): Pair<Boolean, ScreenResult> {
        when (val key = readKey(c, backend)) {
            is Key.Ignored -> return false to ScreenResult.None
            is Key.Escape -> return true to ScreenResult.HintSaved
            is Key.Move -> return when (key.movement) {
                Movement.LEFT -> {
                    hintState.moveCursorLeft(); true to ScreenResult.None
                }

                Movement.RIGHT -> {
                    hintState.moveCursorRight(); true to ScreenResult.None
                }

                else -> false to ScreenResult.None
            }

            is Key.Char -> {}
        }

        return when (c) {
            13 -> {
                if (configController.setMasterPasswordHint(hintState.text().ifBlank { null })) {
                    true to ScreenResult.HintSaved
                } else {
                    errorMessage = "Couldn't write config -- hint not saved."
                    true to ScreenResult.None
                }
            }

            127, 8 -> {
                hintState.deleteBackward(); true to ScreenResult.None
            }

            else -> {
                if (c in 32..<127) {
                    hintState.insert(c.toChar()); true to ScreenResult.None
                } else false to ScreenResult.None
            }
        }
    }

}