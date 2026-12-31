package com.mokhalad.miratvlauncher.system

import android.service.notification.NotificationListenerService

/** Grants access to active media sessions; deliberately does not inspect notifications. */
class MiraPlaybackListener : NotificationListenerService()
