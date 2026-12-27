package com.urifridland.crossfitter

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.util.Log
import com.urifridland.crossfitter.core.ArboxClient
import com.urifridland.crossfitter.core.CoreJson
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Stores the Arbox session, encrypted with a key that never leaves this phone. The password itself is never kept. */
class TokenStore(context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "arbox"))

    var tokens: ArboxClient.Tokens? = load()
        private set

    fun store(tokens: ArboxClient.Tokens) {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val encrypted = cipher.doFinal(CoreJson.encodeToString(ArboxClient.Tokens.serializer(), tokens).toByteArray())
        file.writeBytes(cipher.iv + encrypted)
        this.tokens = tokens
    }

    fun clear() {
        file.delete()
        tokens = null
    }

    private fun load(): ArboxClient.Tokens? {
        if (!file.baseFile.exists()) return null
        return try {
            val data = file.readFully()
            val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, data, 0, IV_SIZE)) }
            CoreJson.decodeFromString(ArboxClient.Tokens.serializer(), cipher.doFinal(data, IV_SIZE, data.size - IV_SIZE).decodeToString())
        } catch (e: Exception) {
            Log.e(TAG, "Reading the Arbox session from ${file.baseFile} failed, so the user has to sign in again", e)
            null
        }
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).apply { init(spec) }.generateKey()
    }

    private companion object {
        const val TAG = "TokenStore"
        const val PROVIDER = "AndroidKeyStore"
        const val ALIAS = "arbox"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
    }
}

fun AtomicFile.writeBytes(data: ByteArray) {
    val stream = startWrite()
    try {
        stream.write(data)
        finishWrite(stream)
    } catch (e: java.io.IOException) {
        failWrite(stream)
        throw e
    }
}
