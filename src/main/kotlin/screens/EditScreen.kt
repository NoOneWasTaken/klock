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
        val compact = rect.size().height() < FormLayout.FULL_HEIGHT
        val height = if (compact) FormLayout.COMPACT_HEIGHT else FormLayout.FULL_HEIGHT
        val modalRect = centeredRect(rect, FormLayout.WIDTH, height)

        val outerBlock = Block.builder()
            .borders(Borders.ALL)
            .borderType(BorderType.ROUNDED)
            .borderStyle(Style.EMPTY.fg(Color.GREEN))
            .title("Edit Entry")
            .build()

        frame.renderWidget(outerBlock, modalRect)

        val innerBlockArea = outerBlock.inner(modalRect)
        val rowHeight = if (compact) 1 else 3
        val fieldLayout = Layout.vertical()
            .constraints(
                Constraint.length(1),         // buffer   0
                Constraint.length(rowHeight), // title    1
                Constraint.length(rowHeight), // url      2
                Constraint.length(rowHeight), // username 3
                Constraint.length(rowHeight), // password 4
                Constraint.length(rowHeight), // remarks  5
                Constraint.fill(),            // error    6
            )
            .split(innerBlockArea)

        renderField(frame, fieldLayout[1], "Title", titleState, Field.TITLE, compact)
        renderField(frame, fieldLayout[2], "URL", urlState, Field.URL, compact)
        renderField(frame, fieldLayout[3], "Username", usernameState, Field.USERNAME, compact)
        renderField(frame, fieldLayout[4], "Password", passwordState, Field.PASSWORD, compact)
        renderField(frame, fieldLayout[5], "Remarks", remarksState, Field.REMARKS, compact)

        errorMessage?.let {
            val line = Line.from(Span.raw(it).bold().red()).centered()
            frame.renderWidget(Paragraph.builder().text(Text.from(line)).build(), fieldLayout[6])
        }
    }

    private fun renderField(
        frame: Frame,
        rect: Rect,
        label: String,
        state: TextInputState,
        field: Field,
        compact: Boolean
    ) = renderFormField(frame, rect, label, state, focusedField == field, field in validationErrors, compact)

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
