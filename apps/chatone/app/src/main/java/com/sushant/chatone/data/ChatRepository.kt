package com.sushant.chatone.data

import android.content.Context
import android.util.Log
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.rpc
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.broadcast
import io.github.jan.supabase.realtime.broadcastFlow
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.decodeRecord
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import java.time.Instant
import java.time.OffsetDateTime
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** Where the signed-in user is in the sign-in flow. */
sealed interface AccountState {
    data object Loading : AccountState
    data object SignedOut : AccountState
    data class NeedsProfile(val userId: String, val email: String?) : AccountState
    data class Ready(val me: UserEntity) : AccountState
}

/** Message body before encryption (version 1: text only; media comes in milestone 2). */
@Serializable
data class Body(val t: String = "")

/**
 * The one place that talks to Supabase. Everything the UI shows comes from Room; this class keeps Room in step
 * with the server (sync on start, live Realtime changes, push for when the app is closed) and sends the outbox.
 */
class ChatRepository(
    private val context: Context,
    private val remote: SupabaseClient,
    private val db: AppDb,
    private val crypto: Crypto,
    private val scope: CoroutineScope,
    private val notifier: suspend (MessageEntity, ChatEntity) -> Unit,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val syncLock = Mutex()
    private val sendLock = Mutex()
    private val _account = MutableStateFlow<AccountState>(AccountState.Loading)
    val account: StateFlow<AccountState> = _account.asStateFlow()

    /** The chat on screen right now (no notification and no unread count for it). */
    val openChat = MutableStateFlow<String?>(null)
    var appInForeground = false

    private val _online = MutableStateFlow(true)
    val online: StateFlow<Boolean> = _online.asStateFlow()
    private val _signedOutElsewhere = MutableStateFlow(false)
    val signedOutElsewhere: StateFlow<Boolean> = _signedOutElsewhere.asStateFlow()
    fun ackSignedOutElsewhere() { _signedOutElsewhere.value = false }

    private var inbox: RealtimeChannel? = null
    private var heartbeat: Job? = null

    val myId: String? get() = remote.auth.currentUserOrNull()?.id

    /** Background work (push, outbox) waits for the saved session to load before using the network. */
    suspend fun awaitAuth() = remote.auth.awaitInitialization()

    /** Test/demo mode: local sample chats, no network (debug builds and instrumented tests only). */
    @Volatile private var demo = false

    init {
        remote.auth.sessionStatus.onEach { st ->
            if (demo) return@onEach
            when (st) {
                is SessionStatus.Authenticated -> onSignedIn()
                is SessionStatus.NotAuthenticated -> { stopLive(); _account.value = AccountState.SignedOut }
                is SessionStatus.Initializing -> _account.value = AccountState.Loading
                is SessionStatus.RefreshFailure -> { _online.value = false; loadLocalMe() }
            }
        }.launchIn(scope)
    }

    // ---------------------------------------------------------------- account

    /** Creates the account and signs straight in. If the project still asks for email confirmation, the sign-in
     *  fails with "not confirmed" and the screen says so (it never just spins). */
    suspend fun signUp(email: String, password: String) {
        remote.auth.signUpWith(Email) { this.email = email.trim(); this.password = password }
        if (remote.auth.currentSessionOrNull() == null) signIn(email, password)
    }

    suspend fun signIn(email: String, password: String) {
        remote.auth.signInWith(Email) { this.email = email.trim(); this.password = password }
    }

    suspend fun sendPasswordReset(email: String) = remote.auth.resetPasswordForEmail(email.trim())

    suspend fun signOut() {
        runCatching { myId?.let { id -> remote.from("profiles").update({ setToNull("fcm_token") }) { filter { eq("id", id) } } } }
        stopLive()
        remote.auth.signOut()
        db.clearAllTables()
    }

    private suspend fun deviceId(): String =
        db.kv().get(KEY_DEVICE) ?: UUID.randomUUID().toString().also { db.kv().put(KvEntity(KEY_DEVICE, it)) }

    private suspend fun loadLocalMe() {
        val id = myId ?: return
        db.users().get(id)?.let { _account.value = AccountState.Ready(it) }
    }

    private fun onSignedIn(): Job = scope.launch {
        val user = remote.auth.currentUserOrNull() ?: return@launch
        loadLocalMe()
        val row = runCatching { fetchProfile(user.id) }.onFailure { _online.value = false }.getOrElse {
            if (_account.value !is AccountState.Ready) _account.value = AccountState.Loading
            return@launch retryLater { onSignedIn() }
        }
        _online.value = true
        if (row == null) {
            _account.value = AccountState.NeedsProfile(user.id, user.email)
            return@launch
        }
        // One phone per account: this sign-in takes over (new key, new device id); the old phone signs itself out.
        val dev = deviceId()
        if (row.deviceId != dev || row.publicKey != crypto.publicKey) {
            remote.from("profiles").update({
                set("device_id", dev)
                set("public_key", crypto.publicKey)
            }) { filter { eq("id", user.id) } }
        }
        val me = row.copy(deviceId = dev, publicKey = crypto.publicKey).toEntity()
        db.users().upsert(listOf(me))
        _account.value = AccountState.Ready(me)
        startLive()
    }

    private fun retryLater(block: () -> Unit) { scope.launch { delay(RETRY_MS); block() } }

    suspend fun usernameTaken(name: String): Boolean =
        remote.from("profiles").select(Columns.list("id")) { filter { eq("username", name.lowercase()) } }
            .decodeList<IdOnly>().any { it.id != myId }

    suspend fun createProfile(username: String, displayName: String) {
        val id = myId ?: error("not signed in")
        remote.from("profiles").insert(NewProfile(id, username.lowercase(), displayName.trim(), crypto.publicKey, deviceId()))
        onSignedIn().join()
    }

    suspend fun updateProfile(displayName: String, bio: String, hidden: Boolean) {
        val id = myId ?: return
        remote.from("profiles").update({
            set("display_name", displayName.trim())
            set("bio", bio.trim())
            set("hidden_from_search", hidden)
        }) { filter { eq("id", id) } }
        refreshMe()
    }

    suspend fun changeUsername(username: String) {
        val id = myId ?: return
        remote.from("profiles").update({ set("username", username.lowercase()) }) { filter { eq("id", id) } }
        refreshMe()
    }

    suspend fun refreshMe() {
        val id = myId ?: return
        val row = fetchProfile(id) ?: return
        val me = row.toEntity()
        db.users().upsert(listOf(me))
        _account.value = AccountState.Ready(me)
    }

    suspend fun myProfileRow(): ProfileRow? = myId?.let { fetchProfile(it) }

    private suspend fun fetchProfile(id: String): ProfileRow? =
        remote.from("profiles").select { filter { eq("id", id) } }.decodeSingleOrNull<ProfileRow>()

    suspend fun saveFcmToken(token: String) {
        val id = myId ?: return
        runCatching { remote.from("profiles").update({ set("fcm_token", token) }) { filter { eq("id", id) } } }
    }

    /** Tests: back to the real signed-out/signed-in state after demo mode. */
    @androidx.annotation.VisibleForTesting
    fun leaveDemo() {
        demo = false
        _account.value = if (remote.auth.currentUserOrNull() == null) AccountState.SignedOut else AccountState.Loading
    }

    @androidx.annotation.VisibleForTesting
    suspend fun enterDemo() {
        demo = true
        stopLive()
        val now = System.currentTimeMillis()
        val me = UserEntity("demo-me", "sushant", "Sushant Kumar", "Hello from ChatOne", publicKey = null, lastSeen = now)
        val people = listOf(
            UserEntity("demo-a", "aarav", "Aarav Singh", "Exams first", lastSeen = now - 30_000),
            UserEntity("demo-b", "priya.k", "Priya Kumari", lastSeen = now - 3_600_000),
            UserEntity("demo-c", "rohit_raj", "Rohit Raj", lastSeen = now - 90_000_000),
        )
        db.users().upsert(people + me)
        db.chats().upsert(ChatEntity("00000000-0000-4000-8000-000000000001", "direct", otherUserId = "demo-a", lastMessageAt = now - 60_000, lastPreview = "See you at the library at 5?", lastSenderId = "demo-a", unread = 2, pinned = true))
        db.chats().upsert(ChatEntity("00000000-0000-4000-8000-000000000002", "group", name = "STET 2026 study group", myRole = "admin", inviteCode = "a1b2c3d4e5f6a7b8c9", lastMessageAt = now - 3_600_000, lastPreview = "Paper 2 answer key is out", lastSenderId = "demo-b"))
        db.chats().upsert(ChatEntity("00000000-0000-4000-8000-000000000003", "direct", otherUserId = "demo-c", lastMessageAt = now - 90_000_000, lastPreview = "Thanks!", lastSenderId = me.id, muted = true))
        db.chats().upsert(ChatEntity("00000000-0000-4000-8000-000000000004", "direct", otherUserId = "demo-b", myState = "request", lastMessageAt = now - 7_200_000, lastPreview = "Hi, I found you in the STET group", lastSenderId = "demo-b"))
        db.members().upsert(listOf(
            MemberEntity("00000000-0000-4000-8000-000000000001", me.id, lastReadAt = now, lastDeliveredAt = now),
            MemberEntity("00000000-0000-4000-8000-000000000001", "demo-a", lastReadAt = now - 200_000, lastDeliveredAt = now),
            MemberEntity("00000000-0000-4000-8000-000000000002", me.id, role = "admin"),
            MemberEntity("00000000-0000-4000-8000-000000000002", "demo-a"),
            MemberEntity("00000000-0000-4000-8000-000000000002", "demo-b", role = "admin"),
            MemberEntity("00000000-0000-4000-8000-000000000003", me.id),
            MemberEntity("00000000-0000-4000-8000-000000000003", "demo-c", lastReadAt = now, lastDeliveredAt = now),
        ))
        val c1 = "00000000-0000-4000-8000-000000000001"
        listOf(
            MessageEntity("10000000-0000-4000-8000-000000000001", c1, "demo-a", text = "Did you finish the Paper 2 mock?", createdAt = now - 86_400_000),
            MessageEntity("10000000-0000-4000-8000-000000000002", c1, me.id, text = "Yes! Scored 92. The poetry section was tricky.", createdAt = now - 86_000_000),
            MessageEntity("10000000-0000-4000-8000-000000000003", c1, "demo-a", text = "Nice 🎉", createdAt = now - 600_000),
            MessageEntity("10000000-0000-4000-8000-000000000004", c1, me.id, text = "Want to revise together?", replyTo = "10000000-0000-4000-8000-000000000003", createdAt = now - 300_000),
            MessageEntity("10000000-0000-4000-8000-000000000005", c1, "demo-a", text = "See you at the library at 5?", createdAt = now - 60_000),
        ).forEach { db.messages().upsert(it) }
        _account.value = AccountState.Ready(me)
    }

    // ---------------------------------------------------------------- people

    suspend fun search(query: String): List<UserEntity> {
        val q = query.trim().removePrefix("@").lowercase()
        if (q.length < 2) return emptyList()
        val rows = remote.from("profiles").select {
            filter {
                ilike("username", "${q.replace("%", "").replace("_", "\\_")}%")
                eq("hidden_from_search", false)
            }
            limit(20)
        }.decodeList<ProfileRow>()
        return rows.filter { it.id != myId }.map { it.toEntity() }.also { db.users().upsert(it) }
    }

    /** Invite links and QR codes find people even when they are hidden from search. */
    suspend fun findByUsername(username: String): UserEntity? =
        remote.from("profiles").select { filter { eq("username", username.removePrefix("@").lowercase()) } }
            .decodeSingleOrNull<ProfileRow>()?.toEntity()?.also { db.users().upsert(listOf(it)) }

    fun observeUser(id: String): Flow<UserEntity?> = db.users().observe(id)

    suspend fun refreshUser(id: String) {
        runCatching { fetchProfile(id)?.toEntity()?.let { db.users().upsert(listOf(it)) } }
    }

    // ---------------------------------------------------------------- chats

    suspend fun openDirect(other: String): String {
        val id = remote.postgrest.rpc("open_direct_chat", buildJsonObject { put("other", other) }).decodeAs<String>()
        syncChat(id)
        return id
    }

    suspend fun createGroup(name: String, members: List<String>): String {
        val id = remote.postgrest.rpc("create_group", buildJsonObject {
            put("gname", name.trim())
            put("members", kotlinx.serialization.json.JsonArray(members.map { kotlinx.serialization.json.JsonPrimitive(it) }))
        }).decodeAs<String>()
        syncChat(id)
        return id
    }

    suspend fun requestJoin(code: String): String =
        remote.postgrest.rpc("request_join", buildJsonObject { put("code", code) }).decodeAs<String>()

    suspend fun acceptRequest(chatId: String) {
        remote.postgrest.rpc("accept_request", buildJsonObject { put("c", chatId) })
        db.chats().accept(chatId)
    }

    suspend fun leaveChat(chatId: String) {
        val id = myId ?: return
        remote.from("chat_members").delete { filter { eq("chat_id", chatId); eq("user_id", id) } }
        db.chats().delete(chatId)
    }

    suspend fun block(userId: String) {
        val id = myId ?: return
        remote.from("blocks").upsert(buildJsonObject { put("blocker", id); put("blocked", userId) })
    }

    suspend fun setPinned(id: String, on: Boolean) = db.chats().setPinned(id, on)
    suspend fun setArchived(id: String, on: Boolean) = db.chats().setArchived(id, on)
    suspend fun setMuted(id: String, on: Boolean) = db.chats().setMuted(id, on)
    suspend fun setDraft(id: String, text: String) = db.chats().setDraft(id, text)

    // ---------------------------------------------------------------- sync

    /** Brings Room up to date with everything that happened while the app was away. Safe to call often. */
    suspend fun syncAll(): Unit = syncLock.withLock {
        if (demo) return@withLock
        val me = myId ?: return@withLock
        runCatching {
            val mine = remote.from("chat_members").select { filter { eq("user_id", me) } }.decodeList<MemberRow>()
            val chatIds = mine.map { it.chatId }
            if (chatIds.isNotEmpty()) {
                val chats = remote.from("chats").select { filter { isIn("id", chatIds) } }.decodeList<ChatRow>()
                val members = remote.from("chat_members").select { filter { isIn("chat_id", chatIds) } }.decodeList<MemberRow>()
                storeChats(chats, members, me)
            }
            // chats this user left or was removed from
            db.chats().all().filter { it.id !in chatIds }.forEach { db.chats().delete(it.id) }
            pullMessages(me)
            checkStillThisDevice(me)
            _online.value = true
        }.onFailure { e ->
            Log.w(TAG, "sync failed: ${e.javaClass.simpleName}")
            _online.value = false
        }
        Unit
    }

    private suspend fun checkStillThisDevice(me: String) {
        val row = fetchProfile(me) ?: return
        if (row.deviceId != null && row.deviceId != deviceId()) {
            _signedOutElsewhere.value = true
            signOut()
        }
    }

    suspend fun syncChat(chatId: String) {
        val me = myId ?: return
        val chat = remote.from("chats").select { filter { eq("id", chatId) } }.decodeSingleOrNull<ChatRow>() ?: return
        val members = remote.from("chat_members").select { filter { eq("chat_id", chatId) } }.decodeList<MemberRow>()
        storeChats(listOf(chat), members, me)
    }

    private suspend fun storeChats(chats: List<ChatRow>, members: List<MemberRow>, me: String) {
        val byChat = members.groupBy { it.chatId }
        val needed = members.map { it.userId }.distinct()
        if (needed.isNotEmpty()) {
            val profiles = remote.from("profiles").select { filter { isIn("id", needed) } }.decodeList<ProfileRow>()
            db.users().upsert(profiles.map { it.toEntity() })
        }
        chats.forEach { c ->
            val ms = byChat[c.id].orEmpty()
            val mine = ms.firstOrNull { it.userId == me }
            val old = db.chats().get(c.id)
            db.chats().upsert(
                (old ?: ChatEntity(id = c.id, kind = c.kind)).copy(
                    kind = c.kind,
                    name = c.name,
                    otherUserId = if (c.kind == "direct") ms.firstOrNull { it.userId != me }?.userId else null,
                    inviteCode = c.inviteCode,
                    onlyAdminsSend = c.onlyAdminsSend,
                    myRole = mine?.role ?: "member",
                    myState = mine?.state ?: "accepted",
                    lastMessageAt = maxOf(old?.lastMessageAt ?: 0, ts(c.lastMessageAt)),
                ),
            )
            db.members().replace(c.id, ms.map { it.toEntity() })
        }
    }

    private suspend fun pullMessages(me: String) {
        var cursor = db.kv().get(KEY_CURSOR) ?: Instant.EPOCH.toString()
        val touched = HashSet<String>()
        while (true) {
            val page = remote.from("messages").select {
                filter { gt("created_at", cursor) }
                order("created_at", Order.ASCENDING)
                limit(PAGE.toLong())
            }.decodeList<MessageRow>()
            page.forEach { if (store(it, me, notify = page.size < PAGE)) touched += it.chatId }
            page.lastOrNull()?.createdAt?.let { cursor = it; db.kv().put(KvEntity(KEY_CURSOR, it)) }
            if (page.size < PAGE) break
        }
        touched.forEach { markDelivered(it) }
    }

    /** Fetches one message (push while the app is closed) and stores it. */
    suspend fun fetchMessage(id: String) {
        val me = myId ?: return
        val row = remote.from("messages").select { filter { eq("id", id) } }.decodeSingleOrNull<MessageRow>() ?: return
        if (db.chats().get(row.chatId) == null) syncChat(row.chatId)
        if (store(row, me, notify = true)) markDelivered(row.chatId)
    }

    /** Decrypts and saves a message; true when it was new. Edits and deletions update the saved copy. */
    private suspend fun store(row: MessageRow, me: String, notify: Boolean): Boolean {
        val chat = db.chats().get(row.chatId) ?: run { syncChat(row.chatId); db.chats().get(row.chatId) } ?: return false
        val plain = if (row.deleted) null else crypto.open(row.payload, row.chatId, me)
        val body = plain?.let { runCatching { json.decodeFromString<Body>(it.decodeToString()) }.getOrNull() }
        val at = ts(row.createdAt)
        val m = MessageEntity(
            id = row.id, chatId = row.chatId, senderId = row.senderId ?: "", kind = row.kind,
            text = body?.t ?: "", replyTo = row.replyTo, createdAt = at, status = MsgStatus.SENT,
            edited = row.editedAt != null, deleted = row.deleted, unreadable = !row.deleted && body == null,
        )
        val existing = db.messages().get(row.id)
        if (existing != null) {
            db.messages().upsert(m.copy(createdAt = existing.createdAt))
            return false
        }
        db.messages().insertIfNew(m)
        db.chats().setLast(row.chatId, at, preview(m), m.senderId)
        val mineMsg = m.senderId == me
        val onScreen = appInForeground && openChat.value == row.chatId
        if (!mineMsg && !onScreen) db.chats().bumpUnread(row.chatId)
        if (!mineMsg && notify && !onScreen && !chat.muted) notifier(m, chat)
        return true
    }

    fun preview(m: MessageEntity): String = when {
        m.deleted -> "This message was deleted"
        m.unreadable -> "Message can't be read on this phone"
        else -> m.text.lineSequence().firstOrNull().orEmpty().take(PREVIEW)
    }

    // ---------------------------------------------------------------- live

    private fun startLive() {
        val me = myId ?: return
        if (inbox != null) return
        val ch = remote.channel("inbox-$me")
        ch.postgresChangeFlow<PostgresAction>(schema = "public") { table = "messages" }.onEach { a ->
            val rec = when (a) { is PostgresAction.Insert -> a.decodeRecord<MessageRow>(); is PostgresAction.Update -> a.decodeRecord<MessageRow>(); else -> null }
            if (rec != null && store(rec, me, notify = true)) markDelivered(rec.chatId)
        }.launchIn(scope)
        ch.postgresChangeFlow<PostgresAction>(schema = "public") { table = "chat_members" }.onEach { a ->
            when (a) {
                is PostgresAction.Insert -> a.decodeRecord<MemberRow>().let { syncChat(it.chatId) }
                is PostgresAction.Update -> a.decodeRecord<MemberRow>().let { db.members().upsert(listOf(it.toEntity())) }
                is PostgresAction.Delete -> syncAll()
                else -> Unit
            }
        }.launchIn(scope)
        ch.postgresChangeFlow<PostgresAction.Update>(schema = "public") { table = "chats" }.onEach { a ->
            syncChat(a.decodeRecord<ChatRow>().id)
        }.launchIn(scope)
        inbox = ch
        scope.launch {
            runCatching { ch.subscribe(blockUntilSubscribed = true) }.onFailure { Log.w(TAG, "realtime: ${it.javaClass.simpleName}") }
            syncAll()
            flushOutbox()
        }
    }

    private fun stopLive() {
        heartbeat?.cancel(); heartbeat = null
        val ch = inbox ?: return
        inbox = null
        scope.launch { runCatching { remote.realtime.removeChannel(ch) } }
    }

    /** While the app is open: last seen ticks every 45 s so friends see "online". */
    fun onForeground(on: Boolean) {
        appInForeground = on
        if (demo) return
        if (!on) { heartbeat?.cancel(); heartbeat = null; return }
        if (myId == null) return
        scope.launch { syncAll(); flushOutbox() }
        heartbeat?.cancel()
        heartbeat = scope.launch {
            while (isActive) {
                val id = myId ?: break
                runCatching { remote.from("profiles").update({ set("last_seen", Instant.now().toString()) }) { filter { eq("id", id) } } }
                delay(HEARTBEAT_MS)
            }
        }
    }

    /** Typing indicator for one open chat: send with [sendTyping], listen with the returned flow. */
    fun typingChannel(chatId: String): RealtimeChannel = remote.channel("chat-$chatId")

    fun typingFlow(ch: RealtimeChannel): Flow<TypingEvent> = ch.broadcastFlow<TypingEvent>("typing")

    suspend fun sendTyping(ch: RealtimeChannel, typing: Boolean) {
        val me = myId ?: return
        runCatching { ch.broadcast("typing", TypingEvent(me, typing)) }
    }

    suspend fun closeChannel(ch: RealtimeChannel) { runCatching { remote.realtime.removeChannel(ch) } }

    // ---------------------------------------------------------------- send

    /** Saves the message at once (clock icon) and sends it now, or as soon as there is a network. */
    suspend fun send(chatId: String, text: String, replyTo: String? = null): MessageEntity {
        val me = myId ?: (account.value as? AccountState.Ready)?.me?.id ?: error("not signed in")
        val m = MessageEntity(
            id = UUID.randomUUID().toString(), chatId = chatId, senderId = me, text = text,
            replyTo = replyTo, createdAt = System.currentTimeMillis(), status = MsgStatus.PENDING,
        )
        db.messages().upsert(m)
        Diagnostics.count(context, "message_sent")
        db.chats().setLast(chatId, m.createdAt, preview(m), me)
        db.chats().setDraft(chatId, "")
        com.sushant.chatone.work.SendWorker.enqueue(context)
        scope.launch { flushOutbox() }
        return m
    }

    suspend fun retry(id: String) {
        db.messages().setStatus(id, MsgStatus.PENDING)
        flushOutbox()
    }

    suspend fun deletePending(id: String) = db.messages().delete(id)

    /** Sends every message still waiting. True when nothing is left (WorkManager retries otherwise). */
    suspend fun flushOutbox(): Boolean = sendLock.withLock {
        if (demo) return@withLock true
        val me = myId ?: return@withLock true
        var ok = true
        for (m in db.messages().pending()) {
            val sent = runCatching { sendOne(m, me) }
            sent.onFailure { e ->
                if (e is PostgrestRestException && e.code == "23505") {
                    db.messages().setStatus(m.id, MsgStatus.SENT) // already on the server (retried send)
                } else if (e is PostgrestRestException && e.code == "42501") {
                    db.messages().setStatus(m.id, MsgStatus.FAILED) // not allowed (left the group, admins only)
                } else {
                    ok = false; _online.value = false
                }
            }
            if (!ok) break
        }
        if (ok) _online.value = true
        ok
    }

    private suspend fun sendOne(m: MessageEntity, me: String) {
        val keys = recipientKeys(m.chatId)
        val envelope = crypto.seal(json.encodeToString(Body.serializer(), Body(m.text)).toByteArray(), m.chatId, keys)
        val row = remote.from("messages").insert(NewMessage(m.id, m.chatId, me, m.kind, envelope, m.replyTo)) { select() }
            .decodeSingle<MessageRow>()
        db.messages().setSent(m.id, MsgStatus.SENT, ts(row.createdAt))
        db.chats().setLast(m.chatId, ts(row.createdAt), preview(m), me)
    }

    /** Public keys of everyone in the chat (including this phone, so its own messages stay readable). */
    private suspend fun recipientKeys(chatId: String): Map<String, String> {
        var members = db.members().forChat(chatId)
        if (members.isEmpty()) { syncChat(chatId); members = db.members().forChat(chatId) }
        val ids = members.map { it.userId }
        // keys change when someone signs in on a new phone, so read them fresh
        val rows = remote.from("profiles").select(Columns.list("id", "username", "display_name", "public_key")) {
            filter { isIn("id", ids) }
        }.decodeList<KeyRow>()
        return rows.mapNotNull { r -> r.publicKey?.let { r.id to it } }.toMap()
    }

    suspend fun markRead(chatId: String) {
        db.chats().clearUnread(chatId)
        val me = myId ?: return
        val now = Instant.now().toString()
        runCatching {
            remote.from("chat_members").update({ set("last_read_at", now); set("last_delivered_at", now) }) {
                filter { eq("chat_id", chatId); eq("user_id", me) }
            }
        }
    }

    private suspend fun markDelivered(chatId: String) {
        val me = myId ?: return
        if (appInForeground && openChat.value == chatId) return markRead(chatId)
        runCatching {
            remote.from("chat_members").update({ set("last_delivered_at", Instant.now().toString()) }) {
                filter { eq("chat_id", chatId); eq("user_id", me) }
            }
        }
    }

    fun observeChats() = db.chats().observeList()
    fun observeRequests() = db.chats().observeRequests()
    fun observeChatItem(id: String) = db.chats().observeItem(id)
    fun observeChat(id: String) = db.chats().observe(id)
    fun observeMembers(id: String) = db.members().observe(id)
    fun observeMessages(id: String, limit: Int) = db.messages().observe(id, limit)
    fun observePending() = db.messages().observePendingCount().map { it > 0 }

    @Serializable private data class IdOnly(val id: String)

    @Serializable
    private data class KeyRow(
        val id: String,
        val username: String = "",
        @kotlinx.serialization.SerialName("display_name") val displayName: String = "",
        @kotlinx.serialization.SerialName("public_key") val publicKey: String? = null,
    )

    companion object {
        private const val TAG = "ChatOne"
        private const val KEY_DEVICE = "device_id"
        private const val KEY_CURSOR = "msg_cursor"
        private const val PAGE = 200
        private const val PREVIEW = 120
        private const val RETRY_MS = 15_000L
        private const val HEARTBEAT_MS = 45_000L

        fun ts(s: String?): Long = s?.let { runCatching { OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() } ?: 0L
    }
}

fun ProfileRow.toEntity() = UserEntity(
    id = id, username = username, displayName = displayName, bio = bio.orEmpty(), avatarPath = avatarPath,
    publicKey = publicKey, lastSeen = ChatRepository.ts(lastSeen),
)

fun MemberRow.toEntity() = MemberEntity(
    chatId = chatId, userId = userId, role = role, state = state,
    lastDeliveredAt = ChatRepository.ts(lastDeliveredAt), lastReadAt = ChatRepository.ts(lastReadAt),
)
