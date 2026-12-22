package com.sushant.chatone

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sushant.chatone.data.AppDb
import com.sushant.chatone.data.ChatEntity
import com.sushant.chatone.data.Crypto
import com.sushant.chatone.data.MessageEntity
import com.sushant.chatone.data.MsgStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** End-to-end encryption and the local message store (outbox, unread counts, chat order). */
@RunWith(AndroidJUnit4::class)
class CoreTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<App>()

    @Test fun sealedMessageOpensOnlyForItsChat(): Unit = runBlocking {
        val crypto = Crypto(ctx)
        val plain = "Namaste 🙏 — मिलते हैं".toByteArray()
        val env = crypto.seal(plain, "chat-1", mapOf("me" to crypto.publicKey))
        assertFalse("server never sees the text", env.toString().contains("Namaste"))
        assertArrayEquals(plain, crypto.open(env, "chat-1", "me"))
        assertNull("bound to its chat", crypto.open(env, "chat-2", "me"))
        assertNull("no key for another user", crypto.open(env, "chat-1", "someone-else"))
        // tampered ciphertext is rejected, not shown as garbage
        val ct = env["ct"]!!.jsonPrimitive.content
        val flipped = (if (ct.first() == 'A') "B" else "A") + ct.drop(1)
        val bad = JsonObject(env.toMutableMap().apply { put("ct", JsonPrimitive(flipped)) })
        assertNull(crypto.open(bad, "chat-1", "me"))
        assertEquals(1, env["keys"]!!.jsonObject.size)
    }

    @Test fun outboxUnreadAndOrder(): Unit = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ctx, AppDb::class.java).build()
        try {
            db.chats().upsert(ChatEntity("a", "direct", lastMessageAt = 100))
            db.chats().upsert(ChatEntity("b", "group", name = "G", lastMessageAt = 200, pinned = false))
            db.messages().upsert(MessageEntity("m1", "a", "me", text = "hi", createdAt = 300, status = MsgStatus.PENDING))
            assertEquals(listOf("m1"), db.messages().pending().map { it.id })
            assertTrue(db.messages().observePendingCount().first() == 1)
            db.messages().setSent("m1", MsgStatus.SENT, 310)
            assertTrue(db.messages().pending().isEmpty())
            assertEquals(310, db.messages().get("m1")!!.createdAt)

            // a duplicate delivery (live + push) is ignored
            assertEquals(-1L, db.messages().insertIfNew(MessageEntity("m1", "a", "x", createdAt = 999)))

            db.chats().setLast("a", 400, "hi", "me")
            db.chats().setLast("a", 350, "older", "me") // an older message never replaces the newest preview
            assertEquals("hi", db.chats().get("a")!!.lastPreview)
            assertEquals(listOf("a", "b"), db.chats().observeList().first().map { it.id })
            db.chats().setPinned("b", true)
            assertEquals("pinned first", listOf("b", "a"), db.chats().observeList().first().map { it.id })

            db.chats().bumpUnread("a"); db.chats().bumpUnread("a")
            assertEquals(2, db.chats().get("a")!!.unread)
            db.chats().clearUnread("a")
            assertEquals(0, db.chats().get("a")!!.unread)

            db.chats().upsert(ChatEntity("r", "direct", myState = "request", lastMessageAt = 500))
            assertFalse("requests stay out of the chat list", db.chats().observeList().first().any { it.id == "r" })
            assertEquals(listOf("r"), db.chats().observeRequests().first().map { it.id })
        } finally {
            db.close()
        }
    }
}
