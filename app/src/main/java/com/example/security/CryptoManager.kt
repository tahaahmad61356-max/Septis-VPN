package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@OptIn(ExperimentalEncodingApi::class)
object CryptoManager {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val MASTER_KEY_ALIAS = "SeptisMasterAesGcmKey_v1"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_IV_LENGTH = 12
    private const val GCM_TAG_BITS = 128
    private const val PBKDF2_ITERATIONS = 120_000
    private const val PBKDF2_KEY_BITS = 256

    private val secureRandom = SecureRandom()

    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(MASTER_KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            MASTER_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    fun encryptString(plainText: String): String {
        val bytes = encryptBytes(plainText.toByteArray(Charsets.UTF_8))
        return Base64.encode(bytes)
    }

    fun decryptString(encodedCipher: String): String {
        val raw = Base64.decode(encodedCipher)
        return String(decryptBytes(raw), Charsets.UTF_8)
    }

    fun encryptBytes(plainBytes: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        val iv = cipher.iv
        val cipherText = cipher.doFinal(plainBytes)
        return ByteBuffer.allocate(4 + iv.size + cipherText.size)
            .putInt(iv.size)
            .put(iv)
            .put(cipherText)
            .array()
    }

    fun decryptBytes(payload: ByteArray): ByteArray {
        val buffer = ByteBuffer.wrap(payload)
        val ivSize = buffer.int
        require(ivSize in 12..16) { "Invalid encrypted payload header" }
        val iv = ByteArray(ivSize)
        buffer.get(iv)
        val cipherText = ByteArray(buffer.remaining())
        buffer.get(cipherText)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(cipherText)
    }

    fun encryptStream(input: InputStream, output: OutputStream) {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        val iv = cipher.iv
        output.write(byteArrayOf(iv.size.toByte()))
        output.write(iv)
        CipherOutputStream(output, cipher).use { cos ->
            input.copyTo(cos, bufferSize = 16 * 1024)
        }
    }

    fun decryptStream(input: InputStream, output: OutputStream) {
        val ivLen = input.read()
        require(ivLen in 12..16) { "Corrupted encrypted media stream" }
        val iv = ByteArray(ivLen)
        var readTotal = 0
        while (readTotal < ivLen) {
            val r = input.read(iv, readTotal, ivLen - readTotal)
            if (r < 0) throw IllegalStateException("Unexpected EOF reading IV")
            readTotal += r
        }
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        CipherInputStream(input, cipher).use { cis ->
            cis.copyTo(output, bufferSize = 16 * 1024)
        }
    }

    fun decryptFileToBytes(file: File): ByteArray {
        file.inputStream().buffered().use { input ->
            val ivLen = input.read()
            require(ivLen in 12..16) { "Corrupted encrypted file" }
            val iv = ByteArray(ivLen)
            var offset = 0
            while (offset < ivLen) {
                val n = input.read(iv, offset, ivLen - offset)
                if (n < 0) throw IllegalStateException("Unexpected EOF")
                offset += n
            }
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            return CipherInputStream(input, cipher).use { it.readBytes() }
        }
    }

    fun hashSecret(secret: String, existingSaltBase64: String? = null): Pair<String, String> {
        val salt = if (existingSaltBase64 != null) {
            Base64.decode(existingSaltBase64)
        } else {
            ByteArray(16).also { secureRandom.nextBytes(it) }
        }
        val spec = PBEKeySpec(secret.toCharArray(), salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val derived = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return Base64.encode(derived) to Base64.encode(salt)
    }

    fun verifySecret(candidate: String, storedHashBase64: String, storedSaltBase64: String): Boolean {
        if (storedHashBase64.isEmpty() || storedSaltBase64.isEmpty()) return false
        val (candidateHash, _) = hashSecret(candidate, storedSaltBase64)
        val a = Base64.decode(candidateHash)
        val b = Base64.decode(storedHashBase64)
        return MessageDigest.isEqual(a, b)
    }

    fun encryptWithPassphrase(plainBytes: ByteArray, passphrase: String): ByteArray {
        val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
        val keyBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        val key = SecretKeySpec(keyBytes, "AES")
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plainBytes)
        return ByteBuffer.allocate(4 + salt.size + 4 + iv.size + encrypted.size)
            .putInt(salt.size)
            .put(salt)
            .putInt(iv.size)
            .put(iv)
            .put(encrypted)
            .array()
    }

    fun decryptWithPassphrase(payload: ByteArray, passphrase: String): ByteArray {
        val buffer = ByteBuffer.wrap(payload)
        val saltSize = buffer.int
        require(saltSize in 8..64) { "Invalid backup salt header" }
        val salt = ByteArray(saltSize)
        buffer.get(salt)
        val ivSize = buffer.int
        require(ivSize in 12..16) { "Invalid backup IV header" }
        val iv = ByteArray(ivSize)
        buffer.get(iv)
        val encrypted = ByteArray(buffer.remaining())
        buffer.get(encrypted)

        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
        val keyBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        val key = SecretKeySpec(keyBytes, "AES")
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(encrypted)
    }

    fun secureDelete(file: File) {
        if (!file.exists()) return
        runCatching {
            val length = file.length()
            if (length > 0 && file.isFile) {
                RandomAccessFile(file, "rw").use { raf ->
                    val zeros = ByteArray(minOf(length, 8192L).toInt())
                    var written = 0L
                    raf.seek(0)
                    while (written < length) {
                        val toWrite = minOf(zeros.size.toLong(), length - written).toInt()
                        raf.write(zeros, 0, toWrite)
                        written += toWrite
                    }
                    raf.fd.sync()
                }
            }
        }
        file.delete()
    }
}
