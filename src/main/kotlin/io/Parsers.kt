package noonewastaken.klock.io

import com.jsoizo.kotlincsv.csvReader
import com.jsoizo.kotlincsv.reader.withHeader

import kotlinx.datetime.*
import noonewastaken.klock.models.*

fun deriveTitleFromUrl(url: String): String {
    if (url.isBlank()) return "Imported entry"
    return try {
        val host = java.net.URI(url).host ?: return url
        host.removePrefix("www.")
            .substringBefore(".")
            .replaceFirstChar { it.uppercase() }
    } catch (_: Exception) {
        url
    }
}

fun isDuplicate(entry: Entry, existing: List<Entry>): Boolean {
    return existing.any { existingEntry ->
        val sameUsername = existingEntry.username == entry.username
        val sameIdentity = if (existingEntry.url != null && entry.url != null) {
            existingEntry.url.equals(entry.url, ignoreCase = true)
        } else {
            existingEntry.title.equals(entry.title, ignoreCase = true)
        }
        sameUsername && sameIdentity
    }
}

interface PasswordImporter {
    fun parse(csvContent: String): List<Entry>
}

class ChromiumImporter : PasswordImporter {
    override fun parse(csvContent: String): List<Entry> {
        val reader = csvReader()
        val rows: List<List<String>> = reader.readAll(csvContent)
        val records = rows.asSequence().withHeader().toList() // List<Map<String, String>>

        return records.map { row ->
            Entry(
                title = row["name"]?.ifBlank { null } ?: deriveTitleFromUrl(row["url"] ?: ""),
                url = row["url"]?.ifBlank { null },
                username = row["username"]?.ifBlank { null },
                password = row["password"] ?: "",
                remarks = row["note"]?.ifBlank { null } ?: "",
                createdAt = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()),
                updatedAt = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
            )
        }
    }
}

class FirefoxImporter : PasswordImporter {
    override fun parse(csvContent: String): List<Entry> {
        val reader = csvReader()
        val rows: List<List<String>> = reader.readAll(csvContent)
        val records = rows.asSequence().withHeader().toList() // List<Map<String, String>>

        return records.map { row ->
            val url = row["url"]?.ifBlank { null } ?: row["formActionOrigin"] ?: ""

            Entry(
                title = deriveTitleFromUrl(url),
                url = url.ifBlank { null },
                username = row["username"]?.ifBlank { null },
                password = row["password"] ?: "",
                remarks = "",
                createdAt = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()),
                updatedAt = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
            )
        }
    }
}

class SafariImporter : PasswordImporter {
    override fun parse(csvContent: String): List<Entry> {
        val reader = csvReader()
        val rows: List<List<String>> = reader.readAll(csvContent)
        val records = rows.asSequence().withHeader().toList() // List<Map<String, String>>

        return records.map { row ->
            Entry(
                title = row["Title"]?.ifBlank { null } ?: deriveTitleFromUrl(row["URL"] ?: ""),
                url = row["URL"]?.ifBlank { null },
                username = row["Username"]?.ifBlank { null },
                password = row["Password"] ?: "",
                remarks = row["Notes"]?.ifBlank { null } ?: "",
                createdAt = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()),
                updatedAt = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
            )
        }
    }
}

class BitwardenImporter : PasswordImporter {
    override fun parse(csvContent: String): List<Entry> {
        val reader = csvReader()
        val rows: List<List<String>> = reader.readAll(csvContent)
        val records = rows.asSequence().withHeader().toList() // List<Map<String, String>>

        return records
            .filter { it["type"]?.equals("login", ignoreCase = true) == true }
            .map { row ->
                val totp = row["login_totp"]?.ifBlank { null }
                val notes = buildString {
                    row["notes"]?.ifBlank { null }?.let { append(it) }
                    if (totp != null) {
                        if (isNotEmpty()) append("\n")
                        append("TOTP: $totp")
                    }
                }
                Entry(
                    title = row["name"]?.ifBlank { null } ?: deriveTitleFromUrl(row["login_uri"] ?: ""),
                    url = row["login_uri"]?.ifBlank { null },
                    username = row["login_username"]?.ifBlank { null },
                    password = row["login_password"] ?: "",
                    remarks = notes,
                    createdAt = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()),
                    updatedAt = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
                )
            }
    }
}
