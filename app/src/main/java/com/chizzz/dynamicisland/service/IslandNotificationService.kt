package com.chizzz.dynamicisland.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.chizzz.dynamicisland.R
import com.chizzz.dynamicisland.data.IslandStateManager
import com.chizzz.dynamicisland.model.EventType
import com.chizzz.dynamicisland.model.IslandEvent

class IslandNotificationService : NotificationListenerService() {

    private var mediaSessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null

    private val sessionListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            bindMediaController(controllers?.firstOrNull())
        }

    private val mediaCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            pushMediaUpdate()
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            pushMediaUpdate()
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        mediaSessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
        val component = ComponentName(this, IslandNotificationService::class.java)
        try {
            mediaSessionManager?.addOnActiveSessionsChangedListener(sessionListener, component)
            val current = mediaSessionManager?.getActiveSessions(component)
            bindMediaController(current?.firstOrNull())
        } catch (_: SecurityException) {
        }

        IslandStateManager.mediaActionHandler = { action ->
            val controls = activeController?.transportControls
            when (action) {
                "PLAY_PAUSE" -> {
                    val state = activeController?.playbackState?.state
                    if (state == PlaybackState.STATE_PLAYING) controls?.pause() else controls?.play()
                }
                "NEXT" -> controls?.skipToNext()
                "PREV" -> controls?.skipToPrevious()
            }
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        try {
            mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionListener)
        } catch (_: Exception) {
        }
        activeController?.unregisterCallback(mediaCallback)
        activeController = null
    }

    private fun bindMediaController(controller: MediaController?) {
        if (activeController?.sessionToken == controller?.sessionToken) return
        activeController?.unregisterCallback(mediaCallback)
        activeController = controller
        activeController?.registerCallback(mediaCallback)
        pushMediaUpdate()
    }

    private fun pushMediaUpdate() {
        val controller = activeController
        val playbackState = controller?.playbackState?.state
        if (controller == null ||
            playbackState == PlaybackState.STATE_NONE ||
            playbackState == PlaybackState.STATE_STOPPED
        ) {
            IslandStateManager.postEvent(IslandEvent(EventType.MEDIA, ""))
            return
        }

        val meta = controller.metadata
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Đang phát nhạc"
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: controller.packageName
        val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val isPlaying = playbackState == PlaybackState.STATE_PLAYING

        IslandStateManager.postEvent(
            IslandEvent(
                type = EventType.MEDIA,
                title = title,
                subtitle = artist,
                badgeText = if (isPlaying) "♫" else "❚❚",
                iconRes = R.drawable.ic_music,
                albumArt = art,
                packageName = controller.packageName,
                isPlaying = isPlaying
            )
        )
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName == packageName) return
        if (sbn.isOngoing) return

        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        val appIcon = try {
            packageManager.getApplicationIcon(sbn.packageName)
        } catch (_: Exception) {
            null
        }

        val isCall = sbn.notification.category == Notification.CATEGORY_CALL

        IslandStateManager.postEvent(
            IslandEvent(
                type = if (isCall) EventType.CALL else EventType.NOTIFICATION,
                title = title.ifBlank { "Thông báo mới" },
                subtitle = text,
                iconRes = if (isCall) R.drawable.ic_call else R.drawable.ic_bell,
                iconDrawable = appIcon,
                packageName = sbn.packageName,
                contentIntent = sbn.notification.contentIntent,
                autoDismissMs = if (isCall) 15000L else 4500L
            )
        )
    }
}
