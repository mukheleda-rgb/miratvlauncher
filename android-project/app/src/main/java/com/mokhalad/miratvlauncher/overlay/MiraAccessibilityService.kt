package com.mokhalad.miratvlauncher.overlay

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.mokhalad.miratvlauncher.MainActivity
import com.mokhalad.miratvlauncher.apps.AppRepository
import com.mokhalad.miratvlauncher.apps.InstalledTvApp
import com.mokhalad.miratvlauncher.remote.RemoteKeyDiagnosticsBus
import com.mokhalad.miratvlauncher.remote.RemoteKeyMapper
import com.mokhalad.miratvlauncher.settings.MiraSettings
import com.mokhalad.miratvlauncher.settings.OverlaySide
import com.mokhalad.miratvlauncher.settings.RemoteActionType
import com.mokhalad.miratvlauncher.settings.SettingsRepository
import com.mokhalad.miratvlauncher.system.CapabilityManager
import com.mokhalad.miratvlauncher.system.SystemActionsHelper
import com.mokhalad.miratvlauncher.system.TvInputRepository
import com.mokhalad.miratvlauncher.system.TvInputSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

enum class OverlayTab {
    QUICK, FAVORITES, PICTURE, SOUND, INPUTS, SYSTEM
}

class MiraAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var appRepository: AppRepository
    private lateinit var systemActions: SystemActionsHelper
    private lateinit var tvInputRepository: TvInputRepository
    private lateinit var capabilityManager: CapabilityManager
    private val keyMapper = RemoteKeyMapper()

    private var currentSettings = MiraSettings()
    private var overlayView: ComposeView? = null
    private var overlayLifecycleOwner: OverlayLifecycleOwner? = null
    private var dimmerView: View? = null

    private val _isOverlayVisible = MutableStateFlow(false)
    val isOverlayVisible: StateFlow<Boolean> = _isOverlayVisible.asStateFlow()

    private val _activeTab = MutableStateFlow(OverlayTab.QUICK)
    val activeTab: StateFlow<OverlayTab> = _activeTab.asStateFlow()

    private var cachedFavoriteApps: List<InstalledTvApp> = emptyList()
    private var cachedInputs: List<TvInputSource> = emptyList()

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _serviceRunning.value = true

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        settingsRepository = SettingsRepository(this)
        appRepository = AppRepository(this)
        systemActions = SystemActionsHelper(this)
        tvInputRepository = TvInputRepository(this, systemActions)
        capabilityManager = CapabilityManager(this)

        serviceScope.launch {
            settingsRepository.settingsFlow.collectLatest { settings ->
                currentSettings = settings
                updateSoftwareDimmer(settings.softwareDimmerPercent)
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Privacy guarantee: we do NOT inspect window text, passwords, or log user activity.
    }

    override fun onInterrupt() {
        hideOverlay()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val log = keyMapper.toDiagnosticLog(event, receivedByAccessibility = true, settings = currentSettings)
        RemoteKeyDiagnosticsBus.emit(log)

        // Never block remote keys while user is inspecting raw codes in Remote Key Tester.
        if (RemoteKeyDiagnosticsBus.testerActive.value) {
            return false
        }

        // Handle Back button strictly to dismiss our own open overlay without hijacking system Back.
        if (_isOverlayVisible.value && event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
            hideOverlay()
            return true
        }

        // Never intercept protected system keys (Power, Home, Volume, D-pad).
        if (keyMapper.isProtectedSystemKey(event.keyCode)) {
            return false
        }

        val pressType = keyMapper.detectPressType(event) ?: return false
        val binding = keyMapper.findBindingForEvent(currentSettings, event.keyCode, event.scanCode, pressType)
            ?: return false

        when (binding.action) {
            RemoteActionType.TOGGLE_MAIN_PANEL -> toggleOverlay(OverlayTab.QUICK)
            RemoteActionType.OPEN_FAVORITES_PANEL -> showOverlay(OverlayTab.FAVORITES)
            RemoteActionType.OPEN_PICTURE_SOUND_PANEL -> showOverlay(OverlayTab.PICTURE)
            RemoteActionType.OPEN_SYSTEM_QUICK_PANEL -> showOverlay(OverlayTab.SYSTEM)
            RemoteActionType.OPEN_INPUTS_PANEL -> showOverlay(OverlayTab.INPUTS)
            RemoteActionType.LAUNCH_APP -> {
                binding.targetPackage?.let { appRepository.launchApp(it) }
            }
            RemoteActionType.OPEN_HOME_LAUNCHER -> openMainActivity("home")
            RemoteActionType.OPEN_SETTINGS_SCREEN -> openMainActivity("settings")
            RemoteActionType.NONE -> return false
        }
        return true
    }

    fun toggleOverlay(tab: OverlayTab = OverlayTab.QUICK) {
        if (_isOverlayVisible.value) {
            hideOverlay()
        } else {
            showOverlay(tab)
        }
    }

    fun showOverlay(tab: OverlayTab = OverlayTab.QUICK) {
        _activeTab.value = tab

        if (_isOverlayVisible.value && overlayView != null) {
            return
        }

        // Load favorites and inputs asynchronously without blocking overlay animation or full app list.
        serviceScope.launch {
            val all = appRepository.loadInstalledApps(capabilityManager.hasUsageStatsPermission())
            cachedFavoriteApps = all.filter { it.packageName in currentSettings.favoritePackages }
            cachedInputs = tvInputRepository.loadInputs(currentSettings.customInputs)
        }

        val owner = OverlayLifecycleOwner().apply { onCreate() }
        overlayLifecycleOwner = owner

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                FloatingSidebarOverlay(
                    settings = currentSettings,
                    activeTab = _activeTab.value,
                    onSelectTab = { _activeTab.value = it },
                    favoriteApps = cachedFavoriteApps,
                    inputs = cachedInputs,
                    systemActions = systemActions,
                    onLaunchApp = { pkg ->
                        hideOverlay()
                        appRepository.launchApp(pkg)
                    },
                    onSwitchInput = { id ->
                        hideOverlay()
                        tvInputRepository.switchToInput(id)
                    },
                    onUpdateDimmer = { percent ->
                        serviceScope.launch {
                            settingsRepository.update { it.copy(softwareDimmerPercent = percent) }
                        }
                    },
                    onOpenFullSettings = {
                        hideOverlay()
                        openMainActivity("settings")
                    },
                    onClose = { hideOverlay() }
                )
            }
        }

        val density = resources.displayMetrics.density
        val widthPx = (currentSettings.overlayWidthDp.coerceIn(280f, 520f) * density).toInt()
        val gravity = when (currentSettings.overlaySide) {
            OverlaySide.LEFT -> Gravity.START or Gravity.TOP
            OverlaySide.RIGHT -> Gravity.END or Gravity.TOP
            OverlaySide.END_EDGE -> Gravity.END or Gravity.TOP
        }

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_SYSTEM_ALERT
        }

        // Non-blocking flags allow the underlying streaming app (YouTube, Netflix, etc.) to keep playing.
        val params = WindowManager.LayoutParams(
            widthPx,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            this.gravity = gravity
            dimAmount = currentSettings.overlayBackdropDim.coerceIn(0f, 0.75f)
            flags = flags or WindowManager.LayoutParams.FLAG_DIM_BEHIND
        }

        val added = runCatching {
            windowManager.addView(view, params)
            true
        }.getOrDefault(false)

        if (added) {
            overlayView = view
            owner.onStart()
            _isOverlayVisible.value = true
            view.requestFocus()
        } else {
            owner.onDestroy()
            overlayLifecycleOwner = null
        }
    }

    fun hideOverlay() {
        val view = overlayView ?: return
        runCatching { windowManager.removeView(view) }
        overlayLifecycleOwner?.onStop()
        overlayLifecycleOwner?.onDestroy()
        overlayView = null
        overlayLifecycleOwner = null
        _isOverlayVisible.value = false
    }

    private fun updateSoftwareDimmer(percent: Float) {
        val clamped = percent.coerceIn(0f, 0.7f)
        if (clamped <= 0.01f) {
            dimmerView?.let { runCatching { windowManager.removeView(it) } }
            dimmerView = null
            return
        }

        val alphaByte = (clamped * 255).toInt()
        val color = AndroidColor.argb(alphaByte, 0, 0, 0)

        if (dimmerView == null) {
            val view = View(this).apply { setBackgroundColor(color) }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )
            if (runCatching { windowManager.addView(view, params) }.isSuccess) {
                dimmerView = view
            }
        } else {
            dimmerView?.setBackgroundColor(color)
        }
    }

    private fun openMainActivity(destination: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra("start_destination", destination)
        }
        startActivity(intent)
    }

    override fun onDestroy() {
        hideOverlay()
        dimmerView?.let { runCatching { windowManager.removeView(it) } }
        dimmerView = null
        serviceScope.cancel()
        _serviceRunning.value = false
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var instance: MiraAccessibilityService? = null

        private val _serviceRunning = MutableStateFlow(false)
        val serviceRunning: StateFlow<Boolean> = _serviceRunning.asStateFlow()

        fun requestToggleOverlay(tab: OverlayTab = OverlayTab.QUICK): Boolean {
            val service = instance ?: return false
            service.toggleOverlay(tab)
            return true
        }

        fun requestShowOverlay(tab: OverlayTab = OverlayTab.QUICK): Boolean {
            val service = instance ?: return false
            service.showOverlay(tab)
            return true
        }

        fun requestHideOverlay() {
            instance?.hideOverlay()
        }
    }
}
