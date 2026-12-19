package com.mokhalad.miratvlauncher.overlay

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import androidx.compose.ui.platform.ComposeView
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.mokhalad.miratvlauncher.MainActivity
import com.mokhalad.miratvlauncher.ui.MiraFontTheme
import com.mokhalad.miratvlauncher.apps.AppRepository
import com.mokhalad.miratvlauncher.apps.InstalledTvApp
import com.mokhalad.miratvlauncher.remote.RemoteKeyDiagnosticsBus
import com.mokhalad.miratvlauncher.remote.RemoteKeyMapper
import com.mokhalad.miratvlauncher.remote.RemoteGestureController
import com.mokhalad.miratvlauncher.settings.RemoteButtonBinding
import com.mokhalad.miratvlauncher.settings.OperationMode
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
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

    private val settingsState = MutableStateFlow(MiraSettings())
    private val currentSettings get() = settingsState.value
    private val handler = Handler(Looper.getMainLooper())
    private val gestures = RemoteGestureController(
        schedule = { millis, task ->
            val runnable = Runnable { task() }
            handler.postDelayed(runnable, millis)
            val cancel: () -> Unit = { handler.removeCallbacks(runnable) }
            cancel
        },
        dispatch = { binding -> executeBinding(binding) }
    )
    private var backCaptured = false
    private var overlayView: ComposeView? = null
    private var overlayLifecycleOwner: OverlayLifecycleOwner? = null
    private var dimmerView: View? = null

    private val _isOverlayVisible = MutableStateFlow(false)
    val isOverlayVisible: StateFlow<Boolean> = _isOverlayVisible.asStateFlow()

    private val _activeTab = MutableStateFlow(OverlayTab.QUICK)
    val activeTab: StateFlow<OverlayTab> = _activeTab.asStateFlow()

    private var refreshJob: Job? = null
    private val cachedFavoriteApps = MutableStateFlow<List<InstalledTvApp>>(emptyList())
    private val cachedInputs = MutableStateFlow<List<TvInputSource>>(emptyList())

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _serviceRunning.value = true

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        settingsRepository = SettingsRepository(this)
        appRepository = AppRepository(this)
        systemActions = SystemActionsHelper(this) { hideOverlay() }
        tvInputRepository = TvInputRepository(this, systemActions)
        capabilityManager = CapabilityManager(this)

        serviceScope.launch {
            settingsRepository.settingsFlow.collectLatest { settings ->
                val prev = settingsState.value
                settingsState.value = settings
                updateSoftwareDimmer(if (settings.operationMode == OperationMode.FULL_LAUNCHER || !settings.overlayEnabled) 0f else settings.softwareDimmerPercent)
                if (settings.operationMode == OperationMode.FULL_LAUNCHER || !settings.overlayEnabled) { gestures.clear(); hideOverlay() }
                if (_isOverlayVisible.value && (prev.favoritePackages != settings.favoritePackages || prev.customInputs != settings.customInputs)) refreshOverlayData()
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Privacy guarantee: we do NOT inspect window text, passwords, or log user activity.
    }

    override fun onInterrupt() {
        gestures.clear()
        hideOverlay()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (RemoteKeyDiagnosticsBus.testerActive.value) {
            gestures.clear()
            RemoteKeyDiagnosticsBus.emit(keyMapper.toDiagnosticLog(event, true, currentSettings))
            return false
        }
        if (event.keyCode == KeyEvent.KEYCODE_BACK && (_isOverlayVisible.value || backCaptured)) {
            if (event.action == KeyEvent.ACTION_DOWN) backCaptured = true
            if (event.action == KeyEvent.ACTION_UP) {
                backCaptured = false
                if (!event.isCanceled) hideOverlay()
            }
            return true
        }
        if (!currentSettings.overlayEnabled || currentSettings.operationMode == OperationMode.FULL_LAUNCHER ||
            keyMapper.isProtectedSystemKey(event.keyCode)) return false
        val key = RemoteGestureController.Key(event.deviceId, event.keyCode, event.scanCode)
        return when (event.action) {
            KeyEvent.ACTION_DOWN -> gestures.down(key, keyMapper.enabledBindings(currentSettings, event.keyCode, event.scanCode), event.repeatCount)
            KeyEvent.ACTION_UP -> gestures.up(key, event.isCanceled)
            else -> false
        }
    }

    private fun executeBinding(binding: RemoteButtonBinding) {
        if (RemoteKeyDiagnosticsBus.testerActive.value || currentSettings.operationMode == OperationMode.FULL_LAUNCHER || !currentSettings.overlayEnabled) return
        when (binding.action) {
            RemoteActionType.TOGGLE_MAIN_PANEL -> toggleOverlay(OverlayTab.QUICK)
            RemoteActionType.OPEN_FAVORITES_PANEL -> showOverlay(OverlayTab.FAVORITES)
            RemoteActionType.OPEN_PICTURE_SOUND_PANEL -> showOverlay(OverlayTab.PICTURE)
            RemoteActionType.OPEN_SYSTEM_QUICK_PANEL -> showOverlay(OverlayTab.SYSTEM)
            RemoteActionType.OPEN_INPUTS_PANEL -> showOverlay(OverlayTab.INPUTS)
            RemoteActionType.LAUNCH_APP -> { hideOverlay(); binding.targetPackage?.let { appRepository.launchApp(it) } }
            RemoteActionType.OPEN_HOME_LAUNCHER -> { hideOverlay(); openMainActivity("home") }
            RemoteActionType.OPEN_SETTINGS_SCREEN -> { hideOverlay(); openMainActivity("settings") }
            RemoteActionType.NONE -> Unit
        }
    }

    private fun refreshOverlayData() {
        refreshJob?.cancel()
        refreshJob = serviceScope.launch {
            val settings = currentSettings
            val all = appRepository.loadInstalledApps(capabilityManager.hasUsageStatsPermission())
            cachedFavoriteApps.value = settings.favoritePackages.mapNotNull { pkg -> all.find { it.packageName == pkg } }
            cachedInputs.value = withContext(Dispatchers.IO) { tvInputRepository.loadInputs(settings.customInputs) }
        }
    }

    fun toggleOverlay(tab: OverlayTab = OverlayTab.QUICK): Boolean =
        if (_isOverlayVisible.value) { hideOverlay(); true } else showOverlay(tab)

    fun showOverlay(tab: OverlayTab = OverlayTab.QUICK): Boolean {
        _activeTab.value = tab

        if (_isOverlayVisible.value && overlayView != null) return true
        if (!currentSettings.overlayEnabled || currentSettings.operationMode == OperationMode.FULL_LAUNCHER) return false

        refreshOverlayData()

        val owner = OverlayLifecycleOwner().apply { onCreate() }
        overlayLifecycleOwner = owner

        val view = ComposeView(this).apply {
            isFocusable = true
            isFocusableInTouchMode = true
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                val settings by settingsState.collectAsState()
                val activeTab by _activeTab.collectAsState()
                val favorites by cachedFavoriteApps.collectAsState()
                val inputs by cachedInputs.collectAsState()
                CompositionLocalProvider(LocalLayoutDirection provides if (settings.languageCode.startsWith("ar")) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                MiraFontTheme(settings) {
                FloatingSidebarOverlay(
                    settings = settings,
                    activeTab = activeTab,
                    onSelectTab = { _activeTab.value = it },
                    favoriteApps = favorites,
                    inputs = inputs,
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
                    onOpenDevice = { hideOverlay(); openMainActivity("device") },
                    onOpenStorage = { hideOverlay(); openMainActivity("storage") },
                    onClose = { hideOverlay() }
                )
                }
                }
            }
        }

        val density = resources.displayMetrics.density
        val widthPx = (currentSettings.overlayWidthDp.coerceIn(280f, 520f) * density).toInt()
        val gravity = when (currentSettings.overlaySide) {
            OverlaySide.LEFT -> Gravity.LEFT or Gravity.TOP
            OverlaySide.RIGHT -> Gravity.RIGHT or Gravity.TOP
            OverlaySide.END_EDGE -> (if (currentSettings.languageCode.startsWith("ar")) Gravity.LEFT else Gravity.RIGHT) or Gravity.TOP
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
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            this.gravity = gravity
            dimAmount = currentSettings.overlayBackdropDim.coerceIn(0f, 0.75f)
            flags = flags or WindowManager.LayoutParams.FLAG_DIM_BEHIND
            if (Build.VERSION.SDK_INT >= 31 && currentSettings.overlayBlurEnabled && !currentSettings.lowResourceMode &&
                windowManager.isCrossWindowBlurEnabled) {
                flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                setBlurBehindRadius((16 * density).toInt())
            }
        }

        val addResult = runCatching { windowManager.addView(view, params) }
        val added = addResult.isSuccess
        _overlayError.value = addResult.exceptionOrNull()?.let { it.javaClass.simpleName + ": " + (it.message ?: "Overlay not allowed") }

        if (added) {
            if (!currentSettings.disableAllEffects && !currentSettings.lowResourceMode) {
                val fromLeft = gravity and Gravity.HORIZONTAL_GRAVITY_MASK == Gravity.LEFT
                view.translationX = if (fromLeft) -widthPx.toFloat() else widthPx.toFloat()
                view.alpha = 0.6f
                view.animate().translationX(0f).alpha(1f)
                    .setDuration((180 / currentSettings.animationSpeedFactor.coerceIn(0.5f, 2f)).toLong()).start()
            }
            overlayView = view
            owner.onStart()
            _isOverlayVisible.value = true
            view.requestFocus()
        } else {
            owner.onDestroy()
            overlayLifecycleOwner = null
        }
        return added
    }

    fun hideOverlay() {
        val view = overlayView ?: return
        view.animate().cancel()
        runCatching { windowManager.removeView(view) }
        view.disposeComposition()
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
        gestures.clear()
        handler.removeCallbacksAndMessages(null)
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
        private val _overlayError = MutableStateFlow<String?>(null)
        val overlayError: StateFlow<String?> = _overlayError.asStateFlow()

        fun requestToggleOverlay(tab: OverlayTab = OverlayTab.QUICK): Boolean {
            val service = instance ?: return false
            if (service.currentSettings.operationMode == OperationMode.FULL_LAUNCHER || !service.currentSettings.overlayEnabled) return false
            return service.toggleOverlay(tab)
        }

        fun requestShowOverlay(tab: OverlayTab = OverlayTab.QUICK): Boolean {
            val service = instance ?: return false
            if (service.currentSettings.operationMode == OperationMode.FULL_LAUNCHER || !service.currentSettings.overlayEnabled) return false
            return service.showOverlay(tab)
        }

        fun requestHideOverlay() {
            instance?.hideOverlay()
        }
    }
}
