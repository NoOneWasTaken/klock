package noonewastaken.klock.screens

import dev.tamboui.terminal.*
import dev.tamboui.layout.*
import dev.tamboui.style.*
import dev.tamboui.text.*
import dev.tamboui.widgets.block.*
import dev.tamboui.widgets.input.*
import dev.tamboui.widgets.list.*
import dev.tamboui.widgets.paragraph.Paragraph

import noonewastaken.klock.ScreenResult
import noonewastaken.klock.controllers.VaultController
import noonewastaken.klock.io.copyToClipboard
import noonewastaken.klock.io.fuzzyMatch
import noonewastaken.klock.keymap.*
import noonewastaken.klock.models.*

class ListScreen(private val controller: VaultController, private val keymap: Keymap) {
    companion object {
        const val PREFERRED_HEIGHT = 8
    }

    private val listState = ListState().apply { selectFirst() }
    private var helpVisible = false

    private var searchActive = false
    private val searchState = TextInputState()

    private var deleteConfirmActive = false
    private var pendingDeleteId: String? = null

    private var passwordCopyTry = false
    private var passwordCopyStatus = false
    private var passwordCopyExpiresAt = 0L
    private var copiedField: CopyableFields? = null
    private var copyErrorMessage: String? = null

    fun render(
        frame: Frame,
        layout: MutableList<Rect>,
    ) {
        if (passwordCopyTry && System.currentTimeMillis() >= passwordCopyExpiresAt) {
            passwordCopyTry = false
        }


        renderBody(frame, layout[1])
        if (helpVisible) renderHelpOverlay(frame, frame.area(), keymap)

        when {
            searchActive -> renderSearch(frame, layout[2], searchState)
            deleteConfirmActive -> renderDeleteConfirm(frame, layout[2])
            passwordCopyTry -> {
                if (passwordCopyStatus) {
                    val label = if (copiedField == CopyableFields.USERNAME) "Username" else "Password"
                    renderFooter(
                        frame,
                        layout[2],
                        Line.from(Span.raw("✓ $label copied to clipboard").bold().green()).centered()
                    )
                } else {
                    val msg = copyErrorMessage ?: "Failed to copy to clipboard"
                    renderFooter(
                        frame,
                        layout[2],
                        Line.from(Span.raw("✗ $msg").bold().red()).centered()
                    )
                }
            }

            else -> renderFooter(
                frame,
                layout[2],
                listScreenFooter(keymap, layout[2].size().width(), searchState.text().isNotEmpty())
            )
        }
    }

    fun reset() {
        helpVisible = false
        deleteConfirmActive = false
        pendingDeleteId = null
        searchActive = false
        searchState.clear()
        listState.selectFirst()
        passwordCopyTry = false
    }

    fun handleInput(c: Int, backend: Backend): Pair<Boolean, ScreenResult> {
        val key = readKey(c, backend)
        if (key is Key.Ignored) return false to ScreenResult.None

        if (helpVisible) {
            helpVisible = false
            return true to ScreenResult.None
        }

        if (deleteConfirmActive) {
            return when {
                key is Key.Char && key.code == 'y'.code -> {
                    deleteConfirmActive = false
                    val id = pendingDeleteId!!
                    pendingDeleteId = null
                    true to ScreenResult.DeleteEntry(id)
                }

                key is Key.Escape || (key is Key.Char && key.code == 'n'.code) -> {
                    deleteConfirmActive = false
                    pendingDeleteId = null
                    true to ScreenResult.None
                }

                else -> false to ScreenResult.None
            }
        }

        if (key is Key.Move) return handleMovement(key.movement)

        if (searchActive) {
            if (key is Key.Escape) {
                searchActive = false
                searchState.clear()
                return true to ScreenResult.None
            }
            return handleSearchInput(c)
        }

        if (key is Key.Escape) {
            if (searchState.text().isNotEmpty()) {
                searchState.clear()
                listState.selectFirst()
                return true to ScreenResult.None
            }
            return false to ScreenResult.None
        }

        // For regular key presses
        return when (keymap.resolveChar(c)) {
            "search" -> {
                searchActive = true; true to ScreenResult.None
            }

            "addEntry" -> true to ScreenResult.GoToAdd

            "editEntry" -> {
                val id = filteredEntities().getOrNull(listState.selected() ?: -1)?.id
                if (id != null) true to ScreenResult.GoToEdit(id)
                else true to ScreenResult.None
            }

            "openSettings" -> true to ScreenResult.GoToSettings

            "help" -> {
                helpVisible = true; true to ScreenResult.None
            }

            "copyPassword" -> {
                val id = filteredEntities().getOrNull(listState.selected() ?: -1)?.id
                val field = controller.defaultCopyField()
                copiedField = field
                val value = if (id != null) controller.getCopyValue(id) else null
                val label = if (field == CopyableFields.USERNAME) "username" else "password"

                if (value.isNullOrEmpty()) {
                    copyErrorMessage = "No $label to copy"
                    passwordCopyStatus = false
                } else {
                    try {
                        copyToClipboard(value)
                        passwordCopyStatus = true
                    } catch (e: Exception) {
                        copyErrorMessage = e.message ?: "Failed to copy $label to clipboard"
                        passwordCopyStatus = false
                    }
                }

                passwordCopyTry = true
                passwordCopyExpiresAt = System.currentTimeMillis() + 2000L
                true to ScreenResult.None
            }

            "deleteEntry" -> {
                pendingDeleteId = filteredEntities().getOrNull(listState.selected() ?: -1)?.id
                if (pendingDeleteId != null) deleteConfirmActive = true
                true to ScreenResult.None
            }

            else -> false to ScreenResult.None
        }
    }

    private fun handleMovement(movement: Movement): Pair<Boolean, ScreenResult> = when (movement) {
        Movement.UP, Movement.PREV_FIELD -> {
            listState.selectPrevious(); true to ScreenResult.None
        }

        Movement.DOWN, Movement.NEXT_FIELD -> {
            listState.selectNext(filteredEntities().size); true to ScreenResult.None
        }

        Movement.LEFT -> {
            if (searchActive) {
                searchState.moveCursorLeft(); true to ScreenResult.None
            } else false to ScreenResult.None
        }

        Movement.RIGHT -> {
            if (searchActive) {
                searchState.moveCursorRight(); true to ScreenResult.None
            } else false to ScreenResult.None
        }
    }

    private fun handleSearchInput(c: Int): Pair<Boolean, ScreenResult> {
        return when (c) {
            13 -> {
                searchActive = false; true to ScreenResult.None
            }

            127, 8 -> {
                searchState.deleteBackward(); true to ScreenResult.None
            }

            else -> {
                if (c in 32..<127) {
                    searchState.insert(c.toChar())
                    true to ScreenResult.None
                } else false to ScreenResult.None
            }
        }
    }

    fun renderBody(frame: Frame, rect: Rect) {
        val ascii = """
              _ 
             | |
             | |
             | |
             |_|
             (_)
        """.trimIndent()

        val lines = ascii.lines().map {
            Line.from(Span.raw(it).yellow().bold()).centered()
        }

        val emptyStateParagraph = Paragraph.builder()
            .text(
                Text.from(
                    *lines.toTypedArray(),
                    Line.from(Span.raw(" ")).centered(),
                    Line.from(
                        Span.raw("No entries found. Press ").dim(),
                        Span.raw("a").yellow().bold(),
                        Span.raw(" to add one.").dim()
                    ).centered()
                )
            )
            .block(
                Block.builder()
                    .borders(Borders.ALL)
                    .borderType(BorderType.ROUNDED)
                    .borderStyle(Style.EMPTY.fg(Color.GREEN))
                    .build()
            )
            .alignment(Alignment.CENTER)
            .build()

        val entries = filteredEntities()
        val availableWidth = (rect.size().width() - 6).coerceAtLeast(10)

        val list = ListWidget.builder()
            .items(
                entries.map {
                    val label = "${it.title} ${if (it.username?.isNotEmpty() ?: false) "- ${it.username}" else ""}"
                    ListItem.from(truncateLabel(label, availableWidth)).toSizedWidget()
                }
            )
            .highlightStyle(Style.EMPTY.reversed())
            .highlightSymbol(">> ")
            .block(
                Block.builder()
                    .borders(Borders.ALL)
                    .borderType(BorderType.ROUNDED)
                    .borderStyle(Style.EMPTY.fg(Color.GREEN))
                    .build()
            )
            .build()

        if (!filteredEntities().isEmpty()) frame.renderStatefulWidget(
            list,
            rect,
            listState
        ) else frame.renderWidget(
            emptyStateParagraph,
            rect
        )
    }

    private fun truncateLabel(text: String, maxWidth: Int): String {
        if (text.length <= maxWidth) return text
        if (maxWidth <= 3) return text.take(maxWidth)
        return text.take(maxWidth - 3) + "..."
    }

    fun renderSearch(frame: Frame, rect: Rect, searchState: TextInputState) {
        val searchField = TextInput.builder()
            .block(
                Block.builder()
                    .borders(Borders.ALL)
                    .borderType(BorderType.ROUNDED)
                    .borderStyle(Style.EMPTY.fg(Color.YELLOW))
                    .title(
                        Title.from(
                            Line.from(
                                Span.raw("Search ")
                            )
                        )
                    )
                    .build()
            )
            .style(Style.EMPTY.fg(Color.WHITE))
            .cursorStyle(Style.EMPTY.reversed())
            .placeholder("Search here...")
            .placeholderStyle(Style.EMPTY.dim().italic())
            .build()

        searchField.renderWithCursor(rect, frame.buffer(), searchState, frame)
    }

    private fun filteredEntities(): List<Entry> {
        val search = searchState.text()
        if (search.isBlank()) return controller.entries()

        return controller.entries().filter { it ->
            fuzzyMatch(search, it.title) || fuzzyMatch(search, it.username ?: "")
        }
    }
}