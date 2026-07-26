package noonewastaken.klock.commands

import noonewastaken.klock.ANSI.*
import noonewastaken.klock.io.enableUnicodeOutput
import noonewastaken.klock.io.fuzzyMatch
import noonewastaken.klock.io.vaultFile
import noonewastaken.klock.controllers.VaultController

import kotlinx.coroutines.runBlocking

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.parameters.arguments.argument

import com.github.ajalt.mordant.input.interactiveSelectList
import com.github.ajalt.mordant.rendering.Theme
import com.github.ajalt.mordant.terminal.Terminal
import noonewastaken.klock.io.copyToClipboard

class Get : CliktCommand() {
    private val query by argument(help = "Search term to match against title, username, url, or remarks")

    override fun run() {
        if (query.isEmpty()) {
            println(red("Empty query, enter search term for results."))
            return
        }

        if (!vaultFile.exists()) {
            println(red("No vault found. Run 'klock' first to set up your master password."))
            return
        }

        val password = readMasterPassword()
        if (password == null) {
            println(red("No password entered."))
            return
        }

        runBlocking {
            val controller = VaultController()
            val unlocked = try {
                controller.unlock(password)
            } finally {
                password.fill(' ')
            }

            if (!unlocked) {
                println(red("Incorrect password."))
                return@runBlocking
            }

            val entries = controller.entries()
            val matches = entries.filter { entry ->
                listOfNotNull(entry.title, entry.username, entry.url, entry.remarks)
                    .any { fuzzyMatch(query, it) }
            }

            when {
                matches.isEmpty() -> {
                    println(red("No entries found matching \"$query\""))
                    return@runBlocking
                }

                matches.size == 1 -> {
                    copyToClipboard(matches[0].password)
                    println(green("Password copied to clipboard!"))
                }

                else -> {
                    val theme = Theme(Theme.Default) {
                        strings["select.cursor"] = ">"
                    }

                    val terminal = Terminal(theme = theme)

                    val display = matches.mapIndexed { index, entry ->
                        "${index + 1}. ${entry.title ?: entry.url ?: "Untitled"} - ${entry.username}"
                    }
                    
                    val unicode = enableUnicodeOutput()
                    val selected = terminal.interactiveSelectList {
                        entries(display)
                        title(
                            if (unicode) "Found ${matches.size} matches"
                            else "Found ${matches.size} matches (up/down to move, enter to select)"
                        )
                        cursorMarker(">")
                        showInstructions(unicode)
                    }

                    if (selected == null) {
                        println(red("Selection cancelled."))
                        return@runBlocking
                    }

                    val index = display.indexOf(selected)
                    if (index < 0) {
                        println(red("Selection cancelled."))
                        return@runBlocking
                    }

                    copyToClipboard(matches[index].password)
                    println(green("Password copied to clipboard!"))
                }

            }
        }
    }
}