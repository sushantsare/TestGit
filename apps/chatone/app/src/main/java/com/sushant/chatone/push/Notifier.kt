package com.sushant.chatone.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.sushant.chatone.MainActivity
import com.sushant.chatone.R
import com.sushant.chatone.data.AppDb
import com.sushant.chatone.data.ChatEntity
import com.sushant.chatone.data.MessageEntity

/** New-message notifications: one per chat (MessagingStyle), with Reply, Mark as read and Mute. */
class Notifier(private val context: Context, private val db: AppDb) {
    private val history = HashMap<String, ArrayDeque<NotificationCompat.MessagingStyle.Message>>()

    fun createChannels() {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_CHATS, context.getString(R.string.channel_chats), NotificationManager.IMPORTANCE_HIGH),
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_GROUPS, context.getString(R.string.channel_groups), NotificationManager.IMPORTANCE_HIGH),
        )
    }

    fun canPost(): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    suspend fun show(m: MessageEntity, chat: ChatEntity) {
        if (!canPost()) return
        val sender = db.users().get(m.senderId)
        val senderName = sender?.displayName ?: context.getString(R.string.someone)
        val group = chat.kind == "group"
        val title = if (group) chat.name ?: context.getString(R.string.group) else senderName
        val text = when {
            m.deleted -> context.getString(R.string.msg_deleted)
            m.unreadable -> context.getString(R.string.msg_unreadable)
            else -> m.text
        }
        val person = Person.Builder().setName(senderName).setKey(m.senderId).build()
        val list = synchronized(history) {
            history.getOrPut(chat.id) { ArrayDeque() }.apply {
                addLast(NotificationCompat.MessagingStyle.Message(text, m.createdAt, person))
                while (size > MAX_LINES) removeFirst()
            }.toList()
        }
        val me = Person.Builder().setName(context.getString(R.string.you)).build()
        val style = NotificationCompat.MessagingStyle(me).setConversationTitle(if (group) title else null).setGroupConversation(group)
        list.forEach { style.addMessage(it) }

        val id = chat.id.hashCode()
        val open = PendingIntent.getActivity(
            context, id,
            Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, "chat/${chat.id}")
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val reply = NotificationCompat.Action.Builder(
            R.drawable.ic_notification, context.getString(R.string.reply),
            NotificationActions.pending(context, NotificationActions.REPLY, chat.id, mutable = true),
        ).addRemoteInput(RemoteInput.Builder(NotificationActions.KEY_TEXT).setLabel(context.getString(R.string.reply)).build())
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY).setShowsUserInterface(false).build()
        val read = NotificationCompat.Action.Builder(
            R.drawable.ic_notification, context.getString(R.string.mark_read),
            NotificationActions.pending(context, NotificationActions.READ, chat.id),
        ).setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_MARK_AS_READ).setShowsUserInterface(false).build()
        val mute = NotificationCompat.Action.Builder(
            R.drawable.ic_notification, context.getString(R.string.mute),
            NotificationActions.pending(context, NotificationActions.MUTE, chat.id),
        ).setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_MUTE).setShowsUserInterface(false).build()

        val n = NotificationCompat.Builder(context, if (group) CH_GROUPS else CH_CHATS)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, R.color.brand))
            .setStyle(style)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(open)
            .addAction(reply).addAction(read).addAction(mute)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id, n) }
    }

    fun cancel(chatId: String) {
        synchronized(history) { history.remove(chatId) }
        NotificationManagerCompat.from(context).cancel(chatId.hashCode())
    }

    companion object {
        const val CH_CHATS = "chats"
        const val CH_GROUPS = "groups"
        private const val MAX_LINES = 7
    }
}
