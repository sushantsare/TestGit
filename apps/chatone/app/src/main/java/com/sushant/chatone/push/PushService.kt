package com.sushant.chatone.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.sushant.chatone.App
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The server sends a data-only push ({message_id, chat_id}) with no text in it; the phone fetches the encrypted
 * message itself, decrypts it and shows the notification. A message that already arrived live is not shown twice.
 */
class PushService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        val app = application as App
        val id = message.data["message_id"] ?: return
        // FCM gives about 10 s here; finishing inside the call keeps the process alive until it is done
        runBlocking {
            withTimeoutOrNull(FETCH_TIMEOUT_MS) {
                app.repo.awaitAuth()
                runCatching { app.repo.fetchMessage(id) }
            }
        }
    }

    override fun onNewToken(token: String) {
        val app = application as App
        app.appScope.launch { app.repo.awaitAuth(); app.repo.saveFcmToken(token) }
    }

    private companion object { const val FETCH_TIMEOUT_MS = 8_000L }
}
