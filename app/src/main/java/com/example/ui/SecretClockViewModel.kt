package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MiniApp
import com.example.data.VaultItem
import com.example.data.VaultMediaType
import com.example.data.VaultStorageRepository
import com.example.security.DisguiseManager
import com.example.security.OneDollarRecognizer
import com.example.security.Point2D
import com.example.security.SecurePrefsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class SecretClockUiState(
    val isSetupComplete: Boolean = false,
    val use24HourClock: Boolean = true,
    val isClockDisguised: Boolean = false,
    val gestureTemplate: List<Point2D> = emptyList(),
    val vaultItems: List<VaultItem> = emptyList(),
    val miniApps: List<MiniApp> = emptyList(),
    val isBusy: Boolean = false,
    val statusMessage: String? = null
)

class SecretClockViewModel(application: Application) : AndroidViewModel(application) {
    private val securePrefs = SecurePrefsRepository(application)
    val storageRepository = VaultStorageRepository(application, securePrefs)

    private val _uiState = MutableStateFlow(
        SecretClockUiState(
            isSetupComplete = securePrefs.isSetupComplete(),
            use24HourClock = securePrefs.is24HourClock(),
            isClockDisguised = DisguiseManager.isClockDisguised(application),
            gestureTemplate = securePrefs.getGestureTemplate(),
            vaultItems = storageRepository.loadVaultItems(),
            miniApps = storageRepository.getAllMiniApps()
        )
    )
    val uiState: StateFlow<SecretClockUiState> = _uiState.asStateFlow()

    fun toggleClockFormat() {
        val next = !_uiState.value.use24HourClock
        securePrefs.set24HourClock(next)
        _uiState.update { it.copy(use24HourClock = next) }
    }

    fun completeInitialSetup(patternDigits: List<Int>, rawGesturePoints: List<Point2D>) {
        val normalized = OneDollarRecognizer.normalizeTemplate(rawGesturePoints)
        securePrefs.savePattern(patternDigits)
        securePrefs.saveGestureTemplate(normalized)
        securePrefs.setSetupComplete(true)
        DisguiseManager.enableClockDisguise(getApplication())

        _uiState.update {
            it.copy(
                isSetupComplete = true,
                isClockDisguised = true,
                gestureTemplate = normalized
            )
        }
    }

    fun updatePattern(patternDigits: List<Int>) {
        securePrefs.savePattern(patternDigits)
        _uiState.update { it.copy(statusMessage = "Unlock pattern updated") }
    }

    fun updateGesture(rawGesturePoints: List<Point2D>) {
        val normalized = OneDollarRecognizer.normalizeTemplate(rawGesturePoints)
        securePrefs.saveGestureTemplate(normalized)
        _uiState.update {
            it.copy(
                gestureTemplate = normalized,
                statusMessage = "Secret gesture updated"
            )
        }
    }

    fun toggleDisguise(enableClockDisguise: Boolean) {
        if (enableClockDisguise) {
            DisguiseManager.enableClockDisguise(getApplication())
        } else {
            DisguiseManager.restoreSecretIcon(getApplication())
        }
        _uiState.update {
            it.copy(
                isClockDisguised = DisguiseManager.isClockDisguised(getApplication()),
                statusMessage = if (enableClockDisguise) "Disguised as Clock" else "Restored Secret Clock icon"
            )
        }
    }

    fun verifyPattern(patternDigits: List<Int>): Boolean {
        return securePrefs.verifyPattern(patternDigits)
    }

    fun matchesSecretGesture(rawStroke: List<Point2D>): Boolean {
        val template = _uiState.value.gestureTemplate
        if (template.isEmpty()) return false
        return OneDollarRecognizer.match(rawStroke, template).matched
    }

    fun importMedia(uris: List<Uri>, mediaType: VaultMediaType) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val updated = storageRepository.importDocuments(uris, mediaType)
            _uiState.update {
                it.copy(
                    vaultItems = updated,
                    isBusy = false,
                    statusMessage = "Imported ${uris.size} item(s) to private vault"
                )
            }
        }
    }

    fun deleteVaultItem(item: VaultItem) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val updated = storageRepository.deleteItem(item)
            _uiState.update {
                it.copy(
                    vaultItems = updated,
                    isBusy = false,
                    statusMessage = "Deleted from vault"
                )
            }
        }
    }

    fun exportToGallery(item: VaultItem) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val result = storageRepository.exportToGalleryMediaStore(item)
            _uiState.update {
                it.copy(
                    isBusy = false,
                    statusMessage = result.fold(
                        onSuccess = { name -> "Exported $name to Gallery" },
                        onFailure = { err -> err.message ?: "Export failed" }
                    )
                )
            }
        }
    }

    fun exportToSafUri(item: VaultItem, destUri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val result = storageRepository.exportToSafUri(item, destUri)
            _uiState.update {
                it.copy(
                    isBusy = false,
                    statusMessage = result.fold(
                        onSuccess = { name -> "Exported $name" },
                        onFailure = { err -> err.message ?: "Export failed" }
                    )
                )
            }
        }
    }

    fun getVaultFile(item: VaultItem): File = storageRepository.getStoredFile(item)

    fun getThumbFile(item: VaultItem): File? = storageRepository.getThumbFile(item)

    fun addCustomMiniApp(name: String, url: String) {
        if (name.isBlank() || url.isBlank()) return
        val updated = storageRepository.addCustomMiniApp(name, url)
        _uiState.update {
            it.copy(
                miniApps = updated,
                statusMessage = "Added ${name.trim()}"
            )
        }
    }

    fun removeCustomMiniApp(appId: String) {
        val updated = storageRepository.removeCustomMiniApp(appId)
        _uiState.update {
            it.copy(
                miniApps = updated,
                statusMessage = "Removed mini-app"
            )
        }
    }

    fun notifyMessage(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
