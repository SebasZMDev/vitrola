package com.sebas.musicplayer.sync

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Excluidas de los respaldos del sistema en res/xml. */
private const val PREFS = "sync"
private const val TOKEN = "token"
private const val KEY_ALIAS = "zm-sync-token"
private const val KEYSTORE = "AndroidKeyStore"
private const val TRANSFORMATION = "AES/GCM/NoPadding"

internal fun syncPrefs(context: Context): SharedPreferences =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

/** Guarda el token cifrado con una llave AES-GCM que no sale de Android Keystore. */
internal class TokenStore(context: Context) {
    private val prefs = syncPrefs(context)

    /** Sin descifrar: sirve para la pantalla (hilo principal) y deja borrar un token ilegible. */
    fun exists(): Boolean = prefs.contains(TOKEN)

    fun save(token: String) {
        val cipher = try {
            encryptCipher()
        } catch (e: Exception) {
            // Llave dañada: se descarta y se crea otra.
            KeyStore.getInstance(KEYSTORE).apply { load(null) }.deleteEntry(KEY_ALIAS)
            encryptCipher()
        }
        val encrypted = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        prefs.edit().putString(TOKEN, "${encode(cipher.iv)}:${encode(encrypted)}").apply()
    }

    /** null si no hay token o si no se puede descifrar. */
    fun read(): String? = try {
        prefs.getString(TOKEN, null)?.let { stored ->
            val (iv, encrypted) = stored.split(":").map { Base64.getDecoder().decode(it) }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }
    } catch (e: Exception) {
        null
    }

    fun clear() {
        prefs.edit().remove(TOKEN).apply()
    }

    private fun encryptCipher(): Cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }

    private fun encode(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

    private fun key(): SecretKey {
        val keystore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keystore.getKey(KEY_ALIAS, null) as SecretKey?)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).run {
            init(spec)
            generateKey()
        }
    }
}
