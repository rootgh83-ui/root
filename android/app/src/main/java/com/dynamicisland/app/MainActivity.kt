package com.dynamicisland.app

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: IslandPrefs
    private lateinit var overlayStatusText: TextView
    private lateinit var notifStatusText: TextView
    private lateinit var phoneStatusText: TextView
    private lateinit var masterSwitch: SwitchCompat

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshPermissionBadges()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = IslandPrefs(this)
        window.statusBarColor = Color.parseColor("#07090D")
        window.navigationBarColor = Color.parseColor("#07090D")

        setContentView(buildContentView())
        refreshPermissionBadges()

        // Auto-start overlay service when already permitted & enabled
        if (prefs.overlayEnabled && Settings.canDrawOverlays(this)) {
            DynamicIslandOverlayService.start(this)
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionBadges()
        masterSwitch.isChecked = prefs.overlayEnabled && Settings.canDrawOverlays(this)
        if (prefs.overlayEnabled && Settings.canDrawOverlays(this) && !IslandEventBus.isOverlayRunning) {
            DynamicIslandOverlayService.start(this)
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (prefs.handGripMode == IslandPrefs.GRIP_AUTO && ev.actionMasked == MotionEvent.ACTION_DOWN) {
            val width = resources.displayMetrics.widthPixels
            val side = if (ev.rawX >= width / 2f) IslandPrefs.GRIP_RIGHT else IslandPrefs.GRIP_LEFT
            if (prefs.lastDetectedSide != side) {
                prefs.lastDetectedSide = side
                IslandEventBus.notifySettingsChanged()
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun buildContentView(): View {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#07090D"))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            isVerticalScrollBarEnabled = false
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(22), dp(18), dp(32))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        // Header
        root.addView(makeText("الجزيرة التفاعلية", 24f, Color.WHITE, bold = true))
        root.addView(
            makeText(
                "تطبيق أندرويد حقيقي يعمل فوق جميع التطبيقات مع الجزيرة الثانوية العمودية للمكالمات بأسلوب HarmonyOS.",
                13f,
                Color.parseColor("#94A3B8")
            ).apply {
                setPadding(0, dp(6), 0, dp(18))
            }
        )

        // Master Service Toggle Card
        val masterCard = makeCard()
        val masterRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val masterTextBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        masterTextBox.addView(makeText("تشغيل الجزيرة فوق التطبيقات", 15f, Color.WHITE, bold = true))
        masterTextBox.addView(makeText("تفعيل الكبسولة التفاعلية في أعلى الشاشة", 11.5f, Color.parseColor("#94A3B8")))
        masterRow.addView(masterTextBox, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        masterSwitch = SwitchCompat(this).apply {
            isChecked = prefs.overlayEnabled && Settings.canDrawOverlays(this@MainActivity)
            setOnCheckedChangeListener { _, checked ->
                prefs.overlayEnabled = checked
                if (checked) {
                    if (Settings.canDrawOverlays(this@MainActivity)) {
                        DynamicIslandOverlayService.start(this@MainActivity)
                        toast("تم تشغيل الجزيرة التفاعلية")
                    } else {
                        isChecked = false
                        requestOverlayPermission()
                    }
                } else {
                    DynamicIslandOverlayService.stop(this@MainActivity)
                    toast("تم إيقاف الخدمة")
                }
            }
        }
        masterRow.addView(masterSwitch)
        masterCard.addView(masterRow)
        root.addView(masterCard, cardLayoutParams())

        // Permissions Card
        val permCard = makeCard()
        permCard.addView(makeSectionTitle("الأذونات المطلوبة"))

        overlayStatusText = makeStatusRow(
            permCard,
            "الظهور فوق التطبيقات الأخرى",
            "لعرض الكبسولة والجزيرة الجانبية للمكالمات",
            "تفعيل"
        ) { requestOverlayPermission() }

        notifStatusText = makeStatusRow(
            permCard,
            "قراءة الإشعارات والوسائط",
            "لإظهار رسائل واتساب والتحكم في الموسيقى",
            "فتح"
        ) { openNotificationListenerSettings() }

        phoneStatusText = makeStatusRow(
            permCard,
            "المكالمات والإشعارات",
            "للتعرف على المكالمات الواردة والرد عليها",
            "سماح"
        ) { requestRuntimePermissions() }

        root.addView(permCard, cardLayoutParams())

        // Quick Test Overlay Card (launches REAL floating windows above all apps!)
        val testCard = makeCard()
        testCard.addView(makeSectionTitle("اختبار فوري فوق الشاشة"))
        testCard.addView(
            makeText("اضغط لتجربة الجزيرة العائمة الفعلية فوق الهاتف:", 11.5f, Color.parseColor("#94A3B8"))
                .apply { setPadding(0, 0, 0, dp(10)) }
        )

        testCard.addView(
            makeActionButton("اختبار مكالمة واردة (عمودية على الحافة)", "#10B981", "#050507") {
                if (!ensureOverlayReady()) return@makeActionButton
                IslandEventBus.postIncomingCall(
                    CallInfo(
                        key = "sim_call_${System.currentTimeMillis()}",
                        callerName = "طارق المنصور",
                        subtitle = "مكالمة هاتفية",
                        avatar = null,
                        answerIntent = null,
                        declineIntent = null,
                        isIncoming = true,
                        isSimulated = true
                    )
                )
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)).apply { bottomMargin = dp(8) }
        )

        val testRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        testRow.addView(
            makeActionButton("إشعار رسالة", "#1DFFFFFF", "#F8FAFC") {
                if (!ensureOverlayReady()) return@makeActionButton
                IslandEventBus.postNotification(
                    NotificationInfo(
                        key = "sim_notif_${System.currentTimeMillis()}",
                        appLabel = "واتساب",
                        sender = "سارة الأحمد",
                        text = "هل يمكنك مراجعة التصميم الجديد الآن؟",
                        avatar = null,
                        replyIntent = null,
                        remoteInput = null,
                        isSimulated = true
                    )
                )
            },
            LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(8) }
        )
        testRow.addView(
            makeActionButton("مؤقت 60 ثانية", "#1DFFFFFF", "#7DD3FC") {
                if (!ensureOverlayReady()) return@makeActionButton
                IslandEventBus.postTimer("مؤقت سريع", 60)
            },
            LinearLayout.LayoutParams(0, dp(42), 1f)
        )
        testCard.addView(testRow)
        root.addView(testCard, cardLayoutParams())

        // Capsule Customization Card
        val sizeCard = makeCard()
        sizeCard.addView(makeSectionTitle("تخصيص الكبسولة الرئيسية"))

        sizeCard.addView(
            makeSliderBlock("عرض الكبسولة", prefs.capsuleWidthDp, 108, 212, "dp") { valDp ->
                prefs.capsuleWidthDp = valDp
                IslandEventBus.notifySettingsChanged()
            }
        )
        sizeCard.addView(
            makeSliderBlock("ارتفاع الكبسولة", prefs.capsuleHeightDp, 28, 46, "dp") { valDp ->
                prefs.capsuleHeightDp = valDp
                IslandEventBus.notifySettingsChanged()
            }
        )

        sizeCard.addView(
            makeText("موضع الكاميرا الأمامية", 12.5f, Color.parseColor("#CBD5E1"), bold = true)
                .apply { setPadding(0, dp(10), 0, dp(6)) }
        )
        sizeCard.addView(
            makeSegmentedControl(
                options = listOf(
                    IslandPrefs.POS_RIGHT to "يمين",
                    IslandPrefs.POS_CENTER to "وسط",
                    IslandPrefs.POS_LEFT to "يسار"
                ),
                selectedValue = prefs.capsulePosition,
                accentColor = Color.WHITE,
                accentTextColor = Color.parseColor("#050507")
            ) { newPos ->
                prefs.capsulePosition = newPos
                IslandEventBus.notifySettingsChanged()
            }
        )
        root.addView(sizeCard, cardLayoutParams())

        // HarmonyOS Vertical Edge Call Island Card
        val edgeCard = makeCard()
        edgeCard.addView(makeSectionTitle("الجزيرة الثانوية العمودية للمكالمات"))

        val edgeToggleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(10))
        }
        val edgeDesc = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        edgeDesc.addView(makeText("تفعيل وضع الإبهام العمودي", 13.5f, Color.WHITE, bold = true))
        edgeDesc.addView(makeText("تظهر المكالمة عمودياً على أقصى حافة الشاشة", 11.5f, Color.parseColor("#94A3B8")))
        edgeToggleRow.addView(edgeDesc, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        edgeToggleRow.addView(SwitchCompat(this).apply {
            isChecked = prefs.secondaryCallEnabled
            setOnCheckedChangeListener { _, checked ->
                prefs.secondaryCallEnabled = checked
                IslandEventBus.notifySettingsChanged()
            }
        })
        edgeCard.addView(edgeToggleRow)

        edgeCard.addView(
            makeText("وضع مسكة اليد", 12.5f, Color.parseColor("#CBD5E1"), bold = true)
                .apply { setPadding(0, dp(4), 0, dp(6)) }
        )
        edgeCard.addView(
            makeSegmentedControl(
                options = listOf(
                    IslandPrefs.GRIP_RIGHT to "يمين",
                    IslandPrefs.GRIP_LEFT to "يسار",
                    IslandPrefs.GRIP_AUTO to "تلقائي"
                ),
                selectedValue = prefs.handGripMode,
                accentColor = Color.parseColor("#10B981"),
                accentTextColor = Color.parseColor("#050507")
            ) { mode ->
                prefs.handGripMode = mode
                IslandEventBus.notifySettingsChanged()
            }
        )

        val glowRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(16), 0, 0)
        }
        val glowDesc = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        glowDesc.addView(makeText("التأثيرات الضوئية حول الحواف", 13.5f, Color.WHITE, bold = true))
        glowDesc.addView(makeText("توهج متغير حسب نوع النشاط", 11.5f, Color.parseColor("#94A3B8")))
        glowRow.addView(glowDesc, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        glowRow.addView(SwitchCompat(this).apply {
            isChecked = prefs.edgeGlowEnabled
            setOnCheckedChangeListener { _, checked ->
                prefs.edgeGlowEnabled = checked
                IslandEventBus.notifySettingsChanged()
            }
        })
        edgeCard.addView(glowRow)
        root.addView(edgeCard, cardLayoutParams())

        scroll.addView(root)
        return scroll
    }

    private fun ensureOverlayReady(): Boolean {
        if (!Settings.canDrawOverlays(this)) {
            requestOverlayPermission()
            return false
        }
        if (!IslandEventBus.isOverlayRunning) {
            prefs.overlayEnabled = true
            DynamicIslandOverlayService.start(this)
        }
        return true
    }

    private fun requestOverlayPermission() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivity(intent)
        toast("قم بتفعيل إذن الظهور فوق التطبيقات الأخرى")
    }

    private fun openNotificationListenerSettings() {
        try {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            toast("فعّل خيار الجزيرة التفاعلية من القائمة")
        } catch (_: Exception) {
            toast("افتح إعدادات الوصول للإشعارات يدوياً")
        }
    }

    private fun requestRuntimePermissions() {
        val needed = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.READ_PHONE_STATE)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.ANSWER_PHONE_CALLS) != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.ANSWER_PHONE_CALLS)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (needed.isEmpty()) {
            toast("جميع أذونات المكالمات مفعّلة")
        } else {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    private fun isNotificationServiceEnabled(): Boolean {
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
        if (TextUtils.isEmpty(flat)) return false
        val target = ComponentName(this, IslandNotificationService::class.java).flattenToString()
        return flat.split(":").any { it.equals(target, ignoreCase = true) }
    }

    private fun refreshPermissionBadges() {
        val hasOverlay = Settings.canDrawOverlays(this)
        overlayStatusText.text = if (hasOverlay) "مفعّل" else "مطلوب"
        overlayStatusText.setTextColor(Color.parseColor(if (hasOverlay) "#34D399" else "#FBBF24"))

        val hasNotif = isNotificationServiceEnabled()
        notifStatusText.text = if (hasNotif) "مفعّل" else "مطلوب"
        notifStatusText.setTextColor(Color.parseColor(if (hasNotif) "#34D399" else "#FBBF24"))

        val hasPhone = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
        phoneStatusText.text = if (hasPhone) "مفعّل" else "مطلوب"
        phoneStatusText.setTextColor(Color.parseColor(if (hasPhone) "#34D399" else "#FBBF24"))
    }

    // =========================================================================
    // UI Helpers
    // =========================================================================

    private fun makeCard(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(Color.parseColor("#0E1219"))
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), Color.parseColor("#1AFFFFFF"))
            }
        }
    }

    private fun cardLayoutParams(): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp(14)
        }
    }

    private fun makeSectionTitle(text: String): TextView {
        return makeText(text, 15f, Color.WHITE, bold = true).apply {
            setPadding(0, 0, 0, dp(10))
        }
    }

    private fun makeStatusRow(
        parent: LinearLayout,
        title: String,
        subtitle: String,
        buttonLabel: String,
        onClick: () -> Unit
    ): TextView {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(8))
        }
        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        info.addView(makeText(title, 13.5f, Color.WHITE, bold = true))
        info.addView(makeText(subtitle, 11f, Color.parseColor("#94A3B8")))
        val statusTxt = makeText("مطلوب", 11f, Color.parseColor("#FBBF24"), bold = true).apply {
            setPadding(0, dp(2), 0, 0)
        }
        info.addView(statusTxt)
        row.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val btn = makeActionButton(buttonLabel, "#1E293B", "#F8FAFC", onClick)
        row.addView(btn, LinearLayout.LayoutParams(dp(72), dp(36)))
        parent.addView(row)
        return statusTxt
    }

    private fun makeSliderBlock(
        label: String,
        initial: Int,
        min: Int,
        max: Int,
        unit: String,
        onChange: (Int) -> Unit
    ): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(6), 0, dp(6))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val valueText = makeText("$initial $unit", 12f, Color.parseColor("#E2E8F0"), bold = true)
        header.addView(makeText(label, 12.5f, Color.parseColor("#CBD5E1")), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(valueText)
        box.addView(header)

        val seekBar = SeekBar(this).apply {
            this.max = max - min
            progress = initial - min
            setPadding(dp(4), dp(8), dp(4), dp(8))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, prog: Int, fromUser: Boolean) {
                    val value = min + prog
                    valueText.text = "$value $unit"
                    if (fromUser) onChange(value)
                }

                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        box.addView(seekBar)
        return box
    }

    private fun makeSegmentedControl(
        options: List<Pair<String, String>>,
        selectedValue: String,
        accentColor: Int,
        accentTextColor: Int,
        onSelected: (String) -> Unit
    ): View {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#14FFFFFF"))
                cornerRadius = dp(14).toFloat()
            }
        }

        val buttons = mutableListOf<Pair<String, TextView>>()
        fun updateVisuals(active: String) {
            buttons.forEach { (value, tv) ->
                val isSel = value == active
                tv.setTextColor(if (isSel) accentTextColor else Color.parseColor("#CBD5E1"))
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(if (isSel) accentColor else Color.TRANSPARENT)
                }
            }
        }

        options.forEach { (value, label) ->
            val tv = makeText(label, 12.5f, Color.WHITE, bold = true).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(9), 0, dp(9))
                setOnClickListener {
                    updateVisuals(value)
                    onSelected(value)
                }
            }
            buttons.add(value to tv)
            container.addView(tv, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        updateVisuals(selectedValue)
        return container
    }

    private fun makeActionButton(label: String, bgHex: String, textHex: String, onClick: () -> Unit): TextView {
        return makeText(label, 12.5f, Color.parseColor(textHex), bold = true).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor(bgHex))
            }
            setOnClickListener { onClick() }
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

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }
}
