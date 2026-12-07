package com.chizzz.dynamicisland.model

import android.app.PendingIntent
import android.graphics.Bitmap
import android.graphics.drawable.Drawable

enum class EventType {
    IDLE,
    MEDIA,
    NOTIFICATION,
    CALL,
    CHARGING,
    BLUETOOTH,
    RINGER,
    TIMER
}

data class IslandEvent(
    val type: EventType,
    val title: String,
    val subtitle: String = "",
    val badgeText: String = "",
    val iconRes: Int? = null,
    val iconDrawable: Drawable? = null,
    val albumArt: Bitmap? = null,
    val packageName: String? = null,
    val contentIntent: PendingIntent? = null,
    val isPlaying: Boolean = false,
    val autoDismissMs: Long = 0L
)
