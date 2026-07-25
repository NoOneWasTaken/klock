package noonewastaken.klock.commands

import java.io.File
import kotlinx.coroutines.runBlocking

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.parameters.arguments.argument

import noonewastaken.klock.io.*
import noonewastaken.klock.ANSI.*
import noonewastaken.klock.models.Entry
import noonewastaken.klock.controllers.VaultController

class Import : CliktCommand(name = "import") {
    private val source by argument(
        help = "chrome | edge | brave | chromium | firefox | safari | bitwarden | 1password"
    )
    private val filePath by argument(help = "Path to the exported CSV file")

    override fun run() {
        if (!vaultFile.exists()) {
            println(red("No vault found. Run 'klock' first to set up your master password."))
            return
        }

        val file = File(filePath)
        if (!file.exists()) {
            println(red("File not found: $filePath"))
            return
        }

        val importer: PasswordImporter = when (source.lowercase()) {
            "chrome", "edge", "brave", "chromium" -> ChromiumImporter()
            "firefox" -> FirefoxImporter()
            "safari" -> SafariImporter()
            "bitwarden" -> BitwardenImporter()
            "1password" -> {
                println(yellow("1Password import isn't supported yet. Check back in a future release."))
                return
            }

            else -> {
                println(red("Unknown source: $source"))
                return
            }
        }

        val parsedEntries = try {
            importer.parse(file.readText())
        } catch (e: Exception) {
            println(red("Failed to parse file: ${e.message}"))
            return
        }

        if (parsedEntries.isEmpty()) {
            println(yellow("No entries found in file."))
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

            val existing = controller.entries()
            val newEntries = mutableListOf<Entry>()
            for (entry in parsedEntries) {
                if (!isDuplicate(entry, existing) && !isDuplicate(entry, newEntries)) {
                    newEntries.add(entry)
                }
            }
            val skipped = parsedEntries.size - newEntries.size

            if (newEntries.isNotEmpty() && !controller.addEntries(newEntries)) {
                println(red("Failed to import entries."))
                return@runBlocking
            }
            println(green("Imported ${newEntries.size} entries."))
            if (skipped > 0) println(yellow("Skipped $skipped duplicate(s)."))
        }
    }
}