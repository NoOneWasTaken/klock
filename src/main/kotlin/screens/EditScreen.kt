package noonewastaken.klock.screens

import dev.tamboui.terminal.*
import dev.tamboui.layout.*
import dev.tamboui.style.*
import dev.tamboui.text.*
import dev.tamboui.widgets.block.*
import dev.tamboui.widgets.input.*
import dev.tamboui.widgets.paragraph.Paragraph

import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

import noonewastaken.klock.ScreenResult
import noonewastaken.klock.controllers.VaultController
import noonewastaken.klock.io.generatePassword
import noonewastaken.klock.keymap.Key
import noonewastaken.klock.keymap.Movement
import noonewastaken.klock.keymap.readKey
import noonewastaken.klock.models.Entry

class EditScreen(private val controller: VaultController) {
    enum class Field { TITLE, URL, USERNAME, PASSWORD, REMARKS }

    private var existingEntry: Entry? = null

    private var focusedField = Field.TITLE
    private val titleState = TextInputState()
    private val urlState = TextInputState()
    private val usernameState = TextInputState()
    private val passwordState = TextInputState()
    private val remarksState = TextInputState()

    private var validationErrors = setOf<Field>()
    private var errorMessage: String? = null

    fun showError(message: String) {
        errorMessage = message
    }

    private fun nextField() {
        val fields = Field.entries
        val currentIndex = fields.indexOf(focusedField)
        focusedField = fields[(currentIndex + 1) % fields.size]
    }

    private fun previousField() {
        val fields = Field.entries
        val currentIndex = fields.indexOf(focusedField)
        focusedField = fields[(currentIndex - 1 + fields.size) % fields.size]
    }

    fun loadEntry(id: String) {
        val entry = controller.getEntryById(id) ?: return
        existingEntry = entry
        titleState.setText(entry.title)
        usernameState.setText(entry.username ?: "")
        urlState.setText(entry.url ?: "")
        passwordState.setText(entry.password)
        remarksState.setText(entry.remarks)
    }


    fun render(frame: Frame, rect: Rect) {
        val modalRect = centeredRect(rect, 60, 19)

        val outerBlock = Block.builder()
            .borders(Borders.ALL)
            .borderType(BorderType.ROUNDED)
            .borderStyle(Style.EMPTY.fg(Color.GREEN))
            .title("Edit Entry")
            .build()

        frame.renderWidget(outerBlock, modalRect)

        val innerBlockArea = outerBlock.inner(modalRect)
        val fieldLayout = Layout.vertical()
            .constraints(
                Constraint.length(1), // buffer   0
                Constraint.length(3), // title    1
                Constraint.length(3), // url      2
                Constraint.length(3), // username 3
                Constraint.length(3), // password 4
                Constraint.length(3), // remarks  5
                Constraint.length(1), // buffer   6
            )
            .split(innerBlockArea)

        renderTextInput(frame, fieldLayout[1], "Title", titleState, Field.TITLE)
        renderTextInput(frame, fieldLayout[2], "URL", urlState, Field.URL)
        renderTextInput(frame, fieldLayout[3], "Username", usernameState, Field.USERNAME)
        renderTextInput(frame, fieldLayout[4], "Password", passwordState, Field.PASSWORD)
        renderTextInput(frame, fieldLayout[5], "Remarks", remarksState, Field.REMARKS)

        errorMessage?.let {
            val line = Line.from(Span.raw(it).bold().red()).centered()
            frame.renderWidget(Paragraph.builder().text(Text.from(line)).build(), fieldLayout[6])
        }
    }

    private fun renderTextInput(frame: Frame, rect: Rect, label: String, state: TextInputState, field: Field) {
        val focused = focusedField == field
        val hasError = field in validationErrors

        val borderColor = when {
            hasError -> Color.RED
            focused -> Color.YELLOW
            else -> Color.DARK_GRAY
        }

        val input = TextInput.builder()
            .block(
                Block.builder()
                    .borders(Borders.ALL)
                    .borderType(BorderType.ROUNDED)
                    .borderStyle(Style.EMPTY.fg(borderColor))
                    .title(if (hasError) "$label (required)" else label)
                    .build()
            )
            .style(Style.EMPTY.fg(Color.WHITE))
            .cursorStyle(Style.EMPTY.rapidBlink())
            .build()

        if (focused) input.renderWithCursor(rect, frame.buffer(), state, frame)
        else frame.renderStatefulWidget(input, rect, state)
    }

    fun handleInput(c: Int, backend: Backend): Pair<Boolean, ScreenResult> {
        val inputState = when (focusedField) {
            Field.TITLE -> titleState
            Field.URL -> urlState
            Field.USERNAME -> usernameState
            Field.PASSWORD -> passwordState
            Field.REMARKS -> remarksState
        }

        when (val key = readKey(c, backend)) {
            is Key.Ignored -> return false to ScreenResult.None
            is Key.Escape -> return true to ScreenResult.GoToList
            is Key.Move -> return when (key.movement) {
                Movement.UP, Movement.PREV_FIELD -> {
                    previousField(); true to ScreenResult.None
                }

                Movement.DOWN, Movement.NEXT_FIELD -> {
                    nextField(); true to ScreenResult.None
                }

                Movement.LEFT -> {
                    inputState.moveCursorLeft(); true to ScreenResult.None
                }

                Movement.RIGHT -> {
                    inputState.moveCursorRight(); true to ScreenResult.None
                }
            }

            is Key.Char -> {}
        }

        // Regular key press
        return when (c) {
            // Ctrl+G
            7 -> {
                passwordState.setText(generatePassword())
                focusedField = Field.PASSWORD
                validationErrors = validationErrors - Field.PASSWORD
                errorMessage = null
                true to ScreenResult.None
            }

            127, 8 -> {
                inputState.deleteBackward(); true to ScreenResult.None
            }

            13 -> {
                val errors = mutableListOf<Field>()
                if (titleState.text().isBlank()) errors.add(Field.TITLE)
                if (passwordState.text().isBlank()) errors.add(Field.PASSWORD)

                if (errors.isNotEmpty()) {
                    validationErrors = errors.toSet()
                    true to ScreenResult.None
                } else {
                    validationErrors = emptySet()

                    val original = existingEntry ?: return true to ScreenResult.None

                    val entry = Entry(
                        id = original.id,
                        title = titleState.text(),
                        url = urlState.text().ifBlank { null },
                        username = usernameState.text().ifBlank { null },
                        password = passwordState.text(),
                        remarks = remarksState.text(),
                        createdAt = original.createdAt,
                        updatedAt = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
                    )

                    true to ScreenResult.EditEntry(entry.id, entry)
                }
            }

            else -> {
                if (c in 32..<127) {
                    inputState.insert(c.toChar())
                    validationErrors = validationErrors - focusedField
                    errorMessage = null
                    true to ScreenResult.None
                } else false to ScreenResult.None
            }
        }
    }

    fun reset() {
        existingEntry = null
        titleState.clear(); usernameState.clear(); urlState.clear()
        passwordState.clear(); remarksState.clear()
        focusedField = Field.TITLE
        validationErrors = emptySet()
        errorMessage = null
    }
}
