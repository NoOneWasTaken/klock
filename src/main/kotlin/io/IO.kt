package noonewastaken.klock.io

import java.io.File
import kotlinx.serialization.json.Json

import noonewastaken.klock.ANSI.*
import noonewastaken.klock.models.*

/*
~/.klock
    |- vault.klock
    |- config.json
    |- /history
        |- history.klock
    |- /theme
        |- {}.tcss
*/

val userDirectory: String = System.getProperty("user.home") ?: error("Cannot determine home directory")
val dotFolder = File(userDirectory, ".klock")
val vaultFile = File(dotFolder, "vault.klock")
val historyFolder = File(dotFolder, "history")
val historyFile = File(historyFolder, "history.klock")
val configFile = File(dotFolder, "config.json")
val themesFolder = File(dotFolder, "themes")

val JSONOperator = Json { encodeDefaults = true }

// ################### Core ###################
fun init() {
    println(underline(bold("Initializing Password Vault!")))

    // .klock
    try {
        if (dotFolder.exists()) println("${green("[.klock]")} Directory found...")
        else {
            println("${cyan("[.klock]")} Creating directory...")
            dotFolder.mkdir()
        }
    } catch (e: Exception) {
        println(red("[ERROR] Failed to create .klock directory: ${e.message}")); return
    }

    // vault.klock
    try {
        if (vaultFile.exists()) println("${green("[.klock/vault.klock]")} Vault found...")
        else {
            println("${cyan("[.klock/vault.klock]")} Creating vault...")
            vaultFile.writeText(JSONOperator.encodeToString(Vault()))
        }
    } catch (e: Exception) {
        println(red("[ERROR] Failed to create vault: ${e.message}")); return
    }

    // history + history.klock
    try {
        if (!historyFolder.exists()) {
            println("${cyan("[.klock/history]")} Creating directory and history log...")
            historyFolder.mkdirs()
            historyFile.writeText(JSONOperator.encodeToString(History()))
        } else {
            if (historyFile.exists()) println("${green("[.klock/history/history.klock]")} History found...")
            else {
                println("${cyan("[.klock/history/history.klock]")} Creating history log...")
                historyFile.writeText(JSONOperator.encodeToString(History()))
            }
        }
    } catch (e: Exception) {
        println(red("[ERROR] Failed to create history: ${e.message}")); return
    }

    // config.json
    try {
        if (configFile.exists()) println("${green("[.klock/config.json]")} Config file found...")
        else {
            println("${cyan("[.klock/config.json]")} Creating config file...")
            configFile.writeText(JSONOperator.encodeToString(Config()))
        }
    } catch (e: Exception) {
        println(red("[ERROR] Failed to create config: ${e.message}")); return
    }

    // themes
    try {
        if (themesFolder.exists()) println("${green("[.klock/themes]")} Directory found...")
        else {
            println("${cyan("[.klock/themes]")} Creating directory...")
            themesFolder.mkdirs()
        }
    } catch (e: Exception) {
        println(red("[ERROR] Failed to create themes directory: ${e.message}")); return
    }

    println(bold(green("Initialization complete! Run ${underline("klock")} in a new terminal session.")))
}

fun doctor() {
    println(underline(bold("Running klock Doctor...")))
    var allGood = true

    // .klock
    if (dotFolder.exists() && dotFolder.isDirectory) {
        println("${green("[✓]")} .klock directory found")
    } else {
        println("${red("[✗]")} .klock directory missing — run ${underline("klock init")}")
        allGood = false
    }

    // vault.klock
    if (vaultFile.exists()) {
        try {
            JSONOperator.decodeFromString<Vault>(vaultFile.readText())
            println("${green("[✓]")} vault.klock found and valid")
        } catch (e: Exception) {
            println("${red("[✗]")} vault.klock is corrupted: ${e.message}")
            allGood = false
        }
    } else {
        println("${red("[✗]")} vault.klock missing — run ${underline("klock init")}")
        allGood = false
    }

    // history folder
    if (historyFolder.exists() && historyFolder.isDirectory) {
        println("${green("[✓]")} history directory found")
    } else {
        println("${red("[✗]")} history directory missing — run ${underline("klock init")}")
        allGood = false
    }

    // history.klock
    if (historyFile.exists()) {
        try {
            JSONOperator.decodeFromString<History>(historyFile.readText())
            println("${green("[✓]")} history.klock found and valid")
        } catch (e: Exception) {
            println("${red("[✗]")} history.klock is corrupted: ${e.message}")
            allGood = false
        }
    } else {
        println("${red("[✗]")} history.klock missing — run ${underline("klock init")}")
        allGood = false
    }

    // config.json
    if (configFile.exists()) {
        try {
            JSONOperator.decodeFromString<Config>(configFile.readText())
            println("${green("[✓]")} config.json found and valid")
        } catch (e: Exception) {
            println("${red("[✗]")} config.json is corrupted: ${e.message}")
            allGood = false
        }
    } else {
        println("${red("[✗]")} config.json missing — run ${underline("klock init")}")
        allGood = false
    }

    // themes folder
    if (themesFolder.exists() && themesFolder.isDirectory) {
        val themes = themesFolder.listFiles { f -> f.extension == "tcss" }
        if (!themes.isNullOrEmpty()) {
            println("${green("[✓]")} themes directory found (${themes.size} theme(s) available)")
        } else {
            println("${yellow("[!]")} themes directory exists but no .tcss files found")
        }
    } else {
        println("${yellow("[!]")} themes directory missing — run ${underline("klock init")}")
    }

    println()
    if (allGood) println(bold(green("All checks passed. klock is healthy!")))
    else println(bold(red("Some checks failed. Run ${underline("klock init")} to fix.")))
}

// ################### Helpers ###################
fun readVault(): Vault = JSONOperator.decodeFromString(vaultFile.readText())
fun writeVault(vault: Vault) {
    val encodedVault = JSONOperator.encodeToString(vault)
    vaultFile.writeText(encodedVault)
}

fun readHistory(id: String): List<HistoryEntry> {
    val history = JSONOperator.decodeFromString<History>(historyFile.readText())
    return history.entries.filter { it.id == id }
}

fun addHistoryEntry(entry: HistoryEntry) {
    val history = JSONOperator.decodeFromString<History>(historyFile.readText())
    val updated = history.copy(entries = history.entries + entry)
    historyFile.writeText(JSONOperator.encodeToString(updated))
}

// ################### CRUD ###################
fun addEntryToVault(entry: Entry) {
    val vault = readVault()
    val updated = vault.copy(entries = vault.entries + entry)
    writeVault(updated)
}

fun editEntryOnVault(id: String, updated: Entry) {
    val vault = readVault()
    val entries = vault.entries.map { if (it.id == id) updated else it }
    writeVault(vault.copy(entries = entries))
}

fun deleteEntryFromVault(id: String) {
    val vault = readVault()
    val entries = vault.entries.filter { it.id != id }
    writeVault(vault.copy(entries = entries))
}