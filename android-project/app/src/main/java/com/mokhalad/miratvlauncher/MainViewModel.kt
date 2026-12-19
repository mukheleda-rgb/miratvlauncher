package com.mokhalad.miratvlauncher

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mokhalad.miratvlauncher.apps.AppRepository
import com.mokhalad.miratvlauncher.apps.InstalledTvApp
import com.mokhalad.miratvlauncher.device.DeviceInfoProvider
import com.mokhalad.miratvlauncher.device.DeviceInfoSnapshot
import com.mokhalad.miratvlauncher.device.StorageAnalyzer
import com.mokhalad.miratvlauncher.device.StorageSummary
import com.mokhalad.miratvlauncher.settings.MiraSettings
import com.mokhalad.miratvlauncher.settings.RemoteActionType
import com.mokhalad.miratvlauncher.settings.RemoteButtonBinding
import com.mokhalad.miratvlauncher.settings.RemoteButtonId
import com.mokhalad.miratvlauncher.settings.RemotePressType
import com.mokhalad.miratvlauncher.settings.SettingsRepository
import com.mokhalad.miratvlauncher.system.CapabilityManager
import com.mokhalad.miratvlauncher.system.DeviceCapabilities
import com.mokhalad.miratvlauncher.system.SystemActionsHelper
import com.mokhalad.miratvlauncher.system.TvInputRepository
import com.mokhalad.miratvlauncher.system.TvInputSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    val settingsRepository = SettingsRepository(application)
    val appRepository = AppRepository(application)
    val systemActions = SystemActionsHelper(application)
    val capabilityManager = CapabilityManager(application)
    val tvInputRepository = TvInputRepository(application, systemActions)
    private val deviceInfoProvider = DeviceInfoProvider(application)
    private val storageAnalyzer = StorageAnalyzer(application)

    val settings: StateFlow<MiraSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MiraSettings())

    private val _apps = MutableStateFlow<List<InstalledTvApp>>(emptyList())
    val apps: StateFlow<List<InstalledTvApp>> = _apps.asStateFlow()

    private val _inputs = MutableStateFlow<List<TvInputSource>>(emptyList())
    val inputs: StateFlow<List<TvInputSource>> = _inputs.asStateFlow()

    private val _capabilities = MutableStateFlow(capabilityManager.inspect())
    val capabilities: StateFlow<DeviceCapabilities> = _capabilities.asStateFlow()

    private val _deviceInfo = MutableStateFlow(deviceInfoProvider.capture())
    val deviceInfo: StateFlow<DeviceInfoSnapshot> = _deviceInfo.asStateFlow()

    private val _storageSummary = MutableStateFlow<StorageSummary?>(null)
    val storageSummary: StateFlow<StorageSummary?> = _storageSummary.asStateFlow()

    private val _isLoadingApps = MutableStateFlow(true)
    val isLoadingApps: StateFlow<Boolean> = _isLoadingApps.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        refreshAll()
    }

    fun refreshAll() {
        viewModelScope.launch {
            _isLoadingApps.value = true
            val caps = capabilityManager.inspect()
            _capabilities.value = caps
            _deviceInfo.value = deviceInfoProvider.capture()
            val loadedApps = appRepository.loadInstalledApps(caps.hasUsageStatsPermission)
            _apps.value = loadedApps
            _inputs.value = tvInputRepository.loadInputs(settings.value.customInputs)
            _storageSummary.value = storageAnalyzer.analyze(loadedApps, caps.hasUsageStatsPermission)
            _isLoadingApps.value = false
        }
    }

    fun refreshCapabilitiesOnly() {
        _capabilities.value = capabilityManager.inspect()
        _deviceInfo.value = deviceInfoProvider.capture()
    }

    fun updateSettings(transform: (MiraSettings) -> MiraSettings) {
        viewModelScope.launch {
            settingsRepository.update(transform)
        }
    }

    fun toggleFavorite(packageName: String) {
        updateSettings { current ->
            val updated = if (packageName in current.favoritePackages) {
                current.favoritePackages - packageName
            } else {
                current.favoritePackages + packageName
            }
            current.copy(favoritePackages = updated)
        }
    }

    fun toggleHidden(packageName: String) {
        updateSettings { current ->
            val updated = if (packageName in current.hiddenPackages) {
                current.hiddenPackages - packageName
            } else {
                current.hiddenPackages + packageName
            }
            current.copy(hiddenPackages = updated)
        }
    }

    fun moveAppInOrder(packageName: String, delta: Int) {
        updateSettings { current ->
            val baseOrder = current.manualAppOrder.ifEmpty { _apps.value.map { it.packageName } }.toMutableList()
            if (packageName !in baseOrder) baseOrder.add(packageName)
            val idx = baseOrder.indexOf(packageName)
            val target = (idx + delta).coerceIn(0, baseOrder.lastIndex)
            if (idx != target) {
                baseOrder.removeAt(idx)
                baseOrder.add(target, packageName)
            }
            current.copy(manualAppOrder = baseOrder)
        }
    }

    fun updateRemoteBinding(
        buttonId: RemoteButtonId,
        pressType: RemotePressType,
        action: RemoteActionType,
        customKeyCode: Int? = null,
        customScanCode: Int? = null,
        targetPackage: String? = null
    ) {
        updateSettings { current ->
            val others = current.remoteBindings.filterNot {
                it.buttonId == buttonId && it.pressType == pressType
            }
            val updated = others + RemoteButtonBinding(
                buttonId = buttonId,
                pressType = pressType,
                action = action,
                targetPackage = targetPackage,
                customKeyCode = customKeyCode,
                customScanCode = customScanCode,
                enabled = action != RemoteActionType.NONE
            )
            current.copy(remoteBindings = updated)
        }
    }

    fun calibrateButton(buttonId: RemoteButtonId, keyCode: Int, scanCode: Int) {
        val mapper = com.mokhalad.miratvlauncher.remote.RemoteKeyMapper()
        if (mapper.isProtectedSystemKey(keyCode) || (keyCode == 0 && scanCode == 0)) return
        updateSettings { current ->
            val conflict = current.remoteBindings.any {
                it.buttonId != buttonId && (
                    (scanCode != 0 && it.customScanCode == scanCode) ||
                    (keyCode != 0 && it.customKeyCode == keyCode && (scanCode == 0 || it.customScanCode == null))
                )
            }
            if (conflict) {
                _statusMessage.value = "Key is already assigned to another color."
                current
            } else {
                val existing = current.remoteBindings.filter { it.buttonId == buttonId }.ifEmpty {
                    MiraSettings.defaultRemoteBindings().filter { it.buttonId == buttonId }
                }
                current.copy(remoteBindings = current.remoteBindings.filterNot { it.buttonId == buttonId } +
                    existing.map { it.copy(customKeyCode = keyCode.takeIf { it != 0 }, customScanCode = scanCode.takeIf { it != 0 }) })
            }
        }
    }

    fun resetRemoteDefaults() {
        updateSettings { it.copy(remoteBindings = MiraSettings.defaultRemoteBindings()) }
        _statusMessage.value = "Remote button defaults restored."
    }

    fun resetAllSettings() {
        viewModelScope.launch {
            settingsRepository.resetToDefaults()
            _statusMessage.value = "All settings reset to defaults."
        }
    }

    fun exportSettingsJson(): String = settingsRepository.exportToJson(settings.value)

    fun importSettingsJson(raw: String) {
        viewModelScope.launch {
            val result = settingsRepository.importFromJson(raw)
            _statusMessage.value = if (result.isSuccess) {
                "Settings imported successfully."
            } else {
                "Invalid JSON backup: ${result.exceptionOrNull()?.message}"
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }
}
