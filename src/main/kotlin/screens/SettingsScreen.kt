package noonewastaken.klock.screens

import dev.tamboui.text.*
import dev.tamboui.style.*
import dev.tamboui.layout.*
import dev.tamboui.terminal.*
import dev.tamboui.widgets.list.*
import dev.tamboui.widgets.block.*
import dev.tamboui.widgets.table.*
import dev.tamboui.widgets.paragraph.Paragraph

import noonewastaken.klock.KLOCK_VERSION
import noonewastaken.klock.ScreenResult
import noonewastaken.klock.keymap.*
import noonewastaken.klock.io.keybindsFile
import noonewastaken.klock.controllers.ConfigController

class SettingsScreen(private val configController: ConfigController, private val keymap: Keymap) {
    companion object {
        const val PREFERRED_HEIGHT = 10
        private val RESERVED_ACTIONS = setOf("openSettings", "help")
    }

    enum class Section(val label: String) {
        GENERAL("General"),
        SECURITY("Security"),
        KEYBINDS("Keybinds"),
        ABOUT("About")
    }

    // Sidebar Section
    private val sections = Section.entries
    private val sidebarState = ListState().apply { select(0) }
    private var sidebarFocused = true

    private val preferredOrder =
        listOf("addEntry", "editEntry", "deleteEntry", "copyPassword", "search", "openSettings", "help")
    private val keybindActions = Keymap.KNOWN_ACTIONS.sortedBy {
        preferredOrder.indexOf(it).let { i -> if (i == -1) preferredOrder.size else i }
    }
    private val keybindsTableState = TableState().apply { select(0) }
    private var awaitingRebind: String? = null

    private var statusMessage: String? = null
    private var statusIsError = false

    // General Section
    private val generalRowCount = 1
    private var focusIndex = 0
    private val autoLockOptions = configController.current().autoLockMinutes
        .let { current -> (listOf(1, 3, 5, 10, 15, 30) + if (current > 0) listOf(current) else emptyList()) }
        .distinct().sorted()
    private var autoLockIndex = autoLockOptions.indexOf(configController.current().autoLockMinutes)
        .let { if (it == -1) autoLockOptions.indexOf(5) else it } // fallback you never know

    private fun currentSection(): Section = sections[sidebarState.selected() ?: 0]

    fun render(frame: Frame, rect: Rect) {
        // A fixed 20-wide sidebar starves the content pane on a narrow terminal.
        val sidebarWidth = minOf(20, rect.size().width() / 3).coerceAtLeast(8)
        val layout = Layout.horizontal()
            .constraints(Constraint.length(sidebarWidth), Constraint.fill())
            .split(rect)

        renderSidebar(frame, layout[0])
        renderContent(frame, layout[1])
    }

    private fun renderSidebar(frame: Frame, rect: Rect) {
        val list = ListWidget.builder()
            .items(sections.map { ListItem.from(it.label).toSizedWidget() })
            .highlightStyle(if (sidebarFocused) Style.EMPTY.reversed() else Style.EMPTY.dim())
            .highlightSymbol("> ")
            .block(
                Block.builder()
                    .borders(Borders.ALL)
                    .borderType(BorderType.ROUNDED)
                    .borderStyle(Style.EMPTY.fg(if (sidebarFocused) Color.YELLOW else Color.DARK_GRAY))
                    .title("Settings")
                    .build()
            )
            .build()

        frame.renderStatefulWidget(list, rect, sidebarState)
    }

    private fun renderContent(frame: Frame, rect: Rect) {
        val outer = Block.builder()
            .borders(Borders.ALL)
            .borderType(BorderType.ROUNDED)
            .borderStyle(Style.EMPTY.fg(if (!sidebarFocused) Color.YELLOW else Color.DARK_GRAY))
            .title(currentSection().label)
            .build()

        frame.renderWidget(outer, rect)
        val full = outer.inner(rect)

        val inner = if (statusMessage != null && full.size().height() > 1) {
            val split = Layout.vertical()
                .constraints(Constraint.fill(), Constraint.length(1))
                .split(full)
            renderStatus(frame, split[1])
            split[0]
        } else full

        when (currentSection()) {
            Section.GENERAL -> renderGeneral(frame, inner)
            Section.SECURITY -> renderSecurity(frame, inner)
            Section.KEYBINDS -> renderKeybinds(frame, inner)
            Section.ABOUT -> renderAbout(frame, inner)
        }
    }

    private fun renderStatus(frame: Frame, rect: Rect) {
        val text = statusMessage ?: return
        val span = if (statusIsError) Span.raw("✗ $text").bold().red() else Span.raw(text).bold().yellow()
        frame.renderWidget(Paragraph.builder().text(Text.from(Line.from(span))).build(), rect)
    }

    private fun renderAbout(frame: Frame, rect: Rect) {
        val rows = listOf(
            "Author" to "NoOneWasTaken",
            "Source" to "github.com/NoOneWasTaken/klock",
            "Issues" to "github.com/NoOneWasTaken/klock/issues",
            "License" to "MIT",
        )

        val labelWidth = 9
        val stacked = rect.size().width() < labelWidth + rows.maxOf { it.second.length }

        val lines = mutableListOf<Line>()
        lines += Line.from(
            Span.raw("klock").bold().cyan(),
            Span.raw(" $KLOCK_VERSION").dim()
        )

        if (!stacked) {
            lines += Line.from(Span.raw("A keyboard-driven password manager for the terminal.").dim())
        }

        lines += Line.from(Span.raw(""))

        rows.forEach { (label, value) ->
            if (stacked) {
                lines += Line.from(Span.raw(label).dim())
                lines += Line.from(Span.raw("  $value"))
            } else {
                lines += Line.from(Span.raw(label.padEnd(labelWidth)).dim(), Span.raw(value))
            }
        }

        frame.renderWidget(Paragraph.builder().text(Text.from(*lines.toTypedArray())).build(), rect)
    }

    private fun renderSecurity(frame: Frame, rect: Rect) {
        val line = Line.from(Span.raw("> Change master password (coming soon)").bold().cyan())
        frame.renderWidget(Paragraph.builder().text(Text.from(line)).build(), rect)
    }

    private fun renderKeybinds(frame: Frame, rect: Rect) {
        val rows = keybindActions.map { action ->
            val binding = keymap.keyFor(action)
            val keyLabel = when {
                awaitingRebind == action -> "Press a key..."
                binding != null -> binding.code.toChar().toString()
                else -> "Unbound"
            }

            Row.from(actionLabel(action), keyLabel)
        }

        val keyColumnWidth = minOf(16, rect.size().width() / 3).coerceAtLeast(8)
        val table = Table.builder()
            .header(Row.from("ACTION", "KEY"))
            .rows(*rows.toTypedArray())
            .widths(Constraint.fill(), Constraint.length(keyColumnWidth))
            .highlightStyle(if (!sidebarFocused) Style.EMPTY.reversed() else Style.EMPTY.dim())
            .highlightSymbol("> ")
            .build()

        frame.renderStatefulWidget(table, rect, keybindsTableState)
    }

    private fun actionLabel(action: String): String = when (action) {
        "addEntry" -> "Add entry"
        "editEntry" -> "Edit entry"
        "deleteEntry" -> "Delete entry"
        "copyPassword" -> "Copy password"
        "search" -> "Search"
        "openSettings" -> "Settings"
        "help" -> "Help"
        else -> action
    }

    private fun renderGeneral(frame: Frame, rect: Rect) {
        val rowLayout = Layout.vertical()
            .constraints(Constraint.length(1), Constraint.fill())
            .split(rect)

        renderSettingRow(frame, rowLayout[0], "Auto-Lock after", "${autoLockOptions[autoLockIndex]}m", focusIndex == 0)
    }

    private fun renderSettingRow(frame: Frame, rect: Rect, label: String, value: String, focused: Boolean) {
        val gap = (rect.size().width() - label.length - value.length - 5).coerceAtLeast(1)
        val line = Line.from(
            Span.raw(label).let { if (focused) it.bold().yellow() else it },
            Span.raw(" ".repeat(gap)),
            Span.raw("[ $value ]").let { if (focused) it.bold().cyan() else it.dim() }
        )
        frame.renderWidget(Paragraph.builder().text(Text.from(line)).build(), rect)
    }

    fun reset() {
        awaitingRebind = null
        statusMessage = null
        statusIsError = false
    }

    fun handleInput(c: Int, backend: Backend): Pair<Boolean, ScreenResult> {
        val key = readKey(c, backend)
        if (key is Key.Ignored) return false to ScreenResult.None

        awaitingRebind?.let { action ->
            when {
                key is Key.Char && key.code in Keymap.BINDABLE_CODES -> applyRebind(action, key.code)
                key is Key.Escape -> awaitingRebind = null
                else -> {}
            }

            return true to ScreenResult.None
        }

        val hadStatus = statusMessage != null
        statusMessage = null

        if (key is Key.Escape) return true to ScreenResult.GoToList
        if (key is Key.Move) return handleMovement(key.movement)

        return when (c) {
            13 -> {
                if (!sidebarFocused && currentSection() == Section.KEYBINDS) {
                    val idx = keybindsTableState.selected() ?: 0
                    awaitingRebind = keybindActions.getOrNull(idx)
                }

                if (!sidebarFocused && currentSection() == Section.GENERAL) {
                    when (focusIndex) {
                        0 -> cycleAutoLock()
                    }
                }

                true to ScreenResult.None
            }

            else -> hadStatus to ScreenResult.None
        }
    }

    private fun handleMovement(movement: Movement): Pair<Boolean, ScreenResult> = when (movement) {
        Movement.UP, Movement.PREV_FIELD -> {
            if (sidebarFocused) sidebarState.selectPrevious()
            else if (currentSection() == Section.KEYBINDS) keybindsTableState.selectPrevious()
            else if (currentSection() == Section.GENERAL) focusIndex =
                (focusIndex - 1 + generalRowCount) % generalRowCount

            true to ScreenResult.None
        }

        Movement.DOWN, Movement.NEXT_FIELD -> {
            if (sidebarFocused) sidebarState.selectNext(sections.size)
            else if (currentSection() == Section.KEYBINDS) keybindsTableState.selectNext(keybindActions.size)
            else if (currentSection() == Section.GENERAL) focusIndex = (focusIndex + 1) % generalRowCount

            true to ScreenResult.None
        }

        Movement.RIGHT -> {
            sidebarFocused = false; true to ScreenResult.None
        }

        Movement.LEFT -> {
            sidebarFocused = true; true to ScreenResult.None
        }
    }

    private fun applyRebind(action: String, code: Int) {
        val previous = keymap.keyFor(action)?.code
        val holder = keymap.resolveChar(code)
        
        if (holder != null && holder != action && holder in RESERVED_ACTIONS && previous == null) {
            statusIsError = true
            statusMessage = "\"${actionLabel(holder)}\" can't be left unbound — pick another key."
            awaitingRebind = null
            return
        }

        val displaced = keymap.rebindChar(action, code)
        val swapTo = if (displaced != null && displaced in RESERVED_ACTIONS) previous else null
        if (displaced != null && swapTo != null) keymap.rebindChar(displaced, swapTo)

        if (keymap.save(keybindsFile)) {
            statusIsError = false
            statusMessage = displaced?.let {
                if (swapTo != null) "Note: \"${actionLabel(it)}\" moved to '${swapTo.toChar()}'."
                else "Note: \"${actionLabel(it)}\" was also using this key — it's now unbound."
            }
        } else {
            if (previous != null) keymap.rebindChar(action, previous) else keymap.unbind(action)
            displaced?.let { keymap.rebindChar(it, code) }

            statusIsError = true
            statusMessage = "Couldn't write keybinds.properties — check disk space/permissions and retry."
        }

        awaitingRebind = null
    }

    private fun cycleAutoLock() {
        val next = (autoLockIndex + 1) % autoLockOptions.size
        if (configController.setAutoLockMinutes(autoLockOptions[next])) {
            autoLockIndex = next
            statusMessage = null
        } else {
            statusIsError = true
            statusMessage = "Couldn't write config.json — auto-lock is unchanged."
        }
    }
}