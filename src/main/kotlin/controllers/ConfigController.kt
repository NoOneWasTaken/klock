package noonewastaken.klock.controllers

import noonewastaken.klock.io.configFile
import noonewastaken.klock.io.loadConfig
import noonewastaken.klock.io.saveConfig
import noonewastaken.klock.models.Config

class ConfigController {
    private var config: Config = try {
        loadConfig()
    } catch (_: Exception) {
        Config()
    }

    fun current(): Config = config

    fun setTheme(theme: String): Boolean = update { it.copy(theme = theme) }

    fun setAutoLockMinutes(minutes: Int): Boolean = update { it.copy(autoLockMinutes = minutes) }

    fun setMasterPasswordHint(hint: String?): Boolean = update { it.copy(masterPasswordHint = hint) }

    private fun update(change: (Config) -> Config): Boolean {
        val onDisk = if (configFile.exists()) {
            try {
                loadConfig()
            } catch (_: Exception) {
                return false
            }
        } else Config()

        return try {
            val updated = change(onDisk)
            saveConfig(updated)
            config = updated
            true
        } catch (_: Exception) {
            false
        }
    }
}
