package com.sushant.videoplayer.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.sushant.videoplayer.PlayerActivity
import com.sushant.videoplayer.R
import com.sushant.videoplayer.VpApp
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest

/** Media notification, lock-screen and headset controls; keeps playing when the screen is off (background play). */
@UnstableApi
class PlaybackService : MediaSessionService() {
    private val app get() = application as VpApp
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val open = PendingIntent.getActivity(this, 0,
            Intent(this, PlayerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra(PlayerActivity.EXTRA_RESUME, true),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        session = MediaSession.Builder(this, app.engine.player).setSessionActivity(open).build()
        setMediaNotificationProvider(DefaultMediaNotificationProvider.Builder(this).setChannelName(R.string.channel_playback).build()
            .apply { setSmallIcon(R.drawable.ic_notification) })
        scope.launch {
            app.engine.playerFlow.collectLatest { p ->
                if (p == null) { session?.release(); session = null; stopSelf() } else if (session?.player !== p) {
                    session?.player = p
                }
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        session?.release() // the player itself belongs to the Engine
        session = null
        scope.cancel()
        super.onDestroy()
    }
}
