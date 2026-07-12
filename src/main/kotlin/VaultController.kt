package noonewastaken.klock

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import noonewastaken.klock.io.addEntryToVault
import noonewastaken.klock.io.deleteEntryFromVault
import noonewastaken.klock.io.editEntryOnVault

import noonewastaken.klock.models.Entry
import noonewastaken.klock.io.readVault
import noonewastaken.klock.io.writeVault
import noonewastaken.klock.models.Vault

class VaultController {
    private val entries = mutableListOf<Entry>()

    fun entries(): List<Entry> = entries.toList()
    fun isEmpty(): Boolean = entries.isEmpty()

    fun addEntry(entry: Entry) {
        entries.add(entry)
        addEntryToVault(entry)
    }

    fun getEntryById(id: String): Entry? = entries.find { it.id == id }

    fun editEntry(id: String, entry: Entry) {
        val index = entries.indexOfFirst { it.id == id }
        if (index != -1) entries[index] = entry
        editEntryOnVault(id, entry)
    }

    fun deleteEntry(id: String) {
        entries.removeIf { it.id == id }
        deleteEntryFromVault(id)
    }

    fun getPassword(id: String): String? = entries().find { it.id == id }?.password

    suspend fun load() {
        val vault = withContext(Dispatchers.IO) {
            readVault()
        }
        entries.clear()
        entries.addAll(vault.entries)
    }
}