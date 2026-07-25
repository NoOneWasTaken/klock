package noonewastaken.klock.io

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.serialization.json.Json

import noonewastaken.klock.ANSI.*
import noonewastaken.klock.models.*
import noonewastaken.klock.keymap.Keymap

/*
~/.klock
    |- vault.klock
    |- config.json
    |- keybinds.properties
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
val keybindsFile = File(dotFolder, "keybinds.properties")

val JSONOperator = Json { encodeDefaults = true }

const val VAULT_FORMAT_VERSION = 1

private fun checkVersion(version: Int) {
    if (version > VAULT_FORMAT_VERSION) {
        throw IllegalStateException(
            "Unsupported vault format version $version (this build supports up to $VAULT_FORMAT_VERSION)"
        )
    }
}

// ################### Core ###################
fun init() {
    println(underline(bold("Initializing Password Vault!")))

    // .klock
    try {
        if (dotFolder.exists()) println("${green("[.klock]")} Directory found...")
        else {
            println("${cyan("[.klock]")} Creating directory...")
            // mkdir() returns false (rather than throwing) if creation fails — must check it.
            if (!dotFolder.mkdir()) {
                println(red("[ERROR] Failed to create .klock directory")); return
            }
        }
    } catch (e: Exception) {
        println(red("[ERROR] Failed to create .klock directory: ${e.message}")); return
    }

    // history folder
    try {
        if (historyFolder.exists()) println("${green("[.klock/history]")} Directory found...")
        else {
            println("${cyan("[.klock/history]")} Creating directory...")
            if (!historyFolder.mkdirs()) {
                println(red("[ERROR] Failed to create history directory")); return
            }
        }
    } catch (e: Exception) {
        println(red("[ERROR] Failed to create history directory: ${e.message}")); return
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

    // keybinds.properties
    try {
        if (keybindsFile.exists()) println("${green("[.klock/keybinds.properties]")} Keybinds file found...")
        else {
            println("${cyan("[.klock/keybinds.properties]")} Creating keybinds file...")
            keybindsFile.writeText(Keymap.defaultFileContents())
        }
    } catch (e: Exception) {
        println(red("[ERROR] Failed to create keybinds file: ${e.message}")); return
    }

    // themes
    try {
        if (themesFolder.exists()) println("${green("[.klock/themes]")} Directory found...")
        else {
            println("${cyan("[.klock/themes]")} Creating directory...")
            if (!themesFolder.mkdirs()) {
                println(red("[ERROR] Failed to create themes directory")); return
            }
        }
    } catch (e: Exception) {
        println(red("[ERROR] Failed to create themes directory: ${e.message}")); return
    }

    println()
    if (vaultFile.exists()) {
        println(bold(green("Setup complete! Run ${underline("klock")} to unlock your vault.")))
    } else {
        println(bold(green("Setup complete! Run ${underline("klock")} to create your master password.")))
    }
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
            JSONOperator.decodeFromString<VaultHeader>(vaultFile.readText())
            println("${green("[✓]")} vault.klock found and valid")
        } catch (e: Exception) {
            println("${red("[✗]")} vault.klock is corrupted: ${e.message}")
            allGood = false
        }
    } else {
        println("${yellow("[!]")} vault.klock not created yet — run ${underline("klock")} to set up your master password")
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
            JSONOperator.decodeFromString<VaultHeader>(historyFile.readText())
            println("${green("[✓]")} history.klock found and valid")
        } catch (e: Exception) {
            println("${red("[✗]")} history.klock is corrupted: ${e.message}")
            allGood = false
        }
    } else {
        println("${yellow("[!]")} history.klock not created yet")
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

    // keybinds.properties
    if (keybindsFile.exists()) {
        val keymap = try {
            Keymap.load(keybindsFile)
        } catch (e: Exception) {
            println("${red("[✗]")} keybinds.properties could not be read: ${e.message}")
            allGood = false
            null
        }

        if (keymap != null) {
            if (keymap.warnings.isEmpty()) {
                println("${green("[✓]")} keybinds.properties found and valid")
            } else {
                println("${red("[✗]")} keybinds.properties has ${keymap.warnings.size} issue(s):")
                keymap.warnings.forEach { println("      $it") }
                allGood = false
            }
        }
    } else {
        println("${yellow("[!]")} keybinds.properties missing — run ${underline("klock init")} (defaults are in use)")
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

fun verifyDotDirectory(): Boolean =
    dotFolder.isDirectory &&
            historyFolder.isDirectory &&
            configFile.isFile

// ################### Helpers ###################
fun readHeader(): VaultHeader = JSONOperator.decodeFromString(vaultFile.readText())

fun loadConfig(): Config = JSONOperator.decodeFromString(configFile.readText())

fun saveConfig(config: Config) = atomicWrite(configFile, JSONOperator.encodeToString(config))

fun atomicWrite(target: File, content: String) {
    val tmp = File(target.parentFile, "${target.name}.tmp")
    tmp.writeText(content)
    Files.move(
        tmp.toPath(),
        target.toPath(),
        StandardCopyOption.ATOMIC_MOVE,
        StandardCopyOption.REPLACE_EXISTING
    )
}

fun addHistoryEntry(entry: HistoryEntry, key: ByteArray, salt: ByteArray) {
    val history = if (historyFile.exists()) {
        loadEncryptedHistory(key)
    } else {
        History(entries = emptyList())
    }
    val updated = history.copy(entries = history.entries + entry)
    saveEncryptedHistory(updated, key, salt)
}

// ################### CRUD ###################
fun addEntryToVault(entry: Entry, key: ByteArray) {
    val vault = loadEncryptedVaultWithKey(key)
    val updated = vault.copy(entries = vault.entries + entry)
    saveEncryptedVaultWithKey(updated, key)
}

fun addEntriesToVault(newEntries: List<Entry>, key: ByteArray) {
    val vault = loadEncryptedVaultWithKey(key)
    val updated = vault.copy(entries = vault.entries + newEntries)
    saveEncryptedVaultWithKey(updated, key)
}

fun editEntryOnVault(id: String, updatedEntry: Entry, key: ByteArray) {
    val vault = loadEncryptedVaultWithKey(key)
    val entries = vault.entries.map { if (it.id == id) updatedEntry else it }
    saveEncryptedVaultWithKey(vault.copy(entries = entries), key)
}

fun deleteEntryFromVault(id: String, key: ByteArray) {
    val vault = loadEncryptedVaultWithKey(key)
    val entries = vault.entries.filter { it.id != id }
    saveEncryptedVaultWithKey(vault.copy(entries = entries), key)
}

// ################### ENCRYPTION ###################

class VaultSecrets(val key: ByteArray, val salt: ByteArray)

fun saveEncryptedVault(vault: Vault, masterPassword: CharArray): VaultSecrets {
    val serializedVaultByteArray = JSONOperator.encodeToString(vault).toByteArray()
    val salt = generateSalt()
    val nonce = generateNonce()
    val key =
        deriveKey(masterPassword, salt, Argon2Config.POW_OF_TWO, Argon2Config.ITERATIONS, Argon2Config.PARALLELISM)
    val encryptedVault = encrypt(serializedVaultByteArray, key, nonce)

    val header = VaultHeader(
        version = VAULT_FORMAT_VERSION,
        kdfMemoryPowOfTwo = Argon2Config.POW_OF_TWO,
        kdfIterations = Argon2Config.ITERATIONS,
        kdfParallelism = Argon2Config.PARALLELISM,
        salt = encodeBase64(salt),
        nonce = encodeBase64(nonce),
        ciphertext = encodeBase64(encryptedVault)
    )

    val encodedVaultHeader = JSONOperator.encodeToString(header)
    atomicWrite(vaultFile, encodedVaultHeader)

    return VaultSecrets(key, salt)
}

fun saveEncryptedVaultWithKey(vault: Vault, key: ByteArray) {
    val header = readHeader()

    val serializedVaultByteArray = JSONOperator.encodeToString(vault).toByteArray()
    val nonce = generateNonce()
    val encryptedVault = encrypt(serializedVaultByteArray, key, nonce)

    val updatedHeader = header.copy(
        nonce = encodeBase64(nonce),
        ciphertext = encodeBase64(encryptedVault)
    )

    atomicWrite(vaultFile, JSONOperator.encodeToString(updatedHeader))
}

fun loadEncryptedVault(masterPassword: CharArray): Vault {
    val header: VaultHeader = JSONOperator.decodeFromString(vaultFile.readText())
    checkVersion(header.version)
    val salt = decodeBase64(header.salt)
    val nonce = decodeBase64(header.nonce)
    val ciphertext = decodeBase64(header.ciphertext)
    val key = deriveKey(masterPassword, salt, header.kdfMemoryPowOfTwo, header.kdfIterations, header.kdfParallelism)
    val decryptedVaultByteArray = decrypt(ciphertext, key, nonce)
    val json = decryptedVaultByteArray.decodeToString()
    return JSONOperator.decodeFromString(json)
}

fun loadEncryptedVaultWithKey(key: ByteArray, header: VaultHeader = readHeader()): Vault {
    checkVersion(header.version)
    val nonce = decodeBase64(header.nonce)
    val ciphertext = decodeBase64(header.ciphertext)
    val decrypted = decrypt(ciphertext, key, nonce)
    return JSONOperator.decodeFromString(decrypted.decodeToString())
}

fun saveEncryptedHistory(history: History, key: ByteArray, salt: ByteArray) {
    val serialized = JSONOperator.encodeToString(history).toByteArray()
    val nonce = generateNonce()
    val encrypted = encrypt(serialized, key, nonce)

    val header = if (historyFile.exists()) {
        val existing: HistoryHeader = JSONOperator.decodeFromString(historyFile.readText())
        existing.copy(
            nonce = encodeBase64(nonce),
            ciphertext = encodeBase64(encrypted)
        )
    } else {
        HistoryHeader(
            version = VAULT_FORMAT_VERSION,
            kdfMemoryPowOfTwo = Argon2Config.POW_OF_TWO,
            kdfIterations = Argon2Config.ITERATIONS,
            kdfParallelism = Argon2Config.PARALLELISM,
            salt = encodeBase64(salt),
            nonce = encodeBase64(nonce),
            ciphertext = encodeBase64(encrypted)
        )
    }
    atomicWrite(historyFile, JSONOperator.encodeToString(header))
}

fun loadEncryptedHistory(key: ByteArray): History {
    val header: HistoryHeader = JSONOperator.decodeFromString(historyFile.readText())
    checkVersion(header.version)
    val nonce = decodeBase64(header.nonce)
    val ciphertext = decodeBase64(header.ciphertext)
    val decrypted = decrypt(ciphertext, key, nonce)
    return JSONOperator.decodeFromString(decrypted.decodeToString())
}
