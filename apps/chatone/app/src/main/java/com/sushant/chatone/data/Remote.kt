package com.sushant.chatone.data

import com.sushant.chatone.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.storage.Storage
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** The one Supabase client. Holds only the publishable key; row-level security decides what each user may touch. */
fun createRemote(): SupabaseClient = createSupabaseClient(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_KEY) {
    install(Auth) {
        scheme = "chatone"
        host = "auth"
    }
    install(Postgrest)
    install(Realtime)
    install(Storage)
    install(Functions)
}

// Rows exactly as the server stores them (backend/001_schema.sql).

@Serializable
data class ProfileRow(
    val id: String,
    val username: String,
    @SerialName("display_name") val displayName: String,
    val bio: String? = null,
    @SerialName("avatar_path") val avatarPath: String? = null,
    @SerialName("hidden_from_search") val hiddenFromSearch: Boolean = false,
    @SerialName("public_key") val publicKey: String? = null,
    @SerialName("device_id") val deviceId: String? = null,
    @SerialName("last_seen") val lastSeen: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("username_changed_at") val usernameChangedAt: String? = null,
)

@Serializable
data class NewProfile(
    val id: String,
    val username: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("public_key") val publicKey: String,
    @SerialName("device_id") val deviceId: String,
)

@Serializable
data class ChatRow(
    val id: String,
    val kind: String,
    val name: String? = null,
    val description: String? = null,
    @SerialName("avatar_path") val avatarPath: String? = null,
    @SerialName("only_admins_send") val onlyAdminsSend: Boolean = false,
    @SerialName("invite_code") val inviteCode: String? = null,
    @SerialName("last_message_at") val lastMessageAt: String? = null,
)

@Serializable
data class MemberRow(
    @SerialName("chat_id") val chatId: String,
    @SerialName("user_id") val userId: String,
    val role: String = "member",
    val state: String = "accepted",
    @SerialName("last_delivered_at") val lastDeliveredAt: String? = null,
    @SerialName("last_read_at") val lastReadAt: String? = null,
)

@Serializable
data class MessageRow(
    val id: String,
    @SerialName("chat_id") val chatId: String,
    @SerialName("sender_id") val senderId: String? = null,
    val kind: String = "text",
    val payload: JsonObject,
    @SerialName("reply_to") val replyTo: String? = null,
    @SerialName("edited_at") val editedAt: String? = null,
    val deleted: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class NewMessage(
    val id: String,
    @SerialName("chat_id") val chatId: String,
    @SerialName("sender_id") val senderId: String,
    val kind: String,
    val payload: JsonObject,
    @SerialName("reply_to") val replyTo: String? = null,
)

/** What a typing broadcast carries (Realtime broadcast, never stored). */
@Serializable
data class TypingEvent(val user: String, val typing: Boolean)
