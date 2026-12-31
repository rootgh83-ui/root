package com.dynamicisland.app

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.telecom.TelecomManager
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.AccelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.util.Locale

class DynamicIslandOverlayService : Service(), IslandEventBus.Listener {

    private lateinit var windowManager: WindowManager
    private lateinit var prefs: IslandPrefs
    private val handler = Handler(Looper.getMainLooper())

    // Overlay views
    private var topContainer: FrameLayout? = null
    private var topParams: WindowManager.LayoutParams? = null
    private var edgeCallContainer: LinearLayout? = null
    private var edgeCallParams: WindowManager.LayoutParams? = null

    // Live UI state
    private var isExpanded = false
    private var replyInputOpen = false
    private val activityOrder = mutableListOf<ActivityType>()
    private var activeMedia: MediaInfo? = null
    private var activeNotification: NotificationInfo? = null
    private var activeCall: CallInfo? = null
    private var callDurationSec = 0
    private var isSpeakerOn = false
    private var activeTimer: TimerInfo? = null

    private var eqAnimator: ValueAnimator? = null
    private val eqBars = mutableListOf<View>()
    private var longPressRunnable: Runnable? = null
    private var longPressTriggered = false
    private var touchDownX = 0f
    private var touchDownY = 0f
    private var touchSlopPx = 0f
    private var isGestureDragging = false
    private var sizeAnimator: ValueAnimator? = null
    private var notifAutoCollapseRunnable: Runnable? = null

    // Periodic 1-second ticker for call duration & countdown timer
    private val secondTicker = object : Runnable {
        override fun run() {
            var needsRefresh = false
            val call = activeCall
            if (call != null && !call.isIncoming) {
                callDurationSec += 1
                needsRefresh = true
            }
            val timer = activeTimer
            if (timer != null && !timer.isPaused) {
                val next = timer.remainingSec - 1
                if (next <= 0) {
                    activeTimer = null
                    removeActivity(ActivityType.TIMER)
                } else {
                    activeTimer = timer.copy(remainingSec = next)
                }
                needsRefresh = true
            }
            if (needsRefresh) {
                renderTopIsland(animateSize = false)
            }
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        prefs = IslandPrefs(this)
        touchSlopPx = ViewConfiguration.get(this).scaledTouchSlop.toFloat().coerceAtLeast(dp(8).toFloat())
        startAsForeground()

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        IslandEventBus.isOverlayRunning = true
        IslandEventBus.register(this)
        createTopOverlayWindow()
        renderTopIsland(animateSize = false)
        handler.postDelayed(secondTicker, 1000L)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (topContainer == null) {
            createTopOverlayWindow()
            renderTopIsland(animateSize = false)
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateTopWindowPosition()
        renderTopIsland(animateSize = false)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        eqAnimator?.cancel()
        sizeAnimator?.cancel()
        IslandEventBus.unregister(this)
        IslandEventBus.isOverlayRunning = false
        removeViewSafe(topContainer)
        removeViewSafe(edgeCallContainer)
        topContainer = null
        edgeCallContainer = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startAsForeground() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.fg_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.fg_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)

        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_phone)
            .setContentTitle(getString(R.string.fg_notification_title))
            .setContentText(getString(R.string.fg_notification_text))
            .setContentIntent(contentPending)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    // =========================================================================
    // EventBus callbacks
    // =========================================================================

    override fun onMediaChanged(media: MediaInfo?) {
        activeMedia = media
        if (media != null) {
            if (!activityOrder.contains(ActivityType.MUSIC)) {
                activityOrder.add(ActivityType.MUSIC)
            }
        } else {
            removeActivity(ActivityType.MUSIC)
        }
        renderTopIsland(animateSize = true)
    }

    override fun onNotificationPosted(notification: NotificationInfo) {
        activeNotification = notification
        replyInputOpen = false
        promoteActivity(ActivityType.NOTIFICATION)
        isExpanded = true
        renderTopIsland(animateSize = true)
        scheduleNotificationAutoCollapse()
    }

    private fun scheduleNotificationAutoCollapse() {
        notifAutoCollapseRunnable?.let { handler.removeCallbacks(it) }
        val r = Runnable {
            if (!replyInputOpen && isExpanded && getActiveActivities().firstOrNull() == ActivityType.NOTIFICATION) {
                isExpanded = false
                renderTopIsland(animateSize = true)
            }
        }
        notifAutoCollapseRunnable = r
        handler.postDelayed(r, 5500L)
    }

    override fun onNotificationRemoved(key: String) {
        if (activeNotification?.key == key) {
            activeNotification = null
            replyInputOpen = false
            removeActivity(ActivityType.NOTIFICATION)
            setTopWindowFocusable(false)
            renderTopIsland(animateSize = true)
        }
    }

    override fun onIncomingCall(call: CallInfo) {
        activeCall = call
        callDurationSec = 0
        promoteActivity(ActivityType.CALL)

        if (prefs.secondaryCallEnabled) {
            // Keep top capsule compact & show vertical edge-docked HarmonyOS call island
            isExpanded = false
            renderTopIsland(animateSize = true)
            showVerticalEdgeCallIsland(call)
        } else {
            hideVerticalEdgeCallIsland(immediate = true)
            isExpanded = true
            renderTopIsland(animateSize = true)
        }
    }

    override fun onCallAnswered(key: String?) {
        val call = activeCall ?: return
        if (key != null && call.key != key && !call.isSimulated) return
        if (!call.isIncoming) return
        activeCall = call.copy(isIncoming = false)
        callDurationSec = 0
        promoteActivity(ActivityType.CALL)
        if (edgeCallContainer != null) {
            animateMergeIntoTopIsland()
        } else {
            renderTopIsland(animateSize = true)
        }
    }

    override fun onCallEnded(key: String?) {
        val call = activeCall ?: return
        if (key != null && call.key != key && !call.isSimulated) return
        activeCall = null
        callDurationSec = 0
        isSpeakerOn = false
        removeActivity(ActivityType.CALL)
        hideVerticalEdgeCallIsland(immediate = false)
        isExpanded = false
        renderTopIsland(animateSize = true)
    }

    override fun onTimerStarted(label: String, totalSec: Int) {
        activeTimer = TimerInfo(label, totalSec, totalSec, isPaused = false)
        promoteActivity(ActivityType.TIMER)
        isExpanded = true
        renderTopIsland(animateSize = true)
    }

    override fun onSettingsChanged() {
        updateTopWindowPosition()
        renderTopIsland(animateSize = true)
        val call = activeCall
        if (call != null && call.isIncoming) {
            if (prefs.secondaryCallEnabled) {
                showVerticalEdgeCallIsland(call)
            } else {
                hideVerticalEdgeCallIsland(immediate = true)
            }
        }
    }

    // =========================================================================
    // Top Dynamic Island Overlay Window
    // =========================================================================

    @SuppressLint("ClickableViewAccessibility")
    private fun createTopOverlayWindow() {
        val container = FrameLayout(this).apply {
            clipToPadding = false
            clipChildren = false
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            isClickable = true
            isFocusable = false
            isHapticFeedbackEnabled = true
        }

        val params = WindowManager.LayoutParams(
            dp(prefs.capsuleWidthDp),
            dp(maxOf(prefs.capsuleHeightDp, 40)),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = resolveTopGravity(expanded = false)
            y = dp(prefs.capsuleOffsetYDp)
            x = if (prefs.capsulePosition == IslandPrefs.POS_CENTER) 0 else dp(14)
            applyCutoutAndInsetBypass(this)
        }

        container.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_OUTSIDE -> {
                    if (isExpanded && !replyInputOpen) {
                        isExpanded = false
                        setTopWindowFocusable(false)
                        renderTopIsland(animateSize = true)
                    }
                    false
                }

                MotionEvent.ACTION_DOWN -> {
                    longPressTriggered = false
                    isGestureDragging = false
                    touchDownX = event.rawX
                    touchDownY = event.rawY
                    if (prefs.handGripMode == IslandPrefs.GRIP_AUTO) {
                        val half = resources.displayMetrics.widthPixels / 2f
                        prefs.lastDetectedSide =
                            if (event.rawX >= half) IslandPrefs.GRIP_RIGHT else IslandPrefs.GRIP_LEFT
                    }
                    view.animate().scaleX(0.94f).scaleY(0.94f).setDuration(95L).start()
                    if (getActiveActivities().size > 1) {
                        val r = Runnable {
                            longPressTriggered = true
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            cyclePrimaryActivity()
                            view.animate().scaleX(1f).scaleY(1f)
                                .setInterpolator(OvershootInterpolator(1.5f))
                                .setDuration(200L).start()
                        }
                        longPressRunnable = r
                        handler.postDelayed(r, 420L)
                    }
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - touchDownX
                    val dy = event.rawY - touchDownY
                    if (!isGestureDragging && (kotlin.math.abs(dx) > touchSlopPx || kotlin.math.abs(dy) > touchSlopPx)) {
                        isGestureDragging = true
                        longPressRunnable?.let { handler.removeCallbacks(it) }
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    longPressRunnable?.let { handler.removeCallbacks(it) }
                    view.animate().scaleX(1f).scaleY(1f)
                        .setInterpolator(OvershootInterpolator(1.45f))
                        .setDuration(210L)
                        .start()

                    val dx = event.rawX - touchDownX
                    val dy = event.rawY - touchDownY
                    val swipeThresholdY = dp(24).toFloat()
                    val swipeThresholdX = dp(34).toFloat()

                    when {
                        longPressTriggered -> {
                            // Already cycled on long-press
                        }
                        kotlin.math.abs(dy) > swipeThresholdY && kotlin.math.abs(dy) > kotlin.math.abs(dx) -> {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            if (dy > 0 && !isExpanded) {
                                toggleExpanded()
                            } else if (dy < 0 && isExpanded) {
                                toggleExpanded()
                            }
                        }
                        kotlin.math.abs(dx) > swipeThresholdX && getActiveActivities().size > 1 -> {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            cyclePrimaryActivity()
                        }
                        else -> {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            toggleExpanded()
                        }
                    }
                    true
                }

                MotionEvent.ACTION_CANCEL -> {
                    longPressRunnable?.let { handler.removeCallbacks(it) }
                    view.animate().scaleX(1f).scaleY(1f).setDuration(130L).start()
                    false
                }

                else -> false
            }
        }

        topContainer = container
        topParams = params
        try {
            windowManager.addView(container, params)
        } catch (_: Exception) {
            stopSelf()
        }
    }

    private fun resolveTopGravity(expanded: Boolean): Int {
        if (expanded) return Gravity.TOP or Gravity.CENTER_HORIZONTAL
        return when (prefs.capsulePosition) {
            IslandPrefs.POS_LEFT -> Gravity.TOP or Gravity.LEFT
            IslandPrefs.POS_RIGHT -> Gravity.TOP or Gravity.RIGHT
            else -> Gravity.TOP or Gravity.CENTER_HORIZONTAL
        }
    }

    private fun updateTopWindowPosition() {
        val container = topContainer ?: return
        val params = topParams ?: return
        params.gravity = resolveTopGravity(isExpanded)
        params.x = if (!isExpanded && prefs.capsulePosition != IslandPrefs.POS_CENTER) dp(14) else 0
        params.y = dp(prefs.capsuleOffsetYDp)
        applyCutoutAndInsetBypass(params)
        try {
            windowManager.updateViewLayout(container, params)
        } catch (_: Exception) {
            // View detached
        }
    }

    private fun applyCutoutAndInsetBypass(params: WindowManager.LayoutParams) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            params.fitInsetsTypes = 0
            params.fitInsetsSides = 0
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private fun setTopWindowFocusable(focusable: Boolean) {
        val container = topContainer ?: return
        val params = topParams ?: return
        params.flags = if (focusable) {
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        } else {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        }
        applyCutoutAndInsetBypass(params)
        try {
            windowManager.updateViewLayout(container, params)
        } catch (_: Exception) {
            // Ignore
        }
    }

    private fun getActiveActivities(): List<ActivityType> {
        return activityOrder.filter { act ->
            when (act) {
                ActivityType.CALL -> activeCall != null &&
                    (!activeCall!!.isIncoming || !prefs.secondaryCallEnabled)
                ActivityType.MUSIC -> activeMedia != null
                ActivityType.TIMER -> activeTimer != null
                ActivityType.NOTIFICATION -> activeNotification != null
            }
        }
    }

    private fun promoteActivity(act: ActivityType) {
        activityOrder.remove(act)
        activityOrder.add(0, act)
    }

    private fun removeActivity(act: ActivityType) {
        activityOrder.remove(act)
        if (getActiveActivities().isEmpty()) {
            isExpanded = false
            replyInputOpen = false
            setTopWindowFocusable(false)
        }
    }

    private fun cyclePrimaryActivity() {
        val active = getActiveActivities()
        if (active.size <= 1) return
        val current = active[0]
        val next = active[1]
        activityOrder.remove(next)
        activityOrder.remove(current)
        activityOrder.add(0, next)
        activityOrder.add(current)
        renderTopIsland(animateSize = true)
    }

    private fun toggleExpanded() {
        isExpanded = !isExpanded
        if (!isExpanded) {
            replyInputOpen = false
            setTopWindowFocusable(false)
        }
        renderTopIsland(animateSize = true)
    }

    private fun renderTopIsland(animateSize: Boolean) {
        val container = topContainer ?: return
        val params = topParams ?: return

        val activeList = getActiveActivities()
        val primary = activeList.firstOrNull()

        val targetWidthDp = if (isExpanded) {
            minOf(328, (resources.displayMetrics.widthPixels / resources.displayMetrics.density).toInt() - 24)
        } else {
            if (primary != null) maxOf(prefs.capsuleWidthDp, 168) else prefs.capsuleWidthDp
        }

        val targetHeightDp = if (isExpanded) {
            when (primary) {
                ActivityType.MUSIC -> 158
                ActivityType.CALL -> 136
                ActivityType.TIMER -> 124
                ActivityType.NOTIFICATION -> if (replyInputOpen) 186 else 140
                null -> 122
            }
        } else {
            if (primary != null) maxOf(prefs.capsuleHeightDp, 40) else maxOf(prefs.capsuleHeightDp, 38)
        }

        val targetRadius = if (isExpanded) dp(28).toFloat() else dp(targetHeightDp).toFloat() / 2f
        val glowStrokeColor = resolveGlowColor(primary)

        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(Color.parseColor("#050507"))
            cornerRadius = targetRadius
            if (prefs.edgeGlowEnabled && primary != null && glowStrokeColor != null) {
                setStroke(dp(1.5f), glowStrokeColor)
            } else {
                setStroke(dp(1f), Color.parseColor("#22FFFFFF"))
            }
        }
        container.background = bg
        container.elevation = dp(18).toFloat()

        params.gravity = resolveTopGravity(isExpanded)
        params.x = if (!isExpanded && prefs.capsulePosition != IslandPrefs.POS_CENTER) dp(14) else 0
        params.y = dp(prefs.capsuleOffsetYDp)
        applyCutoutAndInsetBypass(params)

        if (animateSize) {
            animateWindowSize(container, params, dp(targetWidthDp), dp(targetHeightDp))
        } else {
            params.width = dp(targetWidthDp)
            params.height = dp(targetHeightDp)
            try {
                windowManager.updateViewLayout(container, params)
            } catch (_: Exception) {
                // Ignore
            }
        }

        // Rebuild inner content cleanly
        eqAnimator?.cancel()
        eqBars.clear()
        container.removeAllViews()

        val inner = if (isExpanded) {
            buildExpandedContent(primary, activeList.size > 1)
        } else {
            buildCompactContent(primary)
        }
        container.addView(
            inner,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        if (eqBars.isNotEmpty()) {
            val activeWave = when (primary) {
                ActivityType.MUSIC -> activeMedia?.isPlaying == true
                ActivityType.CALL -> activeCall?.isIncoming == false
                else -> false
            }
            startEqualizerAnimation(activeWave)
        }
    }

    private fun animateWindowSize(
        container: View,
        params: WindowManager.LayoutParams,
        targetW: Int,
        targetH: Int
    ) {
        sizeAnimator?.cancel()
        val startW = params.width
        val startH = params.height
        if (startW == targetW && startH == targetH) {
            try {
                windowManager.updateViewLayout(container, params)
            } catch (_: Exception) {
            }
            return
        }
        sizeAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 320L
            interpolator = OvershootInterpolator(1.1f)
            addUpdateListener { anim ->
                val f = anim.animatedValue as Float
                params.width = (startW + (targetW - startW) * f).toInt().coerceAtLeast(dp(40))
                params.height = (startH + (targetH - startH) * f).toInt().coerceAtLeast(dp(24))
                try {
                    windowManager.updateViewLayout(container, params)
                } catch (_: Exception) {
                }
            }
            start()
        }
    }

    private fun resolveGlowColor(primary: ActivityType?): Int? {
        return when (primary) {
            ActivityType.CALL -> Color.parseColor("#8810B981")
            ActivityType.MUSIC -> if (activeMedia?.isPlaying == true) Color.parseColor("#88F59E0B") else Color.parseColor("#4494A3B8")
            ActivityType.TIMER -> if (activeTimer?.isPaused == true) Color.parseColor("#4494A3B8") else Color.parseColor("#8838BDF8")
            ActivityType.NOTIFICATION -> Color.parseColor("#8822C55E")
            null -> null
        }
    }

    private fun buildCompactContent(primary: ActivityType?): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), 0, dp(12), 0)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        if (primary == null) {
            // Minimal punch-hole lens dot
            val lens = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#162136"))
                }
            }
            val dotWrapper = FrameLayout(this)
            dotWrapper.addView(
                lens,
                FrameLayout.LayoutParams(dp(9), dp(9), Gravity.CENTER)
            )
            return dotWrapper
        }

        when (primary) {
            ActivityType.CALL -> {
                val icon = makeIconView(R.drawable.ic_phone, 15, Color.parseColor("#34D399"))
                val timerText = makeText(
                    if (activeCall?.isIncoming == true) "واردة" else formatDuration(callDurationSec),
                    11f,
                    Color.parseColor("#6EE7B7"),
                    bold = true
                ).apply {
                    setPadding(dp(6), 0, dp(6), 0)
                }
                row.addView(icon)
                row.addView(timerText, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                row.addView(createEqualizerView(3, 13, Color.parseColor("#34D399")))
            }

            ActivityType.MUSIC -> {
                val media = activeMedia
                val artView = makeRoundedImage(media?.albumArt, R.drawable.ic_music, 22, 6, Color.parseColor("#F59E0B"))
                val title = makeText(media?.title ?: "موسيقى", 11f, Color.WHITE, bold = true).apply {
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(dp(7), 0, dp(7), 0)
                }
                row.addView(artView)
                row.addView(title, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                row.addView(createEqualizerView(4, 13, Color.parseColor("#FBBF24")))
            }

            ActivityType.TIMER -> {
                val timer = activeTimer
                val icon = makeIconView(R.drawable.ic_timer, 15, Color.parseColor("#38BDF8"))
                val label = makeText(timer?.label ?: "مؤقت", 11f, Color.parseColor("#CBD5E1"), bold = false).apply {
                    setPadding(dp(6), 0, dp(6), 0)
                    maxLines = 1
                }
                val timeTxt = makeText(formatDuration(timer?.remainingSec ?: 0), 11f, Color.parseColor("#7DD3FC"), bold = true)
                row.addView(icon)
                row.addView(label, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                row.addView(timeTxt)
            }

            ActivityType.NOTIFICATION -> {
                val notif = activeNotification
                val avatar = makeCircularImage(notif?.avatar, R.drawable.ic_message, 22, Color.parseColor("#10B981"))
                val sender = makeText(notif?.sender ?: "رسالة", 11f, Color.WHITE, bold = true).apply {
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(dp(7), 0, dp(7), 0)
                }
                val badge = makeIconView(R.drawable.ic_message, 14, Color.parseColor("#34D399"))
                row.addView(avatar)
                row.addView(sender, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                row.addView(badge)
            }
        }

        return row
    }

    private fun buildExpandedContent(primary: ActivityType?, canSwitch: Boolean): View {
        val root = FrameLayout(this).apply {
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        if (primary == null) {
            val emptyBox = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
            }
            emptyBox.addView(makeText("الجزيرة التفاعلية جاهزة", 13.5f, Color.WHITE, bold = true).apply {
                gravity = Gravity.CENTER
            })
            emptyBox.addView(makeText("تستجيب للمس والسحب والضغط المطوّل", 11f, Color.parseColor("#94A3B8")).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(2), 0, dp(12))
            })
            val quickRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            quickRow.addView(
                makePillButton("مؤقت 60 ث", Color.parseColor("#2A38BDF8"), Color.parseColor("#7DD3FC")) {
                    onTimerStarted("مؤقت سريع", 60)
                },
                LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(6) }
            )
            quickRow.addView(
                makePillButton("الإعدادات", Color.parseColor("#22FFFFFF"), Color.WHITE) {
                    isExpanded = false
                    renderTopIsland(animateSize = true)
                    val open = Intent(this@DynamicIslandOverlayService, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    }
                    startActivity(open)
                },
                LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(6) }
            )
            quickRow.addView(
                makePillButton("طيّ", Color.parseColor("#1DFFFFFF"), Color.parseColor("#CBD5E1")) {
                    toggleExpanded()
                },
                LinearLayout.LayoutParams(dp(58), dp(38))
            )
            emptyBox.addView(quickRow)
            root.addView(emptyBox, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            return root
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }

        when (primary) {
            ActivityType.CALL -> {
                val call = activeCall ?: return root
                val header = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, 0, dp(if (canSwitch) 54 else 0), 0)
                }
                header.addView(makeCircularImage(call.avatar, R.drawable.ic_phone, 44, Color.parseColor("#10B981")))
                val info = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(10), 0, dp(10), 0)
                }
                info.addView(makeText(call.callerName, 14f, Color.WHITE, bold = true).apply { maxLines = 1 })
                val sub = if (call.isIncoming) "مكالمة واردة" else "مكالمة نشطة · ${formatDuration(callDurationSec)}"
                info.addView(makeText(sub, 11.5f, Color.parseColor("#6EE7B7")))
                header.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                content.addView(header)

                val controls = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(14), 0, 0)
                }
                if (call.isIncoming) {
                    controls.addView(makePillButton("رد", Color.parseColor("#10B981"), Color.parseColor("#050507")) {
                        handleAcceptCallAction()
                    }, LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginEnd = dp(8) })
                    controls.addView(makePillButton("رفض", Color.parseColor("#F43F5E"), Color.WHITE) {
                        handleDeclineCallAction()
                    }, LinearLayout.LayoutParams(0, dp(40), 1f))
                } else {
                    val speakerBtn = makePillButton(
                        if (isSpeakerOn) "المكبر يعمل" else "مكبر الصوت",
                        if (isSpeakerOn) Color.parseColor("#38BDF8") else Color.parseColor("#24FFFFFF"),
                        if (isSpeakerOn) Color.parseColor("#050507") else Color.WHITE
                    ) {
                        toggleSpeaker()
                    }
                    controls.addView(speakerBtn, LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginEnd = dp(8) })
                    controls.addView(createEqualizerView(5, 18, Color.parseColor("#34D399")), LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(18)).apply { marginEnd = dp(10) })
                    controls.addView(makePillButton("إنهاء", Color.parseColor("#F43F5E"), Color.WHITE) {
                        handleEndCallAction()
                    }, LinearLayout.LayoutParams(dp(92), dp(40)))
                }
                content.addView(controls)
            }

            ActivityType.MUSIC -> {
                val media = activeMedia ?: return root
                val header = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, 0, dp(if (canSwitch) 54 else 0), 0)
                }
                header.addView(makeRoundedImage(media.albumArt, R.drawable.ic_music, 48, 12, Color.parseColor("#F59E0B")))
                val info = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(10), 0, dp(10), 0)
                }
                info.addView(makeText(media.title, 14f, Color.WHITE, bold = true).apply {
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                info.addView(makeText(media.artist, 11.5f, Color.parseColor("#94A3B8")).apply {
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                header.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                header.addView(createEqualizerView(4, 18, Color.parseColor("#FBBF24")))
                content.addView(header)

                val controls = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    layoutDirection = View.LAYOUT_DIRECTION_LTR
                    setPadding(0, dp(18), 0, 0)
                }
                controls.addView(makeRoundIconButton(R.drawable.ic_prev, 38, Color.TRANSPARENT, Color.WHITE) {
                    media.controller?.transportControls?.skipToPrevious()
                })
                val playRes = if (media.isPlaying) R.drawable.ic_pause else R.drawable.ic_play
                controls.addView(
                    makeRoundIconButton(playRes, 44, Color.WHITE, Color.parseColor("#050507")) {
                        val tc = media.controller?.transportControls
                        if (media.isPlaying) tc?.pause() else tc?.play()
                    },
                    LinearLayout.LayoutParams(dp(44), dp(44)).apply {
                        marginStart = dp(20)
                        marginEnd = dp(20)
                    }
                )
                controls.addView(makeRoundIconButton(R.drawable.ic_next, 38, Color.TRANSPARENT, Color.WHITE) {
                    media.controller?.transportControls?.skipToNext()
                })
                content.addView(controls)
            }

            ActivityType.TIMER -> {
                val timer = activeTimer ?: return root
                val header = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, 0, dp(if (canSwitch) 54 else 0), 0)
                }
                header.addView(makeCircularImage(null, R.drawable.ic_timer, 42, Color.parseColor("#38BDF8")))
                val info = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(10), 0, dp(10), 0)
                }
                info.addView(makeText(timer.label, 11.5f, Color.parseColor("#94A3B8")))
                info.addView(makeText(formatDuration(timer.remainingSec), 22f, Color.WHITE, bold = true))
                header.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                content.addView(header)

                val controls = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setPadding(0, dp(12), 0, 0)
                }
                controls.addView(
                    makePillButton(
                        if (timer.isPaused) "استئناف" else "إيقاف مؤقت",
                        if (timer.isPaused) Color.parseColor("#38BDF8") else Color.parseColor("#24FFFFFF"),
                        if (timer.isPaused) Color.parseColor("#050507") else Color.WHITE
                    ) {
                        activeTimer = activeTimer?.copy(isPaused = !(activeTimer?.isPaused ?: false))
                        renderTopIsland(animateSize = false)
                    },
                    LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(6) }
                )
                controls.addView(
                    makePillButton("+1 د", Color.parseColor("#1DFFFFFF"), Color.WHITE) {
                        activeTimer = activeTimer?.copy(
                            totalSec = (activeTimer?.totalSec ?: 0) + 60,
                            remainingSec = (activeTimer?.remainingSec ?: 0) + 60
                        )
                        renderTopIsland(animateSize = false)
                    },
                    LinearLayout.LayoutParams(dp(64), dp(38)).apply { marginEnd = dp(6) }
                )
                controls.addView(
                    makePillButton("إلغاء", Color.parseColor("#40F43F5E"), Color.parseColor("#FDA4AF")) {
                        activeTimer = null
                        removeActivity(ActivityType.TIMER)
                        renderTopIsland(animateSize = true)
                    },
                    LinearLayout.LayoutParams(dp(68), dp(38))
                )
                content.addView(controls)
            }

            ActivityType.NOTIFICATION -> {
                val notif = activeNotification ?: return root
                val header = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, 0, dp(if (canSwitch) 54 else 0), 0)
                }
                header.addView(makeCircularImage(notif.avatar, R.drawable.ic_message, 40, Color.parseColor("#10B981")))
                val info = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(10), 0, dp(10), 0)
                }
                info.addView(makeText("${notif.sender} · ${notif.appLabel}", 12f, Color.parseColor("#6EE7B7"), bold = true).apply { maxLines = 1 })
                info.addView(makeText(notif.text, 12f, Color.parseColor("#E2E8F0")).apply {
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                })
                header.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                content.addView(header)

                if (replyInputOpen) {
                    val replyRow = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(0, dp(12), 0, 0)
                    }
                    val edit = EditText(this).apply {
                        hint = "اكتب ردك السريع..."
                        setHintTextColor(Color.parseColor("#94A3B8"))
                        setTextColor(Color.WHITE)
                        textSize = 12f
                        maxLines = 1
                        imeOptions = EditorInfo.IME_ACTION_SEND
                        setPadding(dp(12), dp(6), dp(12), dp(6))
                        background = GradientDrawable().apply {
                            setColor(Color.parseColor("#22FFFFFF"))
                            cornerRadius = dp(18).toFloat()
                        }
                    }
                    replyRow.addView(edit, LinearLayout.LayoutParams(0, dp(36), 1f).apply { marginEnd = dp(8) })
                    replyRow.addView(makeRoundIconButton(R.drawable.ic_send, 36, Color.parseColor("#10B981"), Color.parseColor("#050507")) {
                        val txt = edit.text?.toString()?.trim().orEmpty()
                        if (txt.isNotEmpty()) {
                            sendQuickReply(notif, txt)
                        }
                    })
                    content.addView(replyRow)
                    handler.postDelayed({
                        edit.requestFocus()
                        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                        imm?.showSoftInput(edit, InputMethodManager.SHOW_IMPLICIT)
                    }, 120L)
                } else {
                    val actionsRow = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        setPadding(0, dp(12), 0, 0)
                    }
                    val canReply = (notif.replyIntent != null && notif.remoteInput != null) || notif.isSimulated
                    if (canReply) {
                        actionsRow.addView(
                            makePillButton("رد سريع", Color.parseColor("#10B981"), Color.parseColor("#050507")) {
                                replyInputOpen = true
                                setTopWindowFocusable(true)
                                renderTopIsland(animateSize = true)
                            },
                            LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(8) }
                        )
                    }
                    actionsRow.addView(
                        makePillButton("إغلاق", Color.parseColor("#22FFFFFF"), Color.WHITE) {
                            activeNotification = null
                            replyInputOpen = false
                            setTopWindowFocusable(false)
                            removeActivity(ActivityType.NOTIFICATION)
                            renderTopIsland(animateSize = true)
                        },
                        LinearLayout.LayoutParams(0, dp(38), 1f)
                    )
                    content.addView(actionsRow)
                }
            }
        }

        root.addView(content, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        if (canSwitch) {
            val switchBtn = makeRoundIconButton(R.drawable.ic_switch, 28, Color.parseColor("#22FFFFFF"), Color.WHITE) {
                cyclePrimaryActivity()
            }
            root.addView(
                switchBtn,
                FrameLayout.LayoutParams(dp(28), dp(28), Gravity.TOP or Gravity.LEFT)
            )
        }

        return root
    }

    // =========================================================================
    // HarmonyOS Vertical Edge-Docked Adaptive Call Island Window
    // =========================================================================

    private fun showVerticalEdgeCallIsland(call: CallInfo) {
        hideVerticalEdgeCallIsland(immediate = true)

        val isRightEdge = prefs.resolvedGripSide() == IslandPrefs.GRIP_RIGHT
        val r = dp(28).toFloat()
        val radii = if (isRightEdge) {
            floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r)
        } else {
            floatArrayOf(0f, 0f, r, r, r, r, 0f, 0f)
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(10), dp(14), dp(10), dp(14))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(Color.parseColor("#DE0E131E"))
                cornerRadii = radii
                if (prefs.edgeGlowEnabled) {
                    setStroke(dp(1.5f), Color.parseColor("#8810B981"))
                } else {
                    setStroke(dp(1f), Color.parseColor("#2EFFFFFF"))
                }
            }
            elevation = dp(24).toFloat()
        }

        // Caller circular avatar
        val avatar = makeCircularImage(call.avatar, R.drawable.ic_phone, 46, Color.parseColor("#10B981"))
        card.addView(avatar)

        // First name + incoming indicator
        val firstName = call.callerName.trim().split(" ").firstOrNull().orEmpty().ifBlank { "متصل" }
        card.addView(
            makeText(firstName, 11.5f, Color.WHITE, bold = true).apply {
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(8), 0, dp(2))
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        card.addView(makeText("واردة", 10f, Color.parseColor("#6EE7B7"), bold = false))

        // Hairline divider
        val divider = View(this).apply {
            setBackgroundColor(Color.parseColor("#24FFFFFF"))
        }
        card.addView(
            divider,
            LinearLayout.LayoutParams(dp(38), dp(1)).apply {
                topMargin = dp(10)
                bottomMargin = dp(12)
            }
        )

        // Vertical Accept Button (48dp emerald)
        val acceptBtn = makeRoundIconButton(R.drawable.ic_phone, 48, Color.parseColor("#10B981"), Color.parseColor("#050507")) {
            handleAcceptCallAction()
        }
        card.addView(acceptBtn)
        card.addView(
            makeText("رد", 10f, Color.parseColor("#A7F3D0"), bold = true).apply {
                setPadding(0, dp(4), 0, dp(10))
            }
        )

        // Vertical Decline Button (48dp rose)
        val declineBtn = makeRoundIconButton(R.drawable.ic_phone_off, 48, Color.parseColor("#F43F5E"), Color.WHITE) {
            handleDeclineCallAction()
        }
        card.addView(declineBtn)
        card.addView(
            makeText("رفض", 10f, Color.parseColor("#FECDD3"), bold = true).apply {
                setPadding(0, dp(4), 0, 0)
            }
        )

        val params = WindowManager.LayoutParams(
            dp(78),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            // Physical Gravity.RIGHT / LEFT so outer edge is exact physical hand side
            gravity = Gravity.BOTTOM or (if (isRightEdge) Gravity.RIGHT else Gravity.LEFT)
            x = 0
            y = dp(128)
        }

        edgeCallContainer = card
        edgeCallParams = params
        try {
            windowManager.addView(card, params)
            // Slide in smoothly from the outer screen edge
            card.translationX = if (isRightEdge) dp(90).toFloat() else -dp(90).toFloat()
            card.alpha = 0f
            card.animate()
                .translationX(0f)
                .alpha(1f)
                .setDuration(420L)
                .setInterpolator(OvershootInterpolator(1.1f))
                .start()
        } catch (_: Exception) {
            edgeCallContainer = null
        }
    }

    private fun animateMergeIntoTopIsland() {
        val card = edgeCallContainer
        if (card == null) {
            renderTopIsland(animateSize = true)
            return
        }
        val isRightEdge = prefs.resolvedGripSide() == IslandPrefs.GRIP_RIGHT
        val screenWidth = resources.displayMetrics.widthPixels.toFloat()
        val targetX = when (prefs.capsulePosition) {
            IslandPrefs.POS_LEFT -> if (isRightEdge) -(screenWidth - dp(120)) else dp(28).toFloat()
            IslandPrefs.POS_RIGHT -> if (isRightEdge) -dp(28).toFloat() else (screenWidth - dp(120))
            else -> if (isRightEdge) -(screenWidth / 2f - dp(40)) else (screenWidth / 2f - dp(40))
        }
        val screenHeight = resources.displayMetrics.heightPixels.toFloat()
        val targetY = -(screenHeight - dp(210))

        card.animate()
            .translationX(targetX)
            .translationY(targetY)
            .scaleX(0.24f)
            .scaleY(0.24f)
            .alpha(0f)
            .setDuration(460L)
            .setInterpolator(AccelerateInterpolator(1.25f))
            .setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    removeViewSafe(card)
                    if (edgeCallContainer === card) {
                        edgeCallContainer = null
                        edgeCallParams = null
                    }
                    renderTopIsland(animateSize = true)
                    topContainer?.animate()?.scaleX(1.06f)?.scaleY(1.06f)?.setDuration(140L)
                        ?.withEndAction {
                            topContainer?.animate()?.scaleX(1f)?.scaleY(1f)?.setDuration(220L)
                                ?.setInterpolator(OvershootInterpolator(1.4f))?.start()
                        }?.start()
                }
            })
            .start()
    }

    private fun hideVerticalEdgeCallIsland(immediate: Boolean) {
        val card = edgeCallContainer ?: return
        if (immediate) {
            removeViewSafe(card)
            edgeCallContainer = null
            edgeCallParams = null
            return
        }
        val isRightEdge = prefs.resolvedGripSide() == IslandPrefs.GRIP_RIGHT
        card.animate()
            .translationX(if (isRightEdge) dp(95).toFloat() else -dp(95).toFloat())
            .alpha(0f)
            .setDuration(260L)
            .setInterpolator(AccelerateInterpolator())
            .setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    removeViewSafe(card)
                    if (edgeCallContainer === card) {
                        edgeCallContainer = null
                        edgeCallParams = null
                    }
                }
            })
            .start()
    }

    // =========================================================================
    // Real System Actions
    // =========================================================================

    private fun handleAcceptCallAction() {
        val call = activeCall ?: return
        if (!call.isSimulated) {
            if (call.answerIntent != null) {
                try {
                    call.answerIntent.send()
                } catch (_: Exception) {
                }
            } else {
                try {
                    val tm = getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                    tm?.acceptRingingCall()
                } catch (_: SecurityException) {
                }
            }
        }
        activeCall = call.copy(isIncoming = false)
        callDurationSec = 0
        promoteActivity(ActivityType.CALL)
        if (edgeCallContainer != null) {
            animateMergeIntoTopIsland()
        } else {
            renderTopIsland(animateSize = true)
        }
    }

    private fun handleDeclineCallAction() {
        val call = activeCall ?: return
        if (!call.isSimulated) {
            if (call.declineIntent != null) {
                try {
                    call.declineIntent.send()
                } catch (_: Exception) {
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                try {
                    val tm = getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                    @Suppress("DEPRECATION")
                    tm?.endCall()
                } catch (_: SecurityException) {
                }
            }
        }
        activeCall = null
        callDurationSec = 0
        removeActivity(ActivityType.CALL)
        hideVerticalEdgeCallIsland(immediate = false)
        isExpanded = false
        renderTopIsland(animateSize = true)
    }

    private fun handleEndCallAction() {
        val call = activeCall ?: return
        if (!call.isSimulated) {
            if (call.declineIntent != null) {
                try {
                    call.declineIntent.send()
                } catch (_: Exception) {
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                try {
                    val tm = getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                    @Suppress("DEPRECATION")
                    tm?.endCall()
                } catch (_: SecurityException) {
                }
            }
        }
        activeCall = null
        callDurationSec = 0
        isSpeakerOn = false
        removeActivity(ActivityType.CALL)
        isExpanded = false
        renderTopIsland(animateSize = true)
    }

    private fun toggleSpeaker() {
        try {
            val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            isSpeakerOn = !isSpeakerOn
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = isSpeakerOn
        } catch (_: Exception) {
        }
        renderTopIsland(animateSize = false)
    }

    private fun sendQuickReply(notif: NotificationInfo, replyText: String) {
        if (!notif.isSimulated && notif.replyIntent != null && notif.remoteInput != null) {
            try {
                val bundle = Bundle().apply {
                    putCharSequence(notif.remoteInput.resultKey, replyText)
                }
                val replyFill = Intent()
                RemoteInput.addResultsToIntent(arrayOf(notif.remoteInput), replyFill, bundle)
                notif.replyIntent.send(this, 0, replyFill)
            } catch (_: Exception) {
            }
        }
        activeNotification = notif.copy(text = "تم إرسال ردك: \"$replyText\"")
        replyInputOpen = false
        setTopWindowFocusable(false)
        renderTopIsland(animateSize = true)
        handler.postDelayed({
            if (activeNotification?.key == notif.key) {
                activeNotification = null
                removeActivity(ActivityType.NOTIFICATION)
                renderTopIsland(animateSize = true)
            }
        }, 1800L)
    }

    // =========================================================================
    // UI Helpers
    // =========================================================================

    private fun createEqualizerView(barCount: Int, heightDp: Int, color: Int): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(heightDp))
        }
        repeat(barCount) { idx ->
            val bar = View(this).apply {
                background = GradientDrawable().apply {
                    setColor(color)
                    cornerRadius = dp(2).toFloat()
                }
                pivotY = dp(heightDp).toFloat()
            }
            val lp = LinearLayout.LayoutParams(dp(2.5f), dp(heightDp)).apply {
                if (idx > 0) marginStart = dp(2.5f)
            }
            box.addView(bar, lp)
            eqBars.add(bar)
        }
        return box
    }

    private fun startEqualizerAnimation(active: Boolean) {
        eqAnimator?.cancel()
        if (!active) {
            eqBars.forEach { it.scaleY = 0.28f }
            return
        }
        eqAnimator = ValueAnimator.ofFloat(0f, (Math.PI * 2).toFloat()).apply {
            duration = 950L
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener { anim ->
                val phase = anim.animatedValue as Float
                eqBars.forEachIndexed { idx, bar ->
                    val wave = (kotlin.math.sin((phase + idx * 1.15f).toDouble()).toFloat() + 1f) / 2f
                    bar.scaleY = 0.25f + wave * 0.75f
                }
            }
            start()
        }
    }

    private fun makeText(text: String, sizeSp: Float, color: Int, bold: Boolean = false): TextView {
        return TextView(this).apply {
            this.text = text
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            setTextColor(color)
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
    }

    private fun makeIconView(resId: Int, sizeDp: Int, tintColor: Int): ImageView {
        return ImageView(this).apply {
            setImageResource(resId)
            setColorFilter(tintColor)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
        }
    }

    private fun makeCircularImage(bitmap: Bitmap?, fallbackRes: Int, sizeDp: Int, accentColor: Int): View {
        val sizePx = dp(sizeDp)
        val view = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(sizePx, sizePx)
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, outline: Outline) {
                    outline.setOval(0, 0, v.width, v.height)
                }
            }
            clipToOutline = true
            if (bitmap != null) {
                setImageBitmap(bitmap)
                scaleType = ImageView.ScaleType.CENTER_CROP
            } else {
                setImageResource(fallbackRes)
                setColorFilter(Color.WHITE)
                val pad = (sizePx * 0.24f).toInt()
                setPadding(pad, pad, pad, pad)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(accentColor)
                }
            }
        }
        return view
    }

    private fun makeRoundedImage(bitmap: Bitmap?, fallbackRes: Int, sizeDp: Int, radiusDp: Int, accentColor: Int): View {
        val sizePx = dp(sizeDp)
        val radPx = dp(radiusDp).toFloat()
        return ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(sizePx, sizePx)
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, outline: Outline) {
                    outline.setRoundRect(0, 0, v.width, v.height, radPx)
                }
            }
            clipToOutline = true
            if (bitmap != null) {
                setImageBitmap(bitmap)
                scaleType = ImageView.ScaleType.CENTER_CROP
            } else {
                setImageResource(fallbackRes)
                setColorFilter(Color.WHITE)
                val pad = (sizePx * 0.22f).toInt()
                setPadding(pad, pad, pad, pad)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = radPx
                    setColor(accentColor)
                }
            }
        }
    }

    private fun makePillButton(label: String, bgColor: Int, textColor: Int, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(22).toFloat()
                setColor(bgColor)
            }
            setOnTouchListener { v, event ->
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(80L).start()
                } else if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(140L).start()
                }
                false
            }
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onClick()
            }
        }
    }

    private fun makeRoundIconButton(iconRes: Int, sizeDp: Int, bgColor: Int, tintColor: Int, onClick: () -> Unit): FrameLayout {
        val sizePx = dp(sizeDp)
        val box = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(sizePx, sizePx)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(bgColor)
            }
            isClickable = true
            isFocusable = true
            setOnTouchListener { v, event ->
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    v.animate().scaleX(0.9f).scaleY(0.9f).setDuration(80L).start()
                } else if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(160L)
                        .setInterpolator(OvershootInterpolator(1.5f)).start()
                }
                false
            }
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onClick()
            }
        }
        val icon = ImageView(this).apply {
            setImageResource(iconRes)
            setColorFilter(tintColor)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        val iconSize = (sizePx * 0.46f).toInt()
        box.addView(icon, FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER))
        return box
    }

    private fun removeViewSafe(view: View?) {
        if (view == null) return
        try {
            windowManager.removeView(view)
        } catch (_: Exception) {
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    private fun dp(value: Float): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            resources.displayMetrics
        ).toInt()
    }

    private fun formatDuration(totalSec: Int): String {
        val safe = totalSec.coerceAtLeast(0)
        val m = safe / 60
        val s = safe % 60
        return String.format(Locale.US, "%02d:%02d", m, s)
    }

    companion object {
        private const val CHANNEL_ID = "dynamic_island_overlay_channel"
        private const val NOTIFICATION_ID = 1042

        fun start(context: Context) {
            val intent = Intent(context, DynamicIslandOverlayService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, DynamicIslandOverlayService::class.java))
        }
    }
}
