package noonewastaken.klock.controllers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.crypto.AEADBadTagException

import noonewastaken.klock.io.*
import noonewastaken.klock.models.CopyableFields
import noonewastaken.klock.models.Entry
import noonewastaken.klock.models.History
import noonewastaken.klock.models.HistoryEntry
import noonewastaken.klock.models.Vault

class VaultController {
    private var sessionKey: ByteArray? = null
    private var sessionSalt: ByteArray? = null
    private val entries = mutableListOf<Entry>()

    suspend fun setup(masterPassword: CharArray): Boolean {
        return try {
            val emptyVault = Vault(entries = emptyList())
            val emptyHistory = History(entries = emptyList())

            val secrets = withContext(Dispatchers.IO) {
                val s = saveEncryptedVault(emptyVault, masterPassword)
                saveEncryptedHistory(emptyHistory, s.key, s.salt)
                s
            }

            sessionKey = secrets.key
            sessionSalt = secrets.salt
            entries.clear()
            entries.addAll(emptyVault.entries)
            true
        } catch (e: Exception) {
            false
        } finally {
            masterPassword.fill(' ')
        }
    }

    suspend fun unlock(masterPassword: CharArray): Boolean {
        return try {
            val (vault, key, salt) = withContext(Dispatchers.IO) {
                val header = readHeader()
                val salt = decodeBase64(header.salt)
                val key = deriveKey(
                    masterPassword,
                    salt,
                    header.kdfMemoryPowOfTwo,
                    header.kdfIterations,
                    header.kdfParallelism
                )
                val vault = loadEncryptedVaultWithKey(key, header)
                Triple(vault, key, salt)
            }

            sessionKey = key
            sessionSalt = salt
            entries.clear()
            entries.addAll(vault.entries)
            true
        } catch (e: AEADBadTagException) {
            false
        } catch (e: Exception) {
            false
        } finally {
            masterPassword.fill(' ')
        }
    }

    fun lock() {
        sessionKey = null
        sessionSalt = null
        entries.clear()
    }

    fun entries(): List<Entry> = entries.toList()

    fun addEntry(entry: Entry): Boolean {
        val key = sessionKey ?: error("Vault is locked")
        return try {
            addEntryToVault(entry, key)
            entries.add(entry)
            true
        } catch (e: Exception) {
            false
        }
    }

    fun addEntries(newEntries: List<Entry>): Boolean {
        val key = sessionKey ?: error("Vault is locked")
        return try {
            addEntriesToVault(newEntries, key)
            entries.addAll(newEntries)
            true
        } catch (e: Exception) {
            false
        }
    }

    fun verifyStartupDotDirectory(): Boolean = verifyDotDirectory()

    fun getEntryById(id: String): Entry? = entries.find { it.id == id }

    fun editEntry(id: String, entry: Entry): Boolean {
        val key = sessionKey ?: error("Vault is locked")
        val salt = sessionSalt ?: error("Vault is locked")

        val original = entries.find { it.id == id }

        return try {
            editEntryOnVault(id, entry, key)
            val index = entries.indexOfFirst { it.id == id }
            if (index != -1) entries[index] = entry

            try {
                if (original != null && original.password != entry.password) {
                    addHistoryEntry(HistoryEntry(id, original.password, entry.updatedAt), key, salt)
                }
            } catch (e: Exception) {
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    fun deleteEntry(id: String): Boolean {
        val key = sessionKey ?: error("Vault is locked")

        return try {
            deleteEntryFromVault(id, key)
            entries.removeIf { it.id == id }
            true
        } catch (e: Exception) {
            false
        }
    }

    fun defaultCopyField(): CopyableFields =
        try {
            loadConfig().defaultCopyField
        } catch (e: Exception) {
            CopyableFields.PASSWORD
        }

    fun getCopyValue(id: String): String? {
        val entry = entries().find { it.id == id } ?: return null
        return when (defaultCopyField()) {
            CopyableFields.USERNAME -> entry.username
            CopyableFields.PASSWORD -> entry.password
        }
    }
}