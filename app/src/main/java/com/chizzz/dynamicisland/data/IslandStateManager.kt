package com.chizzz.dynamicisland.data

import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import com.chizzz.dynamicisland.R
import com.chizzz.dynamicisland.model.EventType
import com.chizzz.dynamicisland.model.IslandEvent

object IslandStateManager {

    interface Listener {
        fun onStateUpdated(primary: IslandEvent, secondary: IslandEvent?)
        fun onPrivacyUpdated(cameraActive: Boolean, micActive: Boolean)
        fun onLayoutConfigChanged()
    }

    private val handler = Handler(Looper.getMainLooper())
    private val listeners = mutableSetOf<Listener>()

    private var transientEvent: IslandEvent? = null
    private var mediaEvent: IslandEvent? = null
    private var timerEvent: IslandEvent? = null
    private var callEvent: IslandEvent? = null

    private var cameraInUse = false
    private var micInUse = false
    private var activeTimer: CountDownTimer? = null

    var mediaActionHandler: ((String) -> Unit)? = null

    fun addListener(listener: Listener) {
        listeners.add(listener)
        notifyState()
        listener.onPrivacyUpdated(cameraInUse, micInUse)
    }

    fun removeListener(listener: Listener) {
        listeners.remove(listener)
    }

    fun notifyConfigChanged() {
        handler.post {
            listeners.forEach { it.onLayoutConfigChanged() }
        }
    }

    fun postEvent(event: IslandEvent) {
        handler.post {
            when (event.type) {
                EventType.MEDIA -> {
                    mediaEvent = if (event.title.isBlank()) null else event
                }
                EventType.CALL -> {
                    callEvent = if (event.title.isBlank()) null else event
                }
                EventType.TIMER -> {
                    timerEvent = if (event.title.isBlank()) null else event
                }
                EventType.IDLE -> {
                    transientEvent = null
                }
                else -> {
                    transientEvent = event
                    handler.removeCallbacks(clearTransientRunnable)
                    if (event.autoDismissMs > 0L) {
                        handler.postDelayed(clearTransientRunnable, event.autoDismissMs)
                    }
                }
            }
            notifyState()
        }
    }

    fun dismissCurrent() {
        handler.post {
            when {
                transientEvent != null -> transientEvent = null
                callEvent != null -> callEvent = null
                timerEvent != null -> {
                    activeTimer?.cancel()
                    timerEvent = null
                }
                mediaEvent != null -> mediaEvent = null
            }
            notifyState()
        }
    }

    fun updatePrivacy(camera: Boolean? = null, mic: Boolean? = null) {
        handler.post {
            camera?.let { cameraInUse = it }
            mic?.let { micInUse = it }
            listeners.forEach { it.onPrivacyUpdated(cameraInUse, micInUse) }
        }
    }

    fun startDemoTimer(seconds: Int) {
        activeTimer?.cancel()
        activeTimer = object : CountDownTimer(seconds * 1000L, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                val sec = millisUntilFinished / 1000L
                val formatted = String.format("%02d:%02d", sec / 60, sec % 60)
                postEvent(
                    IslandEvent(
                        type = EventType.TIMER,
                        title = "Hẹn giờ",
                        subtitle = "Còn lại $formatted",
                        badgeText = formatted,
                        iconRes = R.drawable.ic_timer
                    )
                )
            }

            override fun onFinish() {
                timerEvent = null
                postEvent(
                    IslandEvent(
                        type = EventType.NOTIFICATION,
                        title = "Hết giờ!",
                        subtitle = "Bộ đếm ngược đã hoàn tất",
                        iconRes = R.drawable.ic_timer,
                        autoDismissMs = 4000L
                    )
                )
            }
        }.start()
    }

    private val clearTransientRunnable = Runnable {
        transientEvent = null
        notifyState()
    }

    private fun notifyState() {
        val activeList = listOfNotNull(callEvent, transientEvent, mediaEvent, timerEvent)
        val primary = activeList.firstOrNull() ?: IslandEvent(EventType.IDLE, "")
        val secondary = if (activeList.size >= 2) activeList[1] else null
        listeners.forEach { it.onStateUpdated(primary, secondary) }
    }
}
