package com.dynamicisland.app

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class IslandNotificationService : NotificationListenerService() {

    private var mediaSessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null

    private val sessionListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        attachPrimaryMediaController(controllers)
    }

    private val mediaCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publishCurrentMedia()
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publishCurrentMedia()
        }

        override fun onSessionDestroyed() {
            activeController = null
            IslandEventBus.postMedia(null)
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        IslandEventBus.isNotificationListenerConnected = true
        setupMediaObserver()
    }

    override fun onListenerDisconnected() {
        IslandEventBus.isNotificationListenerConnected = false
        teardownMediaObserver()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        IslandEventBus.isNotificationListenerConnected = false
        teardownMediaObserver()
        super.onDestroy()
    }

    private fun setupMediaObserver() {
        try {
            val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
            mediaSessionManager = manager
            val component = ComponentName(this, IslandNotificationService::class.java)
            manager.addOnActiveSessionsChangedListener(sessionListener, component)
            val current = manager.getActiveSessions(component)
            attachPrimaryMediaController(current)
        } catch (_: SecurityException) {
            // Notification access not yet granted
        } catch (_: Exception) {
            // Ignore transient session errors
        }
    }

    private fun teardownMediaObserver() {
        try {
            activeController?.unregisterCallback(mediaCallback)
            mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionListener)
        } catch (_: Exception) {
            // Ignore cleanup errors
        }
        activeController = null
    }

    private fun attachPrimaryMediaController(controllers: List<MediaController>?) {
        val preferred = controllers?.firstOrNull {
            val s = it.playbackState?.state
            s == PlaybackState.STATE_PLAYING || s == PlaybackState.STATE_BUFFERING
        } ?: controllers?.firstOrNull()

        if (activeController?.sessionToken == preferred?.sessionToken) {
            publishCurrentMedia()
            return
        }

        activeController?.unregisterCallback(mediaCallback)
        activeController = preferred
        activeController?.registerCallback(mediaCallback)
        publishCurrentMedia()
    }

    private fun publishCurrentMedia() {
        val controller = activeController
        if (controller == null) {
            IslandEventBus.postMedia(null)
            return
        }

        val state = controller.playbackState?.state ?: PlaybackState.STATE_NONE
        if (state == PlaybackState.STATE_NONE || state == PlaybackState.STATE_STOPPED) {
            IslandEventBus.postMedia(null)
            return
        }

        val metadata = controller.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: "مقطع صوتي"
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: getAppLabel(controller.packageName)
        val art = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val duration = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val position = controller.playbackState?.position ?: 0L
        val isPlaying = state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING

        IslandEventBus.postMedia(
            MediaInfo(
                title = title,
                artist = artist,
                isPlaying = isPlaying,
                albumArt = art,
                durationMs = duration,
                positionMs = position,
                controller = controller
            )
        )
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        // Ignore our own foreground service notification
        if (sbn.packageName == packageName) return

        val notification = sbn.notification ?: return
        // Ignore bundled group summary headers (e.g. "3 new messages") so real messages stay visible
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras ?: return
        var title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        var text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()

        // Extract latest MessagingStyle message if present (WhatsApp, Telegram, Messages)
        @Suppress("DEPRECATION")
        val rawMessages = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        if (!rawMessages.isNullOrEmpty()) {
            val lastBundle = rawMessages.lastOrNull() as? android.os.Bundle
            if (lastBundle != null) {
                val msgText = lastBundle.getCharSequence("text")?.toString()?.trim().orEmpty()
                if (msgText.isNotBlank()) text = msgText
                val senderPerson = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    @Suppress("DEPRECATION")
                    lastBundle.getParcelable<android.app.Person>("sender_person")?.name?.toString()?.trim()
                } else null
                val senderLegacy = lastBundle.getCharSequence("sender")?.toString()?.trim()
                val convTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()
                val resolvedSender = when {
                    !senderPerson.isNullOrBlank() && !convTitle.isNullOrBlank() && senderPerson != convTitle ->
                        "$senderPerson · $convTitle"
                    !senderPerson.isNullOrBlank() -> senderPerson
                    !senderLegacy.isNullOrBlank() -> senderLegacy
                    !convTitle.isNullOrBlank() -> convTitle
                    else -> title
                }
                if (resolvedSender.isNotBlank()) title = resolvedSender
            }
        }

        // 1. Detect real incoming calls (Phone, WhatsApp, Telegram, Messenger)
        val isCallCategory = notification.category == Notification.CATEGORY_CALL
        val actions = notification.actions ?: emptyArray()
        var answerIntent: PendingIntent? = null
        var declineIntent: PendingIntent? = null

        for (action in actions) {
            val actionTitle = action.title?.toString()?.lowercase().orEmpty()
            val intent = action.actionIntent ?: continue
            if (isAnswerKeyword(actionTitle)) {
                answerIntent = intent
            } else if (isDeclineKeyword(actionTitle)) {
                declineIntent = intent
            }
        }

        if (isCallCategory || (answerIntent != null && declineIntent != null)) {
            val avatar = extractLargeBitmap(notification)
            val callerName = if (title.isNotBlank()) title else "متصل"
            IslandEventBus.postIncomingCall(
                CallInfo(
                    key = sbn.key,
                    callerName = callerName,
                    subtitle = getAppLabel(sbn.packageName),
                    avatar = avatar,
                    answerIntent = answerIntent,
                    declineIntent = declineIntent,
                    isIncoming = true,
                    isSimulated = false
                )
            )
            return
        }

        // Ignore ongoing background service notifications (e.g., silent sync bars, media already handled)
        if (sbn.isOngoing && notification.category != Notification.CATEGORY_ALARM) return
        if (title.isBlank() && text.isBlank()) return

        // 2. Find Quick Reply RemoteInput action (WhatsApp, Messages, Telegram, etc.)
        var replyIntent: PendingIntent? = null
        var remoteInput: RemoteInput? = null
        for (action in actions) {
            val inputs = action.remoteInputs
            if (!inputs.isNullOrEmpty() && action.actionIntent != null) {
                remoteInput = inputs.first()
                replyIntent = action.actionIntent
                break
            }
        }

        val appLabel = getAppLabel(sbn.packageName)
        val avatar = extractLargeBitmap(notification)

        IslandEventBus.postNotification(
            NotificationInfo(
                key = sbn.key,
                appLabel = appLabel,
                sender = if (title.isNotBlank()) title else appLabel,
                text = text,
                avatar = avatar,
                replyIntent = replyIntent,
                remoteInput = remoteInput,
                isSimulated = false
            )
        )
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.notification?.category == Notification.CATEGORY_CALL) {
            IslandEventBus.postCallEnded(sbn.key)
        }
        IslandEventBus.postNotificationRemoved(sbn.key)
    }

    private fun isAnswerKeyword(label: String): Boolean {
        return label.contains("answer") ||
            label.contains("accept") ||
            label.contains("رد") ||
            label.contains("إجابة") ||
            label.contains("قبول")
    }

    private fun isDeclineKeyword(label: String): Boolean {
        return label.contains("decline") ||
            label.contains("reject") ||
            label.contains("dismiss") ||
            label.contains("hang") ||
            label.contains("رفض") ||
            label.contains("إنهاء")
    }

    private fun getAppLabel(pkg: String): String {
        return try {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            pkg
        }
    }

    private fun extractLargeBitmap(notification: Notification): Bitmap? {
        return try {
            val icon: Icon? = notification.getLargeIcon()
            if (icon != null) {
                val drawable = icon.loadDrawable(this)
                drawableToBitmap(drawable)
            } else {
                @Suppress("DEPRECATION")
                notification.largeIcon
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun drawableToBitmap(drawable: Drawable?): Bitmap? {
        if (drawable == null) return null
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap
        }
        val width = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else 96
        val height = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else 96
        val bitmap = Bitmap.createBitmap(width.coerceAtMost(192), height.coerceAtMost(192), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }
}
