package com.mokhalad.miratvlauncher

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import com.mokhalad.miratvlauncher.remote.RemoteKeyDiagnosticsBus
import com.mokhalad.miratvlauncher.remote.RemoteKeyMapper
import com.mokhalad.miratvlauncher.overlay.MiraAccessibilityService
import kotlinx.coroutines.flow.MutableStateFlow
import android.view.MotionEvent
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mokhalad.miratvlauncher.ui.MiraLauncherRoot
import com.mokhalad.miratvlauncher.ui.MiraNavDestination
import com.mokhalad.miratvlauncher.ui.RemoteHoldReleaseGuard

class MainActivity : AppCompatActivity() {

    private val viewModel: MainViewModel by viewModels()
    private val destination = MutableStateFlow(MiraNavDestination.HOME to 0)
    private val lastInteraction = MutableStateFlow(0L)
    private val diagnosticsMapper = RemoteKeyMapper()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        destination.value = destinationFromIntent(intent) to (destination.value.second + 1)
        lastInteraction.value = System.currentTimeMillis()

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val navRequest by destination.collectAsStateWithLifecycle()
            val interactionAt by lastInteraction.collectAsStateWithLifecycle()

            LaunchedEffect(settings.languageCode) {
                val targetLocales = LocaleListCompat.forLanguageTags(settings.languageCode)
                if (AppCompatDelegate.getApplicationLocales() != targetLocales) {
                    AppCompatDelegate.setApplicationLocales(targetLocales)
                }
            }

            val direction = if (settings.languageCode.startsWith("ar")) {
                LayoutDirection.Rtl
            } else {
                LayoutDirection.Ltr
            }

            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                MiraLauncherRoot(
                    viewModel = viewModel,
                    initialDestination = navRequest.first,
                    navigationVersion = navRequest.second,
                    lastInteractionMs = interactionAt,
                    onUserActivity = { lastInteraction.value = System.currentTimeMillis() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        lastInteraction.value = System.currentTimeMillis()
        viewModel.refreshCapabilitiesOnly()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        lastInteraction.value = System.currentTimeMillis()
        destination.value = destinationFromIntent(intent) to (destination.value.second + 1)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        lastInteraction.value = System.currentTimeMillis()
        if (RemoteKeyDiagnosticsBus.testerActive.value && !MiraAccessibilityService.serviceRunning.value) {
            RemoteKeyDiagnosticsBus.emit(diagnosticsMapper.toDiagnosticLog(event, false, viewModel.settings.value))
        }
        if (RemoteHoldReleaseGuard.consume(event)) return true
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
        lastInteraction.value = System.currentTimeMillis()
        return super.dispatchTouchEvent(ev)
    }

    private fun destinationFromIntent(intent: Intent?): MiraNavDestination {
        return when (intent?.getStringExtra("start_destination")) {
            "settings" -> MiraNavDestination.SETTINGS
            "remote" -> MiraNavDestination.REMOTE
            "inputs" -> MiraNavDestination.INPUTS
            "device" -> MiraNavDestination.DEVICE
            "storage" -> MiraNavDestination.STORAGE
            else -> MiraNavDestination.HOME
        }
    }
}
