package noonewastaken.klock

import com.github.ajalt.clikt.core.*
import com.github.ajalt.clikt.parameters.options.versionOption

import noonewastaken.klock.io.*
import noonewastaken.klock.io.init
import noonewastaken.klock.io.doctor
import noonewastaken.klock.commands.*
import noonewastaken.klock.models.Entry
import noonewastaken.klock.controllers.*
import noonewastaken.klock.keymap.Keymap

import noonewastaken.klock.ANSI.*
import noonewastaken.klock.screens.*

import dev.tamboui.terminal.*
import dev.tamboui.layout.*

enum class Screen { SETUP_MASTER_PASSWORD, SETUP_HINT, AUTH, LIST, ADD, EDIT, SETTINGS }

sealed class ScreenResult {
    object SetupSuccess : ScreenResult()
    object UnlockSuccess : ScreenResult()
    object HintSaved : ScreenResult()
    object None : ScreenResult()
    object GoToList : ScreenResult()
    object GoToAdd : ScreenResult()
    object GoToSettings : ScreenResult()
    data class GoToEdit(val entryId: String) : ScreenResult()
    data class SaveEntry(val entry: Entry) : ScreenResult()
    data class EditEntry(val id: String, val entry: Entry) : ScreenResult()
    data class DeleteEntry(val id: String) : ScreenResult()
}

class PasswordKeysApp(private val controller: VaultController) {
    private val MIN_WIDTH = 40
    private val MIN_HEIGHT = 14

    private val configController = ConfigController()
    private val keymap = Keymap.load(keybindsFile).also { km ->
        if (km.warnings.isNotEmpty()) {
            println("${brightRed("[!]")} keybinds.properties has issues:")
            km.warnings.forEach { println("    $it") }
            println()
        }
    }

    private var running = true
    private var lastActivityAt = System.currentTimeMillis()

    private var lastCtrlC = 0L
    private var currentScreen = determineStartScreen()

    private val listScreen = ListScreen(controller, keymap)
    private val addScreen = AddScreen(controller)
    private val editScreen = EditScreen(controller)
    private val authScreen = AuthScreen(controller, configController)
    private val setupScreen = SetupScreen(controller)
    private val setupHintScreen = SetupHintScreen(configController)
    private val settingsScreen = SettingsScreen(configController, keymap)

    private fun determineStartScreen(): Screen {
        return if (!vaultFile.exists()) Screen.SETUP_MASTER_PASSWORD
        else Screen.AUTH
    }

    fun run() {
        BackendFactory.create().use { backend ->
            backend.enableRawMode()
            backend.enterAlternateScreen()
            backend.hideCursor()

            val terminal = Terminal(backend)

            backend.onResize { terminal.draw(::ui) }
            terminal.draw(::ui)

            while (running) {
                val c = backend.read(100)
                if (c == -1) continue
                if (c == -2) {
                    checkAutoLock()
                    terminal.draw(::ui)
                    continue
                }
                if (handleInput(c, backend)) terminal.draw(::ui)
            }

            backend.showCursor()
        }
    }

    private fun checkAutoLock() {
        if (currentScreen == Screen.AUTH ||
            currentScreen == Screen.SETUP_MASTER_PASSWORD ||
            currentScreen == Screen.SETUP_HINT
        ) return

        val config = loadConfig()

        val timeoutMs = config.autoLockMinutes * 60_000L
        if (System.currentTimeMillis() - lastActivityAt >= timeoutMs) {
            controller.lock()
            currentScreen = Screen.AUTH
        }
    }

    private fun handleInput(c: Int, backend: Backend): Boolean {
        lastActivityAt = System.currentTimeMillis()
        if (c == 3) { // Ctrl+C
            val now = System.currentTimeMillis()
            if (now - lastCtrlC < 1000) { // second Ctrl+C within 1 second
                running = false
                return true
            }
            lastCtrlC = now
            return false
        }

        val (redraw, result) = when (currentScreen) {
            Screen.LIST -> listScreen.handleInput(c, backend)
            Screen.ADD -> addScreen.handleInput(c, backend)
            Screen.EDIT -> editScreen.handleInput(c, backend)
            Screen.AUTH -> authScreen.handleInput(c, backend)
            Screen.SETUP_MASTER_PASSWORD -> setupScreen.handleInput(c, backend)
            Screen.SETUP_HINT -> setupHintScreen.handleInput(c, backend)
            Screen.SETTINGS -> settingsScreen.handleInput(c, backend)
        }

        when (result) {
            is ScreenResult.SetupSuccess -> currentScreen = Screen.SETUP_HINT
            is ScreenResult.HintSaved -> currentScreen = Screen.LIST
            is ScreenResult.UnlockSuccess -> {
                currentScreen = Screen.LIST
                listScreen.reset()
                addScreen.reset()
                editScreen.reset()
                settingsScreen.reset()
            }

            is ScreenResult.GoToList -> {
                currentScreen = Screen.LIST
                addScreen.reset()
                editScreen.reset()
            }

            is ScreenResult.GoToAdd -> {
                currentScreen = Screen.ADD
                addScreen.reset()
            }

            is ScreenResult.GoToEdit -> {
                currentScreen = Screen.EDIT
                editScreen.reset()
                editScreen.loadEntry(result.entryId)
            }

            is ScreenResult.GoToSettings -> {
                currentScreen = Screen.SETTINGS
                settingsScreen.reset()
            }

            is ScreenResult.SaveEntry -> {
                if (controller.addEntry(result.entry)) {
                    currentScreen = Screen.LIST
                    addScreen.reset()
                } else {
                    addScreen.showError("Couldn't save entry — check disk space/permissions and retry.")
                }
            }

            is ScreenResult.EditEntry -> {
                if (controller.editEntry(result.id, result.entry)) {
                    currentScreen = Screen.LIST
                    editScreen.reset()
                } else {
                    editScreen.showError("Couldn't save changes — check disk space/permissions and retry.")
                }
            }

            is ScreenResult.DeleteEntry -> {
                controller.deleteEntry(result.id)
                currentScreen = Screen.LIST
            }

            ScreenResult.None -> {}
        }

        return redraw
    }

    private fun hasFooter(screen: Screen): Boolean = when (screen) {
        Screen.LIST, Screen.ADD, Screen.EDIT, Screen.SETTINGS -> true
        Screen.AUTH, Screen.SETUP_MASTER_PASSWORD, Screen.SETUP_HINT -> false
    }

    private fun preferredContentRows(screen: Screen): Int = when (screen) {
        Screen.LIST -> ListScreen.PREFERRED_HEIGHT
        Screen.ADD, Screen.EDIT -> FormLayout.FULL_HEIGHT
        Screen.AUTH -> AuthScreen.HEIGHT
        Screen.SETUP_MASTER_PASSWORD -> SetupScreen.HEIGHT
        Screen.SETUP_HINT -> SetupHintScreen.HEIGHT
        Screen.SETTINGS -> SettingsScreen.PREFERRED_HEIGHT
    }

    private fun ui(frame: Frame) {
        val area = frame.area()

        if (area.size().width() < MIN_WIDTH || area.size().height() < MIN_HEIGHT) {
            renderTooSmall(frame, area, MIN_WIDTH, MIN_HEIGHT)
            return
        }

        val footerRows = if (hasFooter(currentScreen)) FOOTER_ROWS else 0
        val tallestScreen = Screen.entries.maxOf { preferredContentRows(it) }
        val fitsFullHeader = area.size().height() >= HEADER_FULL_ROWS + tallestScreen + FOOTER_ROWS
        val headerRows = if (fitsFullHeader) HEADER_FULL_ROWS else HEADER_COMPACT_ROWS

        val constraints = mutableListOf(Constraint.length(headerRows), Constraint.fill())
        if (footerRows > 0) constraints.add(Constraint.length(footerRows))

        val layout = Layout.vertical()
            .constraints(*constraints.toTypedArray())
            .split(area)

        renderHeader(frame, layout[0])

        when (currentScreen) {
            Screen.LIST -> listScreen.render(frame, layout)
            Screen.ADD -> {
                addScreen.render(frame, layout[1])
                renderFooter(frame, layout[2], formScreenFooter(layout[2].size().width(), "Submit"))
            }

            Screen.EDIT -> {
                editScreen.render(frame, layout[1])
                renderFooter(frame, layout[2], formScreenFooter(layout[2].size().width(), "Submit"))
            }

            Screen.AUTH -> authScreen.render(frame, layout[1])
            Screen.SETUP_MASTER_PASSWORD -> setupScreen.render(frame, layout[1])
            Screen.SETUP_HINT -> setupHintScreen.render(frame, layout[1])
            Screen.SETTINGS -> {
                settingsScreen.render(frame, layout[1])
                renderFooter(frame, layout[2], settingsScreenFooter(layout[2].size().width()))
            }
        }
    }
}

class Klock : CliktCommand() {
    override val invokeWithoutSubcommand: Boolean = true

    override fun run() {
        if (currentContext.invokedSubcommand == null) {
            val controller = VaultController()

            if (!controller.verifyStartupDotDirectory()) {
                println()
                println("${brightRed("[✗]")} ${bold("klock is not set up correctly.")}")
                println("    Run ${underline("klock doctor")} to see what's wrong, then ${underline("klock init")} to fix it.")
                println(dim("    (the vault won't open until setup is healthy)"))
                println()
                return
            }

            PasswordKeysApp(controller).run()
        }

    }
}

class Init : CliktCommand(name = "init") {
    override fun run() {
        init()
    }
}

class Doctor : CliktCommand(name = "doctor") {
    override fun run() {
        doctor()
    }
}

fun main(args: Array<String>) {
    enableUnicodeOutput()

    Klock()
        .versionOption(KLOCK_VERSION)
        .subcommands(Init(), Doctor(), Import(), Get())
        .main(args)
}