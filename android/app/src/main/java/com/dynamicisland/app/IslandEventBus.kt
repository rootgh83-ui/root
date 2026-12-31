package com.dynamicisland.app

import android.app.PendingIntent
import android.app.RemoteInput
import android.graphics.Bitmap
import android.media.session.MediaController
import android.os.Handler
import android.os.Looper

enum class ActivityType {
    CALL,
    MUSIC,
    TIMER,
    NOTIFICATION
}

data class MediaInfo(
    val title: String,
    val artist: String,
    val isPlaying: Boolean,
    val albumArt: Bitmap?,
    val durationMs: Long,
    val positionMs: Long,
    val controller: MediaController?
)

data class NotificationInfo(
    val key: String,
    val appLabel: String,
    val sender: String,
    val text: String,
    val avatar: Bitmap?,
    val replyIntent: PendingIntent?,
    val remoteInput: RemoteInput?,
    val isSimulated: Boolean = false
)

data class CallInfo(
    val key: String,
    val callerName: String,
    val subtitle: String,
    val avatar: Bitmap?,
    val answerIntent: PendingIntent?,
    val declineIntent: PendingIntent?,
    val isIncoming: Boolean = true,
    val isSimulated: Boolean = false
)

data class TimerInfo(
    val label: String,
    val totalSec: Int,
    val remainingSec: Int,
    val isPaused: Boolean
)

object IslandEventBus {
    interface Listener {
        fun onMediaChanged(media: MediaInfo?)
        fun onNotificationPosted(notification: NotificationInfo)
        fun onNotificationRemoved(key: String)
        fun onIncomingCall(call: CallInfo)
        fun onCallAnswered(key: String?)
        fun onCallEnded(key: String?)
        fun onTimerStarted(label: String, totalSec: Int)
        fun onSettingsChanged()
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val listeners = mutableSetOf<Listener>()

    @Volatile
    var isOverlayRunning: Boolean = false

    @Volatile
    var isNotificationListenerConnected: Boolean = false

    @Volatile
    var currentMedia: MediaInfo? = null

    fun register(listener: Listener) {
        mainHandler.post {
            listeners.add(listener)
            currentMedia?.let { listener.onMediaChanged(it) }
        }
    }

    fun unregister(listener: Listener) {
        mainHandler.post {
            listeners.remove(listener)
        }
    }

    fun postMedia(media: MediaInfo?) {
        currentMedia = media
        mainHandler.post {
            listeners.toList().forEach { it.onMediaChanged(media) }
        }
    }

    fun postNotification(notification: NotificationInfo) {
        mainHandler.post {
            listeners.toList().forEach { it.onNotificationPosted(notification) }
        }
    }

    fun postNotificationRemoved(key: String) {
        mainHandler.post {
            listeners.toList().forEach { it.onNotificationRemoved(key) }
        }
    }

    fun postIncomingCall(call: CallInfo) {
        mainHandler.post {
            listeners.toList().forEach { it.onIncomingCall(call) }
        }
    }

    fun postCallAnswered(key: String? = null) {
        mainHandler.post {
            listeners.toList().forEach { it.onCallAnswered(key) }
        }
    }

    fun postCallEnded(key: String? = null) {
        mainHandler.post {
            listeners.toList().forEach { it.onCallEnded(key) }
        }
    }

    fun postTimer(label: String, totalSec: Int) {
        mainHandler.post {
            listeners.toList().forEach { it.onTimerStarted(label, totalSec) }
        }
    }

    fun notifySettingsChanged() {
        mainHandler.post {
            listeners.toList().forEach { it.onSettingsChanged() }
        }
    }
}
