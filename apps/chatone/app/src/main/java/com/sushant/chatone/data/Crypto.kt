package com.sushant.chatone.data

import android.content.Context
import android.util.Base64
import com.google.crypto.tink.HybridDecrypt
import com.google.crypto.tink.HybridEncrypt
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.TinkProtoKeysetFormat
import com.google.crypto.tink.hybrid.HybridConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * End-to-end encryption. The server only ever sees [Envelope] JSON:
 * `{"v":1,"iv":…,"ct":…,"keys":{user_id: wrapped message key}}`.
 * Each message has its own random AES-256-GCM key, wrapped for every member with their Tink hybrid public key
 * (DHKEM X25519 / HKDF-SHA256 / AES-256-GCM). The chat id is bound as context, so a message can't be replayed
 * into another chat.
 */
class Crypto(context: Context) {
    private val handle: KeysetHandle by lazy {
        HybridConfig.register()
        AndroidKeysetManager.Builder()
            .withSharedPref(context, KEYSET_NAME, PREF_FILE)
            .withKeyTemplate(KeyTemplates.get(TEMPLATE))
            .withMasterKeyUri(MASTER_KEY)
            .build()
            .keysetHandle
    }
    private val decrypter: HybridDecrypt by lazy { handle.getPrimitive(RegistryConfiguration.get(), HybridDecrypt::class.java) }
    private val encrypters = HashMap<String, HybridEncrypt>()

    /** This phone's public key, to publish on the profile. */
    val publicKey: String by lazy { b64(TinkProtoKeysetFormat.serializeKeysetWithoutSecret(handle.publicKeysetHandle)) }

    fun seal(plain: ByteArray, chatId: String, recipients: Map<String, String>): JsonObject {
        require(recipients.isNotEmpty()) { "no recipients" }
        val key = ByteArray(32).also(rng::nextBytes)
        val iv = ByteArray(12).also(rng::nextBytes)
        val ct = aes(Cipher.ENCRYPT_MODE, key, iv, plain, chatId)
        val ctx = chatId.toByteArray()
        return buildJsonObject {
            put("v", 1)
            put("iv", b64(iv))
            put("ct", b64(ct))
            putJsonObject("keys") {
                recipients.forEach { (user, pub) ->
                    runCatching { put(user, b64(encrypterFor(pub).encrypt(key, ctx))) }
                }
            }
        }
    }

    /** Null when this phone has no key for the message (sent before this device signed in, or tampered with). */
    fun open(envelope: JsonObject, chatId: String, me: String): ByteArray? = runCatching {
        val wrapped = envelope["keys"]?.jsonObject?.get(me)?.jsonPrimitive?.content ?: return null
        val key = decrypter.decrypt(unb64(wrapped), chatId.toByteArray())
        val iv = unb64(envelope["iv"]!!.jsonPrimitive.content)
        aes(Cipher.DECRYPT_MODE, key, iv, unb64(envelope["ct"]!!.jsonPrimitive.content), chatId)
    }.getOrNull()

    private fun encrypterFor(pub: String): HybridEncrypt = synchronized(encrypters) {
        encrypters.getOrPut(pub) {
            TinkProtoKeysetFormat.parseKeysetWithoutSecret(unb64(pub))
                .getPrimitive(RegistryConfiguration.get(), HybridEncrypt::class.java)
        }
    }

    private companion object {
        const val TEMPLATE = "DHKEM_X25519_HKDF_SHA256_HKDF_SHA256_AES_256_GCM"
        const val KEYSET_NAME = "identity_keyset"
        const val PREF_FILE = "chatone_identity"
        const val MASTER_KEY = "android-keystore://chatone_identity_master"
        val rng = SecureRandom()

        fun aes(mode: Int, key: ByteArray, iv: ByteArray, data: ByteArray, aad: String): ByteArray =
            Cipher.getInstance("AES/GCM/NoPadding").run {
                init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
                updateAAD(aad.toByteArray())
                doFinal(data)
            }

        fun b64(b: ByteArray): String = Base64.encodeToString(b, Base64.NO_WRAP)
        fun unb64(s: String): ByteArray = Base64.decode(s, Base64.NO_WRAP)
    }
}
