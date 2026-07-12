package noonewastaken.klock.models

import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Entry(
    val id: String = java.util.UUID.randomUUID().toString(),
    val title: String,
    val username: String? = null,
    val password: String,
    val remarks: String,
    val createdAt: LocalDateTime,
    val updatedAt: LocalDateTime
)

@Serializable
data class Vault(val entries: List<Entry> = listOf<Entry>())

@Serializable
enum class CopyableFields {
    @SerialName("username")
    USERNAME,

    @SerialName("password")
    PASSWORD,
}

@Serializable
data class Config(
    val theme: String? = null,
    val defaultCopyField: CopyableFields = CopyableFields.PASSWORD,
    val autoLockMinutes: Int = 5
)

@Serializable
data class HistoryEntry(
    val id: String,        // links to Entry.id in vault.pkeys
    val password: String,
    val changedAt: LocalDateTime
)

@Serializable
data class History(
    val version: Int = 1,
    val entries: List<HistoryEntry> = listOf<HistoryEntry>()
)