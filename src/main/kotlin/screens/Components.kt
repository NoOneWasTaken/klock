package noonewastaken.klock.screens

import dev.tamboui.layout.*
import dev.tamboui.style.*
import dev.tamboui.text.*
import dev.tamboui.widgets.Clear
import dev.tamboui.widgets.block.*
import dev.tamboui.widgets.input.*
import dev.tamboui.terminal.Frame
import dev.tamboui.widgets.paragraph.Paragraph

import noonewastaken.klock.keymap.Keymap

const val HEADER_FULL_ROWS = 6
const val HEADER_COMPACT_ROWS = 1
const val FOOTER_ROWS = 3

object FormLayout {
    const val WIDTH = 60
    const val FULL_HEIGHT = 19
    const val COMPACT_HEIGHT = 10
}

fun centeredRect(area: Rect, width: Int, height: Int): Rect {
    val w = minOf(width, area.size().width())
    val h = minOf(height, area.size().height())
    val x = area.position().x() + (area.size().width() - w) / 2
    val y = area.position().y() + (area.size().height() - h) / 2
    return Rect.of(Position(x, y), Size(w, h))
}

fun renderTooSmall(frame: Frame, area: Rect, minWidth: Int, minHeight: Int) {
    val lines = Text.from(
        Line.from(Span.raw("Terminal too small").bold().red()).centered(),
        Line.from(Span.raw(" ")).centered(),
        Line.from(Span.raw("Need at least ${minWidth}x${minHeight}").dim()).centered(),
        Line.from(Span.raw("Current: ${area.size().width()}x${area.size().height()}").dim()).centered(),
        Line.from(Span.raw(" ")).centered(),
        Line.from(Span.raw("Resize your terminal.").dim()).centered()
    )

    val paragraph = Paragraph.builder()
        .text(lines)
        .alignment(Alignment.CENTER)
        .build()

    frame.renderWidget(paragraph, area)
}

fun renderHeader(frame: Frame, rect: Rect) {
    if (rect.size().height() < HEADER_FULL_ROWS) {
        val line = Line.from(
            Span.raw("KLOCK").cyan().bold(),
            Span.raw(" — Password Manager").dim()
        ).centered()

        frame.renderWidget(Paragraph.builder().text(Text.from(line)).build(), rect)
        return
    }

    val ascii = """
              _  ___     ___   ____ _  __
             | |/ / |   / _ \ / ___| |/ /
             | ' /| |  | | | | |   | ' / 
             | . \| |__| |_| | |___| . \ 
             |_|\_\_____\___/ \____|_|\_\
        """.trimIndent()

    val lines = ascii.lines().map {
        Line.from(Span.raw(it).cyan().bold()).centered()
    }

    val headerParagraph = Paragraph.builder()
        .text(
            Text.from(
                *lines.toTypedArray(),
                Line.from(Span.raw("Password Manager").dim()).centered().underlined()
            )
        )
        .alignment(Alignment.CENTER)
        .build()


    frame.renderWidget(headerParagraph, rect)
}

fun renderFooter(frame: Frame, rect: Rect, helpLine: Line) {
    val footerParagraph = Paragraph.builder()
        .text(Text.from(helpLine))
        .block(
            Block.builder()
                .borders(Borders.ALL)
                .borderType(BorderType.ROUNDED)
                .borderStyle(Style.EMPTY.fg(Color.DARK_GRAY))
                .build()
        )
        .build()

    frame.renderWidget(footerParagraph, rect)
}

fun renderDeleteConfirm(frame: Frame, rect: Rect) {
    val line = Line.from(
        Span.raw("Delete this entry?  ").bold().red(),
        Span.raw("y").bold().yellow(), Span.raw(" Yes  ").dim(),
        Span.raw("n").bold().yellow(), Span.raw(" / Esc  No").dim(),
    ).centered()

    val paragraph = Paragraph.builder()
        .text(Text.from(line))
        .block(
            Block.builder()
                .borders(Borders.ALL)
                .borderType(BorderType.ROUNDED)
                .borderStyle(Style.EMPTY.fg(Color.RED))
                .build()
        )
        .build()

    frame.renderWidget(paragraph, rect)
}

fun renderFormField(
    frame: Frame,
    rect: Rect,
    label: String,
    state: TextInputState,
    focused: Boolean,
    hasError: Boolean,
    compact: Boolean
) {
    val color = when {
        hasError -> Color.RED
        focused -> Color.YELLOW
        else -> Color.DARK_GRAY
    }

    if (!compact) {
        val input = TextInput.builder()
            .block(
                Block.builder()
                    .borders(Borders.ALL)
                    .borderType(BorderType.ROUNDED)
                    .borderStyle(Style.EMPTY.fg(color))
                    .title(if (hasError) "$label (required)" else label)
                    .build()
            )
            .style(Style.EMPTY.fg(Color.WHITE))
            .cursorStyle(Style.EMPTY.rapidBlink())
            .build()

        if (focused) input.renderWithCursor(rect, frame.buffer(), state, frame)
        else frame.renderStatefulWidget(input, rect, state)
        return
    }

    val columns = Layout.horizontal()
        .constraints(Constraint.length(12), Constraint.fill())
        .split(rect)

    val marker = if (focused) "> " else "  "
    val labelSpan = Span.raw("$marker$label").fg(color).let { if (focused || hasError) it.bold() else it }
    frame.renderWidget(Paragraph.builder().text(Text.from(Line.from(labelSpan))).build(), columns[0])

    val input = TextInput.builder()
        .style(Style.EMPTY.fg(Color.WHITE))
        .cursorStyle(Style.EMPTY.rapidBlink())
        .build()

    if (focused) input.renderWithCursor(columns[1], frame.buffer(), state, frame)
    else frame.renderStatefulWidget(input, columns[1], state)
}

private fun keyLabel(keymap: Keymap, action: String): String {
    val code = keymap.keyFor(action)?.code ?: return "-"
    return if (code in Keymap.BINDABLE_CODES) code.toChar().toString() else "?"
}

private fun keySpan(keymap: Keymap, action: String, color: Color = Color.YELLOW): Span =
    Span.raw(keyLabel(keymap, action)).bold().fg(color)

private fun firstFitting(width: Int, candidates: List<() -> Line>): Line {
    val available = (width - 2).coerceAtLeast(0) // the footer block's borders
    candidates.forEach { build ->
        val line = build()
        if (line.width() <= available) return line
    }

    return candidates.last()()
}

private fun fullListFooter(keymap: Keymap, searchActive: Boolean): Line {
    val searchColor = if (searchActive) Color.GREEN else Color.YELLOW

    return Line.from(
        Span.raw("↑↓").bold().yellow(), Span.raw(" Navigate  ").dim(),
        keySpan(keymap, "addEntry"), Span.raw(" Add  ").dim(),
        keySpan(keymap, "editEntry"), Span.raw(" Edit  ").dim(),
        keySpan(keymap, "deleteEntry"), Span.raw(" Delete  ").dim(),
        keySpan(keymap, "copyPassword"), Span.raw(" Copy Password  ").dim(),
        keySpan(keymap, "search", searchColor),
        Span.raw(" Search${if (searchActive) "(esc to clear)" else ""} ").fg(searchColor).dim(),
        keySpan(keymap, "openSettings"), Span.raw(" Settings  ").dim(),
        keySpan(keymap, "help"), Span.raw(" Help  ").dim(),
        Span.raw("ctrl + c").bold().yellow(), Span.raw(" Quit (Press twice)").dim(),
    )
}

private fun compactListFooter(keymap: Keymap, searchActive: Boolean): Line {
    val searchColor = if (searchActive) Color.GREEN else Color.YELLOW

    return Line.from(
        Span.raw("↑↓").bold().yellow(), Span.raw(" Nav  ").dim(),
        keySpan(keymap, "addEntry"), Span.raw(" Add  ").dim(),
        keySpan(keymap, "editEntry"), Span.raw(" Edit  ").dim(),
        keySpan(keymap, "deleteEntry"), Span.raw(" Del  ").dim(),
        keySpan(keymap, "copyPassword"), Span.raw(" Copy  ").dim(),
        keySpan(keymap, "search", searchColor), Span.raw(" Search  ").fg(searchColor).dim(),
        keySpan(keymap, "openSettings"), Span.raw(" Settings  ").dim(),
        keySpan(keymap, "help"), Span.raw(" Help").dim(),
    )
}

private fun keysOnlyListFooter(keymap: Keymap, searchActive: Boolean): Line {
    val searchColor = if (searchActive) Color.GREEN else Color.YELLOW

    return Line.from(
        keySpan(keymap, "addEntry"), Span.raw(" Add  ").dim(),
        keySpan(keymap, "editEntry"), Span.raw(" Edit  ").dim(),
        keySpan(keymap, "deleteEntry"), Span.raw(" Del  ").dim(),
        keySpan(keymap, "copyPassword"), Span.raw(" Copy  ").dim(),
        keySpan(keymap, "search", searchColor), Span.raw(" Find  ").fg(searchColor).dim(),
        keySpan(keymap, "openSettings"), Span.raw(" Set  ").dim(),
        keySpan(keymap, "help"), Span.raw(" Help").dim(),
    )
}

private fun minimalListFooter(keymap: Keymap): Line = Line.from(
    keySpan(keymap, "help"), Span.raw(" Help  ").dim(),
    Span.raw("ctrl+c").bold().yellow(), Span.raw(" Quit").dim(),
)

fun listScreenFooter(keymap: Keymap, width: Int, searchActive: Boolean): Line = firstFitting(
    width,
    listOf(
        { fullListFooter(keymap, searchActive) },
        { compactListFooter(keymap, searchActive) },
        { keysOnlyListFooter(keymap, searchActive) },
        { minimalListFooter(keymap) },
    )
)

fun formScreenFooter(width: Int, title: String): Line = firstFitting(
    width,
    listOf(
        {
            Line.from(
                Span.raw("↑↓").bold().yellow(), Span.raw(" Navigate  ").dim(),
                Span.raw("ctrl+g").bold().yellow(), Span.raw(" Generate strong password  ").dim(),
                Span.raw("enter").bold().yellow(), Span.raw(" $title  ").dim(),
                Span.raw("esc").bold().yellow(), Span.raw(" Discard  ").dim(),
            )
        },
        {
            Line.from(
                Span.raw("↑↓").bold().yellow(), Span.raw(" Nav  ").dim(),
                Span.raw("ctrl+g").bold().yellow(), Span.raw(" Generate  ").dim(),
                Span.raw("enter").bold().yellow(), Span.raw(" $title  ").dim(),
                Span.raw("esc").bold().yellow(), Span.raw(" Discard").dim(),
            )
        },
        {
            Line.from(
                Span.raw("enter").bold().yellow(), Span.raw(" $title  ").dim(),
                Span.raw("esc").bold().yellow(), Span.raw(" Discard").dim(),
            )
        },
    )
)

fun settingsScreenFooter(width: Int): Line = firstFitting(
    width,
    listOf(
        {
            Line.from(
                Span.raw("←→").bold().yellow(), Span.raw(" Switch panel  ").dim(),
                Span.raw("↑↓").bold().yellow(), Span.raw(" Navigate  ").dim(),
                Span.raw("enter").bold().yellow(), Span.raw(" Select/Rebind  ").dim(),
                Span.raw("esc").bold().yellow(), Span.raw(" Back  ").dim(),
            )
        },
        {
            Line.from(
                Span.raw("←→").bold().yellow(), Span.raw(" Panel  ").dim(),
                Span.raw("↑↓").bold().yellow(), Span.raw(" Nav  ").dim(),
                Span.raw("enter").bold().yellow(), Span.raw(" Select  ").dim(),
                Span.raw("esc").bold().yellow(), Span.raw(" Back").dim(),
            )
        },
        {
            Line.from(Span.raw("esc").bold().yellow(), Span.raw(" Back").dim())
        },
    )
)

fun renderHelpOverlay(frame: Frame, rect: Rect, keymap: Keymap) {
    val rows = listOf(
        "↑ ↓" to "Move selection",
        keyLabel(keymap, "addEntry") to "Add entry",
        keyLabel(keymap, "editEntry") to "Edit entry",
        keyLabel(keymap, "deleteEntry") to "Delete entry",
        keyLabel(keymap, "copyPassword") to "Copy password",
        keyLabel(keymap, "search") to "Search",
        keyLabel(keymap, "openSettings") to "Settings",
        keyLabel(keymap, "help") to "This help",
        "esc" to "Close / clear search",
        "ctrl + c" to "Quit (press twice)",
    )

    val overlay = centeredRect(rect, 40, rows.size + 2)
    frame.renderWidget(Clear.clear(), overlay)

    val block = Block.builder()
        .borders(Borders.ALL)
        .borderType(BorderType.ROUNDED)
        .borderStyle(Style.EMPTY.fg(Color.CYAN))
        .title("Keys — any key closes")
        .build()

    val lines = rows.map { (key, label) ->
        Line.from(
            Span.raw(" " + key.padEnd(10)).bold().yellow(),
            Span.raw(label).dim()
        )
    }

    val paragraph = Paragraph.builder()
        .text(Text.from(*lines.toTypedArray()))
        .block(block)
        .build()

    frame.renderWidget(paragraph, overlay)
}
