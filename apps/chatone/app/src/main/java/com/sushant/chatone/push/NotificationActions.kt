package com.sushant.chatone.push

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.sushant.chatone.App
import kotlinx.coroutines.launch

/** Reply, Mark as read and Mute straight from the notification (no app window). */
class NotificationActions : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as App
        val chatId = intent.getStringExtra(EXTRA_CHAT) ?: return
        val done = goAsync()
        app.appScope.launch {
            try {
                app.repo.awaitAuth()
                when (intent.action) {
                    REPLY -> {
                        val text = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(KEY_TEXT)?.toString()?.trim()
                        if (!text.isNullOrEmpty()) {
                            app.repo.send(chatId, text)
                            app.repo.markRead(chatId)
                        }
                        app.notifier.cancel(chatId)
                    }
                    READ -> { app.repo.markRead(chatId); app.notifier.cancel(chatId) }
                    MUTE -> { app.repo.setMuted(chatId, true); app.notifier.cancel(chatId) }
                }
            } finally {
                done.finish()
            }
        }
    }

    companion object {
        const val REPLY = "com.sushant.chatone.REPLY"
        const val READ = "com.sushant.chatone.READ"
        const val MUTE = "com.sushant.chatone.MUTE"
        const val KEY_TEXT = "text"
        private const val EXTRA_CHAT = "chat"

        fun pending(context: Context, action: String, chatId: String, mutable: Boolean = false): PendingIntent =
            PendingIntent.getBroadcast(
                context, (action + chatId).hashCode(),
                Intent(context, NotificationActions::class.java).setAction(action).putExtra(EXTRA_CHAT, chatId),
                PendingIntent.FLAG_UPDATE_CURRENT or (if (mutable) PendingIntent.FLAG_MUTABLE else PendingIntent.FLAG_IMMUTABLE),
            )
    }
}
