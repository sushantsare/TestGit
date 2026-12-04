package com.sushant.videoplayer.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Encrypts small secrets (shared-folder passwords) with an AES key that never leaves Android Keystore. */
object Vault {
    private const val ALIAS = "vp_vault"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return gen.generateKey()
    }

    fun encrypt(plain: String): String {
        if (plain.isEmpty()) return ""
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, key())
        val out = c.iv + c.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(out, Base64.NO_WRAP)
    }

    fun decrypt(enc: String): String = runCatching {
        if (enc.isEmpty()) return ""
        val all = Base64.decode(enc, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, all, 0, 12))
        String(c.doFinal(all, 12, all.size - 12), Charsets.UTF_8)
    }.getOrDefault("")
}

/** The Private folder PIN: only a salted PBKDF2 hash is stored, in the device-only DataStore (excluded from backups).
 *  Kept in memory after the first read so the keypad never waits on disk. */
class PinStore(private val context: Context, private val scope: CoroutineScope) {
    private val kHash = stringPreferencesKey("pinHash")
    private val kSalt = stringPreferencesKey("pinSalt")
    private val kBio = booleanPreferencesKey("pinBio")
    private val cache = MutableStateFlow(emptyPreferences())

    init {
        scope.launch(Dispatchers.IO) {
            cache.value = context.deviceStateStore.data.catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }.first()
        }
    }

    private fun write(block: (MutablePreferences) -> Unit) {
        cache.value = cache.value.toMutablePreferences().apply(block)
        scope.launch(Dispatchers.IO) { context.deviceStateStore.edit(block) }
    }

    val hasPin get() = cache.value[kHash] != null
    var biometric: Boolean
        get() = cache.value[kBio] ?: true
        set(v) = write { it[kBio] = v }

    fun setPin(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val h = hash(pin, salt)
        write { it[kSalt] = Base64.encodeToString(salt, Base64.NO_WRAP); it[kHash] = h }
    }

    fun check(pin: String): Boolean {
        val salt = Base64.decode(cache.value[kSalt] ?: return false, Base64.NO_WRAP)
        val want = cache.value[kHash] ?: return false
        return MessageDigest.isEqual(hash(pin, salt).toByteArray(), want.toByteArray())
    }

    fun clear() = write { it.remove(kHash); it.remove(kSalt) }

    private fun hash(pin: String, salt: ByteArray): String {
        val f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
        val k = f.generateSecret(PBEKeySpec(pin.toCharArray(), salt, 20_000, 256)).encoded
        return Base64.encodeToString(k, Base64.NO_WRAP)
    }
}
