package com.mokhalad.miratvlauncher.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.mokhalad.miratvlauncher.settings.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Shared by the settings screen, in-app screensaver and system Dream.
 * The independent cache namespace prevents home cleanup from touching downloaded saver photos. */
internal object ScreensaverWallpaperController {
    private val lock = Mutex()

    suspend fun refresh(context: Context, settingsRepo: SettingsRepository, force: Boolean): Boolean =
        lock.withLock {
            val current = settingsRepo.settingsFlow.first()
            val source = current.screensaverWallpaperSource ?: return@withLock false
            if (!source.supportsAutomatic()) return@withLock false
            val repo = OnlineWallpaperRepository(context, screensaver = true)
            val latest = current.screensaverProviderAssets()
                .filter { repo.file(it) != null }.maxByOrNull { it.capturedAt }
            if (!force && latest != null) {
                val interval = current.screensaverOnlineIntervalMinutes
                if (interval == 0 || System.currentTimeMillis() - latest.capturedAt < interval * 60_000L)
                    return@withLock true
            }
            try {
                val downloaded = repo.next(source, latest?.title)
                settingsRepo.update { saved ->
                    if (saved.screensaverWallpaperSource != source) saved else saved.copy(
                        screensaverOnlineWallpapers = (listOf(downloaded) + saved.screensaverOnlineWallpapers
                            .filterNot { it.source == source && it.title == downloaded.title }).take(8))
                }
                val updated = settingsRepo.settingsFlow.first()
                withContext(Dispatchers.IO) {
                    if (downloaded.fileName !in updated.screensaverProviderFiles()) repo.file(downloaded)?.delete()
                    repo.cleanUnreferenced(updated.screensaverProviderFiles())
                }
                updated.screensaverOnlineWallpapers.any { it.fileName == downloaded.fileName }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { Log.w("MiraSaver", "Cannot refresh screensaver source", e); false }
        }

    suspend fun importGoogle(context: Context, settingsRepo: SettingsRepository, uris: List<Uri>): Int =
        lock.withLock {
            val repo = OnlineWallpaperRepository(context, screensaver = true)
            val imported = mutableListOf<OnlineWallpaper>()
            for (uri in uris.distinct().take(20)) {
                try { imported += repo.importImage(uri, WallpaperSource.GOOGLE_PHOTOS) }
                catch (e: CancellationException) { throw e }
                catch (e: Exception) { Log.w("MiraSaver", "Cannot import selected photo", e) }
            }
            if (imported.isNotEmpty()) {
                settingsRepo.update { it.copy(
                    screensaverWallpaperSource = WallpaperSource.GOOGLE_PHOTOS,
                    screensaverGoogleWallpapers = (imported + it.screensaverGoogleWallpapers)
                        .distinctBy { asset -> asset.fileName }.take(20)
                ) }
                val keep = settingsRepo.settingsFlow.first().screensaverProviderFiles()
                withContext(Dispatchers.IO) { repo.cleanUnreferenced(keep) }
            }
            imported.size
        }
}
