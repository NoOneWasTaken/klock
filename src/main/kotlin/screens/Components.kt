package noonewastaken.klock.screens

import dev.tamboui.layout.*
import dev.tamboui.style.*
import dev.tamboui.text.*
import dev.tamboui.widgets.block.*
import dev.tamboui.terminal.Frame
import dev.tamboui.widgets.paragraph.Paragraph

import noonewastaken.klock.keymap.Keymap

fun centeredRect(area: Rect, width: Int, height: Int): Rect {
    val w = minOf(width, area.size().width())
    val h = minOf(height, area.size().height())
    val x = area.position().x() + (area.size().width() - w) / 2
    val y = area.position().y() + (area.size().height() - h) / 2
    return Rect.of(Position(x, y), Size(w, h))
}


fun renderHeader(frame: Frame, rect: Rect) {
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

// A conflicting binding is dropped at load, so an action can end up with no key at all.
private fun keyLabel(keymap: Keymap, action: String): String {
    val code = keymap.keyFor(action)?.code ?: return "-"
    return if (code in 32..126) code.toChar().toString() else "?"
}

private fun baseFooterSpans(keymap: Keymap, searchIndicatorColor: Color): List<Span> = listOf(
    Span.raw("↑↓").bold().yellow(),
    Span.raw(" Navigate  ").dim(),
    Span.raw(keyLabel(keymap, "addEntry")).bold().yellow(),
    Span.raw(" Add  ").dim(),
    Span.raw(keyLabel(keymap, "editEntry")).bold().yellow(),
    Span.raw(" Edit  ").dim(),
    Span.raw(keyLabel(keymap, "deleteEntry")).bold().yellow(),
    Span.raw(" Delete  ").dim(),
    Span.raw(keyLabel(keymap, "copyPassword")).bold().yellow(),
    Span.raw(" Copy Password  ").dim(),
    Span.raw(keyLabel(keymap, "search")).fg(searchIndicatorColor).bold(),
    Span.raw(" Search${if (searchIndicatorColor == Color.GREEN) "(esc to clear)" else ""} ").fg(searchIndicatorColor)
        .dim(),
    Span.raw("ctrl + c").bold().yellow(),
    Span.raw(" Quit (Press twice)").dim(),
)

fun listScreenFooter(keymap: Keymap): Line =
    Line.from(*baseFooterSpans(keymap, Color.YELLOW).toTypedArray())

fun listScreenFooterActiveSearch(keymap: Keymap): Line =
    Line.from(*baseFooterSpans(keymap, Color.GREEN).toTypedArray())

val AddScreenFooter: Line = Line.from(
    Span.raw("↑↓").bold().yellow(), Span.raw(" Navigate  ").dim(),
    Span.raw("ctrl+g").bold().yellow(), Span.raw(" Generate strong password  ").dim(),
    Span.raw("enter").bold().yellow(), Span.raw(" Submit  ").dim(),
    Span.raw("esc").bold().yellow(), Span.raw(" Discard  ").dim(),
)

val EditScreenFooter: Line = Line.from(
    Span.raw("↑↓").bold().yellow(), Span.raw(" Navigate  ").dim(),
    Span.raw("ctrl+g").bold().yellow(), Span.raw(" Generate strong password  ").dim(),
    Span.raw("enter").bold().yellow(), Span.raw(" Submit  ").dim(),
    Span.raw("esc").bold().yellow(), Span.raw(" Discard  ").dim(),
)