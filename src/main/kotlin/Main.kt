package noonewastaken.klock

import kotlinx.coroutines.runBlocking

import com.github.ajalt.clikt.core.*

import noonewastaken.klock.io.init
import noonewastaken.klock.io.doctor
import noonewastaken.klock.models.Entry

import noonewastaken.klock.screens.*

import dev.tamboui.terminal.*
import dev.tamboui.layout.*

//import dev.tamboui.css.engine.StyleEngine
//import java.io.File

enum class Screen { LIST, ADD, EDIT }

sealed class ScreenResult {
    object None : ScreenResult()
    object GoToList : ScreenResult()
    object GoToAdd : ScreenResult()
    data class GoToEdit(val entryId: String) : ScreenResult()
    data class SaveEntry(val entry: Entry) : ScreenResult()
    data class EditEntry(val id: String, val entry: Entry) : ScreenResult()
    data class DeleteEntry(val id: String) : ScreenResult()
}

class PasswordKeysApp(private val controller: VaultController) {
//    private val styleEngine = StyleEngine.create()

    private var running = true
    private var lastCtrlC = 0L
    private var currentScreen = Screen.LIST

    private val listScreen = ListScreen(controller)
    private val addScreen = AddScreen(controller)
    private val editScreen = EditScreen(controller)
//    private val historyScreen = HistoryScreen(controller)

    fun run() {
//        styleEngine.loadStylesheet("dark", File("/themes/dark.tcss").readText())
//        styleEngine.loadStylesheet("light", File("/themes/light.tcss").readText())
//        styleEngine.setActiveStylesheet("light")

        BackendFactory.create().use { backend ->
            backend.enableRawMode()
            backend.enterAlternateScreen()
            backend.hideCursor()

            val terminal = Terminal(backend)
//            val panelStyle = styleEngine.resolve(panelStyleable)

            backend.onResize { terminal.draw(::ui) }
            terminal.draw(::ui)

            while (running) {
                val c = backend.read(100)
                if (c == -1 || c == -2) continue
                if (handleInput(c, backend)) terminal.draw(::ui)
            }

            backend.showCursor()
        }
    }

    private fun handleInput(c: Int, backend: Backend): Boolean {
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
        }

        when (result) {
            is ScreenResult.GoToList -> {
                currentScreen = Screen.LIST
                addScreen.reset()
            }

            is ScreenResult.GoToAdd -> {
                currentScreen = Screen.ADD
                addScreen.reset()
            }

            is ScreenResult.GoToEdit -> {
                currentScreen = Screen.EDIT
                editScreen.loadEntry(result.entryId)
            }

            is ScreenResult.SaveEntry -> {
                controller.addEntry(result.entry)
                currentScreen = Screen.LIST
                addScreen.reset()
            }

            is ScreenResult.EditEntry -> {
                controller.editEntry(result.id, result.entry)
                currentScreen = Screen.LIST
                editScreen.reset()
            }

            is ScreenResult.DeleteEntry -> {
                controller.deleteEntry(result.id)
                currentScreen = Screen.LIST
            }

            ScreenResult.None -> {}
        }

        return redraw
    }

    private fun ui(frame: Frame) {
        val area = frame.area()

        val layout = Layout.vertical()
            .constraints(
                Constraint.length(6),
                Constraint.fill(),
                Constraint.length(3)
            )
            .split(area)


        renderHeader(frame, layout[0])

        when (currentScreen) {
            Screen.LIST -> listScreen.render(frame, layout)
            Screen.ADD -> {
                addScreen.render(frame, layout[1])
                renderFooter(frame, layout[2], AddScreenFooter)
            }

            Screen.EDIT -> {
                editScreen.render(frame, layout[1])
                renderFooter(frame, layout[2], EditScreenFooter)
            }
        }
    }
}

class Klock : CliktCommand() {
    override val invokeWithoutSubcommand: Boolean = true

    override fun run() {
        if (currentContext.invokedSubcommand == null) {
            runBlocking {
                val controller = VaultController()
                controller.load()
                PasswordKeysApp(controller).run() // tui runner
            }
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

fun main(args: Array<String>) = Klock()
    .subcommands(Init(), Doctor())
    .main(args)