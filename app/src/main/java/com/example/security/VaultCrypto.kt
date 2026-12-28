package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore AES-256-GCM encryption for private gallery media
 * and salted SHA-256 hashing for the Gallery / Diary PIN lock.
 */
object VaultCrypto {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "aree_private_vault_key_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val IV_LENGTH = 12
    private const val VAULT_DIR_NAME = "private_vault"
    private const val MUSIC_DIR_NAME = "private_music"
    private const val VOICE_DIR_NAME = "private_voice"

    fun vaultDir(context: Context): File = File(context.filesDir, VAULT_DIR_NAME).apply {
        if (!exists()) mkdirs()
        File(this, ".nomedia").apply { if (!exists()) createNewFile() }
    }

    fun musicDir(context: Context): File = File(context.filesDir, MUSIC_DIR_NAME).apply {
        if (!exists()) mkdirs()
        File(this, ".nomedia").apply { if (!exists()) createNewFile() }
    }

    fun voiceDir(context: Context): File = File(context.filesDir, VOICE_DIR_NAME).apply {
        if (!exists()) mkdirs()
        File(this, ".nomedia").apply { if (!exists()) createNewFile() }
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        gen.init(spec)
        return gen.generateKey()
    }

    fun encryptToFile(bytes: ByteArray, destFile: File) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(bytes)
        destFile.outputStream().use { out ->
            out.write(iv.size)
            out.write(iv)
            out.write(ciphertext)
        }
    }

    fun encryptStreamToFile(input: InputStream, destFile: File) {
        val data = input.readBytes()
        encryptToFile(data, destFile)
    }

    fun decryptFileToBytes(encFile: File): ByteArray? {
        if (!encFile.exists()) return null
        return try {
            val all = encFile.readBytes()
            if (all.size <= IV_LENGTH + 1) return null
            val ivLen = all[0].toInt() and 0xFF
            if (ivLen != IV_LENGTH || all.size <= 1 + ivLen) return null
            val iv = all.copyOfRange(1, 1 + ivLen)
            val cipherBytes = all.copyOfRange(1 + ivLen, all.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(cipherBytes)
        } catch (_: Exception) {
            null
        }
    }

    fun decryptFileToTempCache(context: Context, encFile: File, suffix: String): File? {
        val bytes = decryptFileToBytes(encFile) ?: return null
        val cacheDir = File(context.cacheDir, "vault_preview").apply { if (!exists()) mkdirs() }
        val tmp = File(cacheDir, "${encFile.nameWithoutExtension}$suffix")
        tmp.outputStream().use { out: OutputStream -> out.write(bytes) }
        return tmp
    }

    fun clearPreviewCache(context: Context) {
        val cacheDir = File(context.cacheDir, "vault_preview")
        if (cacheDir.exists()) cacheDir.deleteRecursively()
    }

    fun generateSalt(): String {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        return Base64.encodeToString(salt, Base64.NO_WRAP)
    }

    fun hashPin(pin: String, saltBase64: String): String {
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        val digest = md.digest(pin.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(digest, Base64.NO_WRAP)
    }

    fun verifyPin(pin: String, saltBase64: String, expectedHash: String): Boolean {
        if (saltBase64.isBlank() || expectedHash.isBlank()) return false
        val actual = hashPin(pin, saltBase64)
        return MessageDigest.isEqual(
            actual.toByteArray(Charsets.UTF_8),
            expectedHash.toByteArray(Charsets.UTF_8)
        )
    }

    fun sha256Hex(content: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(content.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun folderSizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
