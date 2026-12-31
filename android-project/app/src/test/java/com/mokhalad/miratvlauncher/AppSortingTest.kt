package com.mokhalad.miratvlauncher

import com.mokhalad.miratvlauncher.apps.InstalledTvApp
import com.mokhalad.miratvlauncher.apps.sortInstalledApps
import com.mokhalad.miratvlauncher.settings.*
import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class AppSortingTest {
    private val apps = listOf(
        InstalledTvApp("b", "Beta", "", false, false, 20L, 40L, 30L),
        InstalledTvApp("a", "Alpha", "", false, false, 10L, 20L, 50L),
        InstalledTvApp("c", "Charlie", "", false, false, 30L, 10L, 10L)
    )

    @Test fun allSortOrdersKeepExistingManualOrderAndFilter() {
        val baseline = MiraSettings(manualAppOrder = listOf("b", "c", "a"))
        fun sorted(order: AppSortOrder) =
            sortInstalledApps(apps, baseline.copy(sortOrder = order)).map { it.packageName }
        assertEquals(listOf("a", "b", "c"), sorted(AppSortOrder.NAME))
        assertEquals(listOf("c", "b", "a"), sorted(AppSortOrder.INSTALL_DATE))
        assertEquals(listOf("a", "b", "c"), sorted(AppSortOrder.SIZE))
        assertEquals(listOf("b", "a", "c"), sorted(AppSortOrder.RECENT_USAGE))
        assertEquals(listOf("b", "c", "a"), sorted(AppSortOrder.MANUAL))
        val hidden = baseline.copy(sortOrder = AppSortOrder.SIZE, hiddenPackages = setOf("a"))
        assertEquals(listOf("b", "c"), sortInstalledApps(apps, hidden).map { it.packageName })
        assertEquals(listOf("a"), sortInstalledApps(apps, hidden, "alpha", true).map { it.packageName })
        val restored = Json.decodeFromString<MiraSettings>(Json.encodeToString(hidden)).sanitized()
        assertEquals(AppSortOrder.SIZE, restored.sortOrder)
    }
}
