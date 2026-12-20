package com.mokhalad.miratvlauncher.system

import android.content.Context
import android.content.Intent
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import com.mokhalad.miratvlauncher.settings.CustomInputMeta

data class TvInputSource(
    val id: String,
    val label: String,
    val stateLabel: String,
    val isConnected: Boolean,
    val isPassthrough: Boolean,
    val isHidden: Boolean,
    val iconName: String
)

class TvInputRepository(
    private val context: Context,
    private val systemActions: SystemActionsHelper
) {
    fun loadInputs(customMeta: List<CustomInputMeta>): List<TvInputSource> {
        val metaMap = customMeta.associateBy { it.inputId }
        val manager = context.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager ?: return emptyList()

        return runCatching {
            manager.tvInputList.mapNotNull { info -> runCatching {
                val meta = metaMap[info.id]
                val state = runCatching { manager.getInputState(info.id) }.getOrDefault(TvInputManager.INPUT_STATE_DISCONNECTED)
                val (stateLabel, connected) = when (state) {
                    TvInputManager.INPUT_STATE_CONNECTED -> "Connected" to true
                    TvInputManager.INPUT_STATE_CONNECTED_STANDBY -> "Standby" to true
                    else -> "Disconnected" to false
                }
                val defaultLabel = info.loadLabel(context)?.toString()?.ifBlank { info.id } ?: info.id
                val defaultIcon = when (info.type) {
                    TvInputInfo.TYPE_HDMI -> "hdmi"
                    TvInputInfo.TYPE_TUNER -> "tv"
                    TvInputInfo.TYPE_COMPOSITE, TvInputInfo.TYPE_COMPONENT, TvInputInfo.TYPE_SCART -> "av"
                    else -> "input"
                }
                TvInputSource(
                    id = info.id,
                    label = meta?.customLabel?.ifBlank { defaultLabel } ?: defaultLabel,
                    stateLabel = stateLabel,
                    isConnected = connected,
                    isPassthrough = info.isPassthroughInput,
                    isHidden = meta?.hidden == true,
                    iconName = meta?.iconName ?: defaultIcon
                )
            }.getOrNull() }.sortedBy { it.label.lowercase() }
        }.getOrDefault(emptyList())
    }

    /**
     * Uses official Android TV Input Framework URI first.
     * On non-root Xiaomi Google TV firmware, direct switching may be restricted;
     * falls back cleanly to opening the official system input chooser.
     */
    fun switchToInput(inputId: String): Boolean {
        val uri = runCatching { TvContract.buildChannelUriForPassthroughInput(inputId) }.getOrElse { return systemActions.openInputChooserShortcut() }
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return systemActions.safeStart(intent) || systemActions.openInputChooserShortcut()
    }
}
