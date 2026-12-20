package com.mokhalad.miratvlauncher.system

import android.service.dreams.DreamService
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.mokhalad.miratvlauncher.overlay.OverlayLifecycleOwner
import com.mokhalad.miratvlauncher.settings.MiraSettings
import com.mokhalad.miratvlauncher.settings.SettingsRepository
import com.mokhalad.miratvlauncher.theme.MiraThemeEngine
import com.mokhalad.miratvlauncher.ui.MiraFontTheme
import com.mokhalad.miratvlauncher.ui.MiraScreensaver
import java.io.File

/**
 * Optional Android TV system screensaver (DreamService) reusing MIRA's ambient screensaver.
 * Users can select "MIRA TV" in Android TV System Settings -> Ambient Mode / Screensaver where supported.
 */
class MiraDreamService : DreamService() {
    private var lifecycleOwner: OverlayLifecycleOwner? = null

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = true
        isFullscreen = true
        isScreenBright = true

        val owner = OverlayLifecycleOwner().apply { onCreate() }
        lifecycleOwner = owner
        val settingsRepo = SettingsRepository(applicationContext)
        val sportsKey = runCatching {
            File(applicationContext.noBackupFilesDir, "sportsdb_key").readText().trim()
        }.getOrDefault("")

        val composeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                val settings by settingsRepo.settingsFlow.collectAsState(initial = MiraSettings())
                val isArabic = settings.languageCode.startsWith("ar")
                val sysDark = isSystemInDarkTheme()
                val palette = remember(settings.themeId, settings.appearanceMode, sysDark) {
                    MiraThemeEngine.resolve(settings.themeId, settings.appearanceMode, sysDark)
                }
                val direction = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
                CompositionLocalProvider(LocalLayoutDirection provides direction) {
                    MiraFontTheme(settings, paletteOverride = palette) {
                        MiraScreensaver(
                            settings = settings,
                            palette = palette,
                            isArabic = isArabic,
                            sportsKey = sportsKey,
                            onDismiss = { finish() }
                        )
                    }
                }
            }
        }
        setContentView(composeView)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        lifecycleOwner?.onStart()
    }

    override fun onDreamingStopped() {
        lifecycleOwner?.onStop()
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        lifecycleOwner?.onDestroy()
        lifecycleOwner = null
        super.onDetachedFromWindow()
    }
}
