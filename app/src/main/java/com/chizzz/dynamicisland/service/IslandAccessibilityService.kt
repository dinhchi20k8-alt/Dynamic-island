package com.chizzz.dynamicisland.service

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.AudioRecordingConfiguration
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telephony.TelephonyManager
import android.transition.AutoTransition
import android.transition.TransitionManager
import android.view.GestureDetector
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.animation.OvershootInterpolator
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.chizzz.dynamicisland.R
import com.chizzz.dynamicisland.data.IslandPrefs
import com.chizzz.dynamicisland.data.IslandStateManager
import com.chizzz.dynamicisland.model.EventType
import com.chizzz.dynamicisland.model.IslandEvent
import kotlin.math.abs

class IslandAccessibilityService : AccessibilityService(), IslandStateManager.Listener {

    private lateinit var windowManager: WindowManager
    private lateinit var prefs: IslandPrefs
    private var rootView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private lateinit var mainPill: LinearLayout
    private lateinit var compactContainer: LinearLayout
    private lateinit var expandedContainer: LinearLayout
    private lateinit var expandedActionsRow: LinearLayout
    private lateinit var splitBubble: View

    private lateinit var ivCompactLeft: ImageView
    private lateinit var tvCompactTitle: TextView
    private lateinit var tvCompactBadge: TextView
    private lateinit var viewPrivacyDot: View

    private lateinit var ivExpandedArt: ImageView
    private lateinit var tvExpandedTitle: TextView
    private lateinit var tvExpandedSubtitle: TextView
    private lateinit var btnPrev: ImageButton
    private lateinit var btnPlayPause: ImageButton
    private lateinit var btnNext: ImageButton
    private lateinit var ivSplitIcon: ImageView

    private var isExpanded = false
    private var currentPrimary: IslandEvent = IslandEvent(EventType.IDLE, "")
    private var currentSecondary: IslandEvent? = null

    private var cameraActiveCount = 0
    private var cameraManager: CameraManager? = null
    private var audioManager: AudioManager? = null

    private val cameraCallback = object : CameraManager.AvailabilityCallback() {
        override fun onCameraUnavailable(cameraId: String) {
            cameraActiveCount++
            IslandStateManager.updatePrivacy(camera = cameraActiveCount > 0)
        }

        override fun onCameraAvailable(cameraId: String) {
            cameraActiveCount = (cameraActiveCount - 1).coerceAtLeast(0)
            IslandStateManager.updatePrivacy(camera = cameraActiveCount > 0)
        }
    }

    private val audioRecordingCallback = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>?) {
            IslandStateManager.updatePrivacy(mic = !configs.isNullOrEmpty())
        }
    }

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_POWER_CONNECTED -> {
                    val bm = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
                    val level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                    IslandStateManager.postEvent(
                        IslandEvent(
                            type = EventType.CHARGING,
                            title = "Đang sạc",
                            subtitle = "Dung lượng pin hiện tại: $level%",
                            badgeText = "$level%",
                            iconRes = R.drawable.ic_battery,
                            autoDismissMs = 3500L
                        )
                    )
                }
                AudioManager.RINGER_MODE_CHANGED_ACTION -> {
                    val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    val modeText = when (am.ringerMode) {
                        AudioManager.RINGER_MODE_SILENT -> "Chế độ Im lặng"
                        AudioManager.RINGER_MODE_VIBRATE -> "Chế độ Rung"
                        else -> "Đã bật Chuông"
                    }
                    IslandStateManager.postEvent(
                        IslandEvent(
                            type = EventType.RINGER,
                            title = modeText,
                            subtitle = "Trạng thái âm thanh hệ thống",
                            iconRes = R.drawable.ic_bell,
                            autoDismissMs = 2500L
                        )
                    )
                }
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    val deviceName = try {
                        val device: BluetoothDevice? =
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                            } else {
                                @Suppress("DEPRECATION")
                                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                            }
                        device?.name ?: "Tai nghe Bluetooth"
                    } catch (_: SecurityException) {
                        "Thiết bị Bluetooth"
                    }
                    IslandStateManager.postEvent(
                        IslandEvent(
                            type = EventType.BLUETOOTH,
                            title = deviceName,
                            subtitle = "Đã kết nối thiết bị âm thanh",
                            badgeText = "BT",
                            iconRes = R.drawable.ic_bluetooth,
                            autoDismissMs = 3500L
                        )
                    )
                }
                TelephonyManager.ACTION_PHONE_STATE_CHANGED -> {
                    val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
                    if (state == TelephonyManager.EXTRA_STATE_RINGING) {
                        IslandStateManager.postEvent(
                            IslandEvent(
                                type = EventType.CALL,
                                title = "Cuộc gọi đến",
                                subtitle = "Chạm để mở màn hình cuộc gọi",
                                badgeText = "Gọi",
                                iconRes = R.drawable.ic_call
                            )
                        )
                    } else if (state == TelephonyManager.EXTRA_STATE_IDLE) {
                        IslandStateManager.postEvent(IslandEvent(EventType.CALL, ""))
                    }
                }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility", "InflateParams")
    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs = IslandPrefs(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val view = LayoutInflater.from(this).inflate(R.layout.layout_dynamic_island, null)
        rootView = view

        mainPill = view.findViewById(R.id.islandMainPill)
        compactContainer = view.findViewById(R.id.compactContainer)
        expandedContainer = view.findViewById(R.id.expandedContainer)
        expandedActionsRow = view.findViewById(R.id.expandedActionsRow)
        splitBubble = view.findViewById(R.id.islandSplitBubble)

        ivCompactLeft = view.findViewById(R.id.ivCompactLeft)
        tvCompactTitle = view.findViewById(R.id.tvCompactTitle)
        tvCompactBadge = view.findViewById(R.id.tvCompactBadge)
        viewPrivacyDot = view.findViewById(R.id.viewPrivacyDot)

        ivExpandedArt = view.findViewById(R.id.ivExpandedArt)
        tvExpandedTitle = view.findViewById(R.id.tvExpandedTitle)
        tvExpandedSubtitle = view.findViewById(R.id.tvExpandedSubtitle)
        btnPrev = view.findViewById(R.id.btnActionPrev)
        btnPlayPause = view.findViewById(R.id.btnActionPlayPause)
        btnNext = view.findViewById(R.id.btnActionNext)
        ivSplitIcon = view.findViewById(R.id.ivSplitIcon)

        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS

        layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = prefs.offsetX
            y = prefs.offsetY
        }

        windowManager.addView(view, layoutParams)
        setupInteractions()
        registerSystemMonitors()
        IslandStateManager.addListener(this)
        renderState()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupInteractions() {
        val gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (isExpanded) {
                    collapseIsland()
                } else {
                    launchTargetApp(currentPrimary)
                }
                return true
            }

            override fun onLongPress(e: MotionEvent) {
                if (currentPrimary.type != EventType.IDLE) {
                    if (isExpanded) collapseIsland() else expandIsland()
                }
            }

            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (abs(velocityX) > 600f && currentPrimary.type != EventType.IDLE) {
                    collapseIsland()
                    IslandStateManager.dismissCurrent()
                    return true
                }
                return false
            }
        })

        mainPill.setOnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)
            true
        }

        splitBubble.setOnClickListener {
            currentSecondary?.let { launchTargetApp(it) }
        }

        btnPrev.setOnClickListener { IslandStateManager.mediaActionHandler?.invoke("PREV") }
        btnPlayPause.setOnClickListener { IslandStateManager.mediaActionHandler?.invoke("PLAY_PAUSE") }
        btnNext.setOnClickListener { IslandStateManager.mediaActionHandler?.invoke("NEXT") }
    }

    private fun launchTargetApp(event: IslandEvent) {
        try {
            if (event.contentIntent != null) {
                event.contentIntent.send()
                return
            }
            val pkg = event.packageName ?: return
            val launchIntent = packageManager.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(launchIntent)
            }
        } catch (_: Exception) {
        }
    }

    private fun expandIsland() {
        isExpanded = true
        renderState()
    }

    private fun collapseIsland() {
        isExpanded = false
        renderState()
    }

    override fun onStateUpdated(primary: IslandEvent, secondary: IslandEvent?) {
        currentPrimary = primary
        currentSecondary = secondary
        if (primary.type == EventType.IDLE) {
            isExpanded = false
        }
        renderState()
    }

    override fun onPrivacyUpdated(cameraActive: Boolean, micActive: Boolean) {
        if (!::viewPrivacyDot.isInitialized) return
        if (cameraActive || micActive) {
            viewPrivacyDot.visibility = View.VISIBLE
            val dotDrawable = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (cameraActive) Color.parseColor("#30D158") else Color.parseColor("#FF9F0A"))
            }
            viewPrivacyDot.background = dotDrawable
        } else {
            viewPrivacyDot.visibility = View.GONE
        }
    }

    override fun onLayoutConfigChanged() {
        layoutParams?.let { lp ->
            lp.x = prefs.offsetX
            lp.y = prefs.offsetY
            rootView?.let { windowManager.updateViewLayout(it, lp) }
        }
        renderState()
    }

    private fun renderState() {
        val root = rootView as? ViewGroup ?: return
        val transition = AutoTransition().apply {
            duration = 280L
            interpolator = OvershootInterpolator(0.9f)
        }
        TransitionManager.beginDelayedTransition(root, transition)

        val lp = mainPill.layoutParams
        if (isExpanded && currentPrimary.type != EventType.IDLE) {
            lp.width = dpToPx(340)
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
            compactContainer.visibility = View.GONE
            expandedContainer.visibility = View.VISIBLE
            splitBubble.visibility = View.GONE

            tvExpandedTitle.text = currentPrimary.title
            tvExpandedSubtitle.text = currentPrimary.subtitle

            when {
                currentPrimary.albumArt != null -> ivExpandedArt.setImageBitmap(currentPrimary.albumArt)
                currentPrimary.iconDrawable != null -> ivExpandedArt.setImageDrawable(currentPrimary.iconDrawable)
                currentPrimary.iconRes != null -> ivExpandedArt.setImageResource(currentPrimary.iconRes!!)
            }

            if (currentPrimary.type == EventType.MEDIA) {
                expandedActionsRow.visibility = View.VISIBLE
                btnPlayPause.setImageResource(
                    if (currentPrimary.isPlaying) R.drawable.ic_pause else R.drawable.ic_play
                )
            } else {
                expandedActionsRow.visibility = View.GONE
            }
        } else {
            expandedContainer.visibility = View.GONE
            compactContainer.visibility = View.VISIBLE

            if (currentPrimary.type == EventType.IDLE) {
                lp.width = dpToPx(prefs.pillWidthDp)
                lp.height = dpToPx(prefs.pillHeightDp)
                ivCompactLeft.visibility = View.GONE
                tvCompactTitle.visibility = View.GONE
                tvCompactBadge.visibility = View.GONE
            } else {
                lp.width = dpToPx(230)
                lp.height = dpToPx(38)
                ivCompactLeft.visibility = View.VISIBLE
                tvCompactTitle.visibility = View.VISIBLE
                tvCompactTitle.text = currentPrimary.title

                when {
                    currentPrimary.albumArt != null -> ivCompactLeft.setImageBitmap(currentPrimary.albumArt)
                    currentPrimary.iconDrawable != null -> ivCompactLeft.setImageDrawable(currentPrimary.iconDrawable)
                    currentPrimary.iconRes != null -> ivCompactLeft.setImageResource(currentPrimary.iconRes!!)
                }

                if (currentPrimary.badgeText.isNotBlank()) {
                    tvCompactBadge.visibility = View.VISIBLE
                    tvCompactBadge.text = currentPrimary.badgeText
                } else {
                    tvCompactBadge.visibility = View.GONE
                }
            }

            // Dual Live Activities -> Split Island Bubble
            if (currentSecondary != null && currentPrimary.type != EventType.IDLE) {
                splitBubble.visibility = View.VISIBLE
                currentSecondary?.iconRes?.let { ivSplitIcon.setImageResource(it) }
            } else {
                splitBubble.visibility = View.GONE
            }
        }
        mainPill.layoutParams = lp
    }

    private fun registerSystemMonitors() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(TelephonyManager.ACTION_PHONE_STATE_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(systemReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(systemReceiver, filter)
        }

        cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
        cameraManager?.registerAvailabilityCallback(cameraCallback, Handler(Looper.getMainLooper()))

        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager?.registerAudioRecordingCallback(audioRecordingCallback, Handler(Looper.getMainLooper()))
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        IslandStateManager.removeListener(this)
        try {
            unregisterReceiver(systemReceiver)
            cameraManager?.unregisterAvailabilityCallback(cameraCallback)
            audioManager?.unregisterAudioRecordingCallback(audioRecordingCallback)
            rootView?.let { windowManager.removeView(it) }
        } catch (_: Exception) {
        }
    }
}
