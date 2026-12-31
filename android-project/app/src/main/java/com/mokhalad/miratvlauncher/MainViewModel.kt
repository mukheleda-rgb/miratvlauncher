package com.mokhalad.miratvlauncher

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mokhalad.miratvlauncher.apps.AppRepository
import com.mokhalad.miratvlauncher.apps.InstalledTvApp
import com.mokhalad.miratvlauncher.device.DeviceInfoProvider
import com.mokhalad.miratvlauncher.device.DeviceInfoSnapshot
import com.mokhalad.miratvlauncher.device.StorageAnalyzer
import com.mokhalad.miratvlauncher.device.StorageSummary
import com.mokhalad.miratvlauncher.data.OnlineWallpaperRepository
import com.mokhalad.miratvlauncher.data.ScreensaverWallpaperController
import com.mokhalad.miratvlauncher.data.displayName
import com.mokhalad.miratvlauncher.data.supportsAutomatic
import com.mokhalad.miratvlauncher.settings.nextRotationIndex
import com.mokhalad.miratvlauncher.settings.referencedWallpaperFiles
import com.mokhalad.miratvlauncher.settings.OnlineWallpaper
import com.mokhalad.miratvlauncher.settings.WallpaperMode
import com.mokhalad.miratvlauncher.settings.WallpaperSource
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
    val onlineWallpapers = OnlineWallpaperRepository(application)
    private val _wallpaperLoading = MutableStateFlow(false)
    val wallpaperLoading = _wallpaperLoading.asStateFlow()
    private var wallpaperJob: Job? = null
    private val sportsCredential=java.io.File(application.noBackupFilesDir,"sportsdb_key")
    private val _sportsKey=MutableStateFlow(runCatching{sportsCredential.readText()}.getOrDefault(""))
    val sportsKey=_sportsKey.asStateFlow()
    private val tmdbCredential = java.io.File(application.noBackupFilesDir, "tmdb_read_token")
    private val _tmdbToken = MutableStateFlow(runCatching { tmdbCredential.readText().trim() }.getOrDefault(""))
    val tmdbToken = _tmdbToken.asStateFlow()
    fun setTmdbToken(value: String) {
        val clean = value.trim()
        if (clean.isNotEmpty() && !clean.matches(Regex("[A-Za-z0-9_.-]{16,1200}"))) return
        runCatching {
            if (clean.isEmpty()) tmdbCredential.delete() else tmdbCredential.writeText(clean)
        }.onSuccess { _tmdbToken.value = clean }
    }

    fun setSportsKey(key:String){
        val clean=key.trim()
        if(clean.isNotBlank()&&!clean.matches(Regex("[A-Za-z0-9_-]{1,100}")))return
        runCatching{sportsCredential.writeText(clean)}.onSuccess{_sportsKey.value=clean}
    }

    val settings: StateFlow<MiraSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, MiraSettings())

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

    private var refreshJob: Job? = null
    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) { appRepository.clearCaches(); refreshAll() }
    }
    init {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        runCatching { ContextCompat.registerReceiver(application, packageReceiver, filter, ContextCompat.RECEIVER_EXPORTED) }
        refreshAll()
    }

    override fun onCleared() {
        runCatching { getApplication<Application>().unregisterReceiver(packageReceiver) }
        super.onCleared()
    }

    fun refreshAll() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _isLoadingApps.value = true
            val caps = capabilityManager.inspect()
            _capabilities.value = caps
            _deviceInfo.value = deviceInfoProvider.capture()
            val loadedApps = appRepository.loadInstalledApps(caps.hasUsageStatsPermission)
            _apps.value = loadedApps
            val customInputs = settingsRepository.settingsFlow.first().customInputs
            _inputs.value = withContext(Dispatchers.IO) { tvInputRepository.loadInputs(customInputs) }
            _storageSummary.value = storageAnalyzer.analyze(loadedApps, caps.hasUsageStatsPermission)
            _isLoadingApps.value = false
        }
    }

    fun refreshCapabilitiesOnly() {
        val caps = capabilityManager.inspect()
        val usageChanged = caps.hasUsageStatsPermission != _capabilities.value.hasUsageStatsPermission
        _capabilities.value = caps
        _deviceInfo.value = deviceInfoProvider.capture()
        if (usageChanged) refreshAll()
        else viewModelScope.launch {
            val previous = _apps.value
            val refreshed = appRepository.refreshRecentUsage(previous, caps.hasUsageStatsPermission)
            if (_apps.value === previous) _apps.value = refreshed
        }
    }
    fun customizeInput(id: String, label: String, hidden: Boolean) {
        viewModelScope.launch {
            settingsRepository.update { s ->
                s.copy(customInputs = s.customInputs.filterNot { it.inputId == id } +
                    com.mokhalad.miratvlauncher.settings.CustomInputMeta(id, label.trim().take(40).ifBlank { null }, iconName = s.customInputs.firstOrNull { it.inputId == id }?.iconName ?: _inputs.value.firstOrNull { it.id == id }?.iconName ?: "hdmi", hidden = hidden))
            }
            _inputs.value = withContext(Dispatchers.IO) { tvInputRepository.loadInputs(settingsRepository.settingsFlow.first().customInputs) }
        }
    }

    fun refreshInputs() {
        viewModelScope.launch {
            _inputs.value = withContext(Dispatchers.IO) { tvInputRepository.loadInputs(settingsRepository.settingsFlow.first().customInputs) }
        }
    }

    /** A short press fetches a fresh online image or cycles saved/manual photos, never a file picker. */
    fun nextWallpaper() {
        if(wallpaperJob?.isActive == true) return
        val current=settings.value
        if(current.wallpaperMode==WallpaperMode.ROTATING && current.rotatingWallpapers.isNotEmpty()){
            updateSettings{it.copy(wallpaperRotationIndex=nextRotationIndex(it.wallpaperRotationIndex,it.rotatingWallpapers.size))}
        } else if(current.wallpaperMode==WallpaperMode.ONLINE && !current.onlineWallpaperSource.supportsAutomatic()) {
            val saved = current.savedOnlineWallpapers.filter { onlineWallpapers.file(it) != null }
            val matching = saved.filter { it.source == current.onlineWallpaperSource }.ifEmpty { saved }
            if (matching.isNotEmpty()) {
                val idx = matching.indexOfFirst { it.fileName == current.onlineWallpaper?.fileName }
                val next = matching[nextRotationIndex(idx, matching.size)]
                selectSavedWallpaper(next)
            }
        } else refreshOnlineWallpaper()
    }

    /** Persist the desired source before fetching so the scheduler can recover from outages.
     * Timer ticks never turn local wallpapers back into online mode. */
    fun refreshOnlineWallpaper(source: WallpaperSource? = null, automatic:Boolean=false):Job? {
        if (wallpaperJob?.isActive == true) return wallpaperJob
        wallpaperJob = viewModelScope.launch {
            _wallpaperLoading.value = true
            try {
                val current = settingsRepository.settingsFlow.first()
                val selected = source ?: current.onlineWallpaperSource
                if(automatic && current.wallpaperMode!=WallpaperMode.ONLINE)return@launch
                if(!selected.supportsAutomatic())return@launch
                if(!automatic)settingsRepository.update { it.copy(wallpaperMode=WallpaperMode.ONLINE,onlineWallpaperSource=selected) }
                val downloaded = onlineWallpapers.next(selected, current.onlineWallpaper?.takeIf{it.source==selected}?.title)
                // Don't overwrite a local wallpaper, or a source changed while the request was active.
                settingsRepository.update {
                    if(it.wallpaperMode==WallpaperMode.ONLINE && it.onlineWallpaperSource==selected)
                        it.copy(onlineWallpaper=downloaded)
                    else it
                }
                val updated = settingsRepository.settingsFlow.first()
                withContext(Dispatchers.IO) {
                    if(downloaded.fileName !in updated.referencedWallpaperFiles()) onlineWallpapers.file(downloaded)?.delete()
                    onlineWallpapers.cleanUnreferenced(updated.referencedWallpaperFiles())
                }
                if(!automatic)_statusMessage.value=null
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) {
                if(!automatic)_statusMessage.value = if (settings.value.languageCode == "ar") "تعذر جلب صورة جديدة؛ بقيت الخلفية الحالية. أعد المحاولة أو اختر مصدراً آخر." else "No new image available; current wallpaper retained. Retry or choose another source."
            } finally { _wallpaperLoading.value = false }
        }
        return wallpaperJob
    }

    private val _screensaverWallpaperLoading = MutableStateFlow(false)
    val screensaverWallpaperLoading = _screensaverWallpaperLoading.asStateFlow()
    private var screensaverWallpaperJob: Job? = null

    fun selectScreensaverSource(source: WallpaperSource?) {
        if (screensaverWallpaperJob?.isActive == true) return
        screensaverWallpaperJob = viewModelScope.launch {
            settingsRepository.update { it.copy(screensaverWallpaperSource = source) }
            if (source?.supportsAutomatic() == true) loadScreensaverWallpaper(force = false)
        }
    }

    fun nextScreensaverWallpaper() {
        if (screensaverWallpaperJob?.isActive == true) return
        screensaverWallpaperJob = viewModelScope.launch { loadScreensaverWallpaper(force = true) }
    }

    private suspend fun loadScreensaverWallpaper(force: Boolean) {
        _screensaverWallpaperLoading.value = true
        try {
            val ok = ScreensaverWallpaperController.refresh(getApplication<Application>(), settingsRepository, force)
            _statusMessage.value = if (ok) null else if (settings.value.languageCode == "ar")
                "تعذر جلب صورة شاشة التوقف؛ أعد المحاولة لاحقاً."
            else "Could not load a screensaver image. Retry later."
        } finally { _screensaverWallpaperLoading.value = false }
    }

    fun importScreensaverGooglePhotos(uris: List<android.net.Uri>) {
        if (uris.isEmpty() || screensaverWallpaperJob?.isActive == true) return
        screensaverWallpaperJob = viewModelScope.launch {
            _screensaverWallpaperLoading.value = true
            try {
                val count = ScreensaverWallpaperController.importGoogle(
                    getApplication<Application>(), settingsRepository, uris)
                val ar = settings.value.languageCode == "ar"
                _statusMessage.value = if (count > 0) {
                    if (ar) "تم حفظ $count صور لشاشة التوقف فقط." else "Saved $count photos for screensaver only."
                } else {
                    if (ar) "تعذر استيراد الصور." else "Could not import photos."
                }
            } finally { _screensaverWallpaperLoading.value = false }
        }
    }

    fun importProviderImage(uri: android.net.Uri, source: WallpaperSource) {
        importProviderImages(listOf(uri), source)
    }

    fun importProviderImages(uris: List<android.net.Uri>, source: WallpaperSource) {
        val batch = uris.distinct().take(20)
        if (batch.isEmpty() || wallpaperJob?.isActive == true) return
        wallpaperJob=viewModelScope.launch {
            _wallpaperLoading.value=true
            try {
                val imported = mutableListOf<OnlineWallpaper>()
                for (uri in batch) {
                    runCatching { onlineWallpapers.importImage(uri, source) }.getOrNull()?.let { imported += it }
                }
                if (imported.isEmpty()) error("No readable images")
                val active = imported.first()
                settingsRepository.update { current ->
                    val merged = (imported + current.savedOnlineWallpapers).distinctBy { a -> a.fileName }.take(20)
                    current.copy(
                        wallpaperMode = WallpaperMode.ONLINE,
                        onlineWallpaperSource = source,
                        onlineWallpaper = active,
                        onlineWallpaperIntervalMinutes = 0,
                        savedOnlineWallpapers = merged
                    )
                }
                val updated=settingsRepository.settingsFlow.first()
                withContext(Dispatchers.IO){onlineWallpapers.cleanUnreferenced(updated.referencedWallpaperFiles())}
                val ar = updated.languageCode == "ar"
                _statusMessage.value = if (imported.size == 1) {
                    if (ar) "تم استيراد الصورة من ${source.displayName()}." else "Imported 1 photo from ${source.displayName()}."
                } else {
                    if (ar) "تم استيراد ${imported.size} صور وحفظها للتبديل." else "Imported ${imported.size} photos and saved them for cycling."
                }
            } catch(c:kotlinx.coroutines.CancellationException){throw c}
            catch(e:Exception){_statusMessage.value=if(settings.value.languageCode=="ar")"تعذر استيراد الصورة" else "Could not import image"}
            finally{_wallpaperLoading.value=false}
        }
    }

    fun saveCurrentWallpaper() {
        viewModelScope.launch {
            val current = settingsRepository.settingsFlow.first()
            val asset = current.onlineWallpaper ?: return@launch
            if (onlineWallpapers.file(asset) == null) return@launch
            if (current.savedOnlineWallpapers.size >= 20 && current.savedOnlineWallpapers.none { it.fileName == asset.fileName }) {
                _statusMessage.value = if (current.languageCode == "ar") "المحفوظات ممتلئة (20 صورة)" else "Saved wallpapers are full (20 images)"
                return@launch
            }
            settingsRepository.update { it.copy(savedOnlineWallpapers = (it.savedOnlineWallpapers + asset).distinctBy { a -> a.fileName }) }
            _statusMessage.value = if (current.languageCode == "ar") "تم حفظ الخلفية" else "Wallpaper saved"
        }
    }

    fun selectSavedWallpaper(asset: OnlineWallpaper) {
        if (onlineWallpapers.file(asset) != null) updateSettings { it.copy(wallpaperMode = WallpaperMode.ONLINE, onlineWallpaper = asset.copy(capturedAt = System.currentTimeMillis()), onlineWallpaperSource = asset.source, onlineWallpaperIntervalMinutes=0) }
    }
    fun forgetSavedWallpaper(asset: OnlineWallpaper) {
        updateSettings { it.copy(savedOnlineWallpapers = it.savedOnlineWallpapers.filterNot { a -> a.fileName == asset.fileName }) }
    }

    fun saveAppOrder(order: List<String>) {
        updateSettings { current ->
            val complete = (order + current.manualAppOrder + _apps.value.map { it.packageName }).distinct()
            current.copy(manualAppOrder = complete, sortOrder = com.mokhalad.miratvlauncher.settings.AppSortOrder.MANUAL)
        }
    }

    fun updateSettings(transform: (MiraSettings) -> MiraSettings) {
        viewModelScope.launch {
            settingsRepository.update(transform)
        }
    }

    fun createFolder(name: String) {
        if (name.isBlank()) return
        updateSettings { current ->
            current.copy(folders = current.folders + com.mokhalad.miratvlauncher.settings.CustomFolder(java.util.UUID.randomUUID().toString(), name.trim().take(40)))
        }
    }
    fun deleteFolder(id: String) { updateSettings { it.copy(folders = it.folders.filterNot { f -> f.id == id }) } }
    fun toggleAppFolder(id: String, packageName: String) {
        updateSettings { current -> current.copy(folders = current.folders.map { f ->
            if (f.id != id) f else f.copy(packageNames = if (packageName in f.packageNames) f.packageNames - packageName else f.packageNames + packageName)
        }) }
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
            current.copy(manualAppOrder = baseOrder, sortOrder = com.mokhalad.miratvlauncher.settings.AppSortOrder.MANUAL)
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
