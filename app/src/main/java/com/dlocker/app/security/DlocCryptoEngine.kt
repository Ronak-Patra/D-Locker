package com.dlocker.app.security

import android.graphics.Bitmap
import android.graphics.Color
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.google.crypto.tink.StreamingAead
import com.google.crypto.tink.subtle.AesGcmHkdfStreaming
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

/**
 * Google Tink Streaming AEAD (`AES256_GCM_HKDF_1MB`) encryption engine for D Locker `.dloc` files.
 *
 * File binary layout:
 * - Bytes 0..5:   Magic header `"DLOC01"` (6 bytes)
 * - Bytes 6..N:   Tink AesGcmHkdfStreaming ciphertext stream (1 MB segments, HMAC-SHA256 HKDF, 32-byte key)
 *
 * Associated Data (AAD) binds the ciphertext to the vault format header so tampering or truncation
 * is detected immediately by AES-GCM authentication tags.
 */
class DlocCryptoEngine {

    companion object {
        private val MAGIC_HEADER = "DLOC01".toByteArray(StandardCharsets.US_ASCII)
        private val DEFAULT_AAD = "DLOCKER_STREAM_AEAD_V1".toByteArray(StandardCharsets.UTF_8)
        private const val KEY_SIZE_BYTES = 32 // AES-256
        private const val SEGMENT_SIZE_BYTES = 1024 * 1024 // 1 MB chunked streaming
        private const val PBKDF2_ITERATIONS = 150_000
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEYSTORE_WRAP_ALIAS = "dlocker_master_vault_wrap_v1"
        private const val QR_PREFIX = "dlocker-key://v1/"
    }

    @Volatile
    private var activeMasterKeyBytes: ByteArray? = null

    @Volatile
    private var activeStreamingAead: StreamingAead? = null

    fun isUnlocked(): Boolean = activeStreamingAead != null

    /**
     * Locks the in-memory Master Vault Key by zeroing the byte array.
     */
    fun lockInMemoryKey() {
        activeMasterKeyBytes?.fill(0)
        activeMasterKeyBytes = null
        activeStreamingAead = null
    }

    /**
     * Generates a fresh 256-bit random Master Vault Key.
     */
    fun generateRandomMasterKey(): ByteArray {
        val key = ByteArray(KEY_SIZE_BYTES)
        SecureRandom().nextBytes(key)
        return key
    }

    /**
     * Derives a deterministic 256-bit Master Vault Key from a user Master Passphrase + salt
     * (used for cross-device passphrase unlock).
     */
    fun deriveMasterKeyFromPassphrase(passphrase: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(passphrase, salt, PBKDF2_ITERATIONS, KEY_SIZE_BYTES * 8)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun generateSalt(length: Int = 16): ByteArray {
        val salt = ByteArray(length)
        SecureRandom().nextBytes(salt)
        return salt
    }

    /**
     * Activates the Master Vault Key in memory using Tink's AES256_GCM_HKDF_1MB StreamingAead.
     */
    fun activateMasterKey(keyBytes: ByteArray) {
        require(keyBytes.size == KEY_SIZE_BYTES) {
            "Master Vault Key must be exactly $KEY_SIZE_BYTES bytes (AES-256)"
        }
        val copy = keyBytes.copyOf()
        activeMasterKeyBytes?.fill(0)
        activeMasterKeyBytes = copy
        activeStreamingAead = AesGcmHkdfStreaming(
            copy,
            "HmacSha256",
            KEY_SIZE_BYTES,
            SEGMENT_SIZE_BYTES,
            0
        )
    }

    /**
     * Encrypts an input stream into a `.dloc` output stream using memory-safe 1 MB chunked streaming.
     * Returns the MD5 checksum of the encrypted `.dloc` output for Drive/SAF integrity verification.
     */
    fun encryptStream(
        plaintextInput: InputStream,
        dlocOutput: OutputStream,
        associatedData: ByteArray = DEFAULT_AAD
    ): EncryptionResult {
        val aead = requireNotNull(activeStreamingAead) { "Vault is locked: Master Vault Key not loaded." }
        val md5 = MessageDigest.getInstance("MD5")
        val countingDigestStream = object : OutputStream() {
            var totalBytes: Long = 0
            override fun write(b: Int) {
                dlocOutput.write(b)
                md5.update(b.toByte())
                totalBytes++
            }
            override fun write(b: ByteArray, off: Int, len: Int) {
                dlocOutput.write(b, off, len)
                md5.update(b, off, len)
                totalBytes += len
            }
            override fun flush() = dlocOutput.flush()
        }

        countingDigestStream.write(MAGIC_HEADER)
        aead.newEncryptingStream(countingDigestStream, associatedData).use { encOut ->
            val buffer = ByteArray(64 * 1024)
            var read: Int
            while (plaintextInput.read(buffer).also { read = it } != -1) {
                encOut.write(buffer, 0, read)
            }
            encOut.flush()
        }
        countingDigestStream.flush()

        return EncryptionResult(
            encryptedSizeBytes = countingDigestStream.totalBytes,
            encryptedMd5Hex = md5.digest().toHexString()
        )
    }

    /**
     * Decrypts a `.dloc` stream directly into the provided output stream (e.g., in-memory buffer
     * for in-app viewing or on-the-fly export). Verifies the DLOC01 header and AEAD auth tags.
     */
    fun decryptStream(
        dlocInput: InputStream,
        plaintextOutput: OutputStream,
        associatedData: ByteArray = DEFAULT_AAD
    ) {
        val aead = requireNotNull(activeStreamingAead) { "Vault is locked: Master Vault Key not loaded." }
        val header = ByteArray(MAGIC_HEADER.size)
        val headerRead = readFully(dlocInput, header)
        if (headerRead != MAGIC_HEADER.size || !header.contentEquals(MAGIC_HEADER)) {
            throw SecurityException("Invalid .dloc container header or corrupted file.")
        }

        aead.newDecryptingStream(dlocInput, associatedData).use { decIn ->
            val buffer = ByteArray(64 * 1024)
            var read: Int
            while (decIn.read(buffer).also { read = it } != -1) {
                plaintextOutput.write(buffer, 0, read)
            }
            plaintextOutput.flush()
        }
    }

    /**
     * Convenience helper for encrypting byte arrays (e.g., `.folder_meta.json.dloc`, `.dlocker_index.json.dloc`).
     */
    fun encryptBytes(plaintext: ByteArray, associatedData: ByteArray = DEFAULT_AAD): ByteArray {
        val out = ByteArrayOutputStream()
        encryptStream(ByteArrayInputStream(plaintext), out, associatedData)
        return out.toByteArray()
    }

    /**
     * Convenience helper for strictly in-memory decryption (used by in-app document viewers
     * so plaintext never touches shared storage).
     */
    fun decryptBytes(dlocCiphertext: ByteArray, associatedData: ByteArray = DEFAULT_AAD): ByteArray {
        val out = ByteArrayOutputStream()
        decryptStream(ByteArrayInputStream(dlocCiphertext), out, associatedData)
        return out.toByteArray()
    }

    /**
     * Checks whether the leading bytes match the `.dloc` magic header (`DLOC01`).
     */
    fun hasDlocMagicHeader(bytes: ByteArray): Boolean {
        if (bytes.size < MAGIC_HEADER.size) return false
        for (i in MAGIC_HEADER.indices) {
            if (bytes[i] != MAGIC_HEADER[i]) return false
        }
        return true
    }

    /**
     * Computes MD5 hex checksum of any InputStream without loading the entire file into RAM.
     */
    fun computeMd5(input: InputStream): String {
        val md5 = MessageDigest.getInstance("MD5")
        val buffer = ByteArray(64 * 1024)
        var read: Int
        while (input.read(buffer).also { read = it } != -1) {
            md5.update(buffer, 0, read)
        }
        return md5.digest().toHexString()
    }

    // =========================================================================
    // Android Keystore Hardware-Backed Wrapping for Master Vault Key
    // =========================================================================

    fun wrapMasterKeyWithKeystore(rawMasterKey: ByteArray): String {
        val secretKey = getOrCreateKeystoreWrappingKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(rawMasterKey)
        val combined = ByteArray(1 + iv.size + ciphertext.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(ciphertext, 0, combined, 1 + iv.size, ciphertext.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    fun unwrapMasterKeyFromKeystore(wrappedBase64: String): ByteArray {
        val combined = Base64.decode(wrappedBase64, Base64.NO_WRAP)
        val ivLen = combined[0].toInt() and 0xFF
        val iv = combined.copyOfRange(1, 1 + ivLen)
        val ciphertext = combined.copyOfRange(1 + ivLen, combined.size)
        val secretKey = getOrCreateKeystoreWrappingKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext)
    }

    private fun getOrCreateKeystoreWrappingKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getKey(KEYSTORE_WRAP_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_WRAP_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    // =========================================================================
    // Multi-Device Vault Key QR Code Transfer
    // =========================================================================

    fun exportQrTransferPayload(): String {
        val key = requireNotNull(activeMasterKeyBytes) { "Vault must be unlocked to export QR key." }
        return QR_PREFIX + Base64.encodeToString(key, Base64.URL_SAFE or Base64.NO_WRAP)
    }

    fun parseQrTransferPayload(payload: String): ByteArray {
        require(payload.startsWith(QR_PREFIX)) { "Invalid D Locker Vault Key QR payload." }
        val encoded = payload.removePrefix(QR_PREFIX)
        val key = Base64.decode(encoded, Base64.URL_SAFE or Base64.NO_WRAP)
        require(key.size == KEY_SIZE_BYTES) { "Invalid Vault Key length." }
        return key
    }

    fun generateVaultKeyQrBitmap(sizePx: Int = 512): Bitmap {
        val payload = exportQrTransferPayload()
        val hints = mapOf(EncodeHintType.MARGIN to 2)
        val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        for (y in 0 until sizePx) {
            for (x in 0 until sizePx) {
                bmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
            }
        }
        return bmp
    }

    fun getKeyFingerprint(): String {
        val key = activeMasterKeyBytes ?: return "LOCKED"
        val digest = MessageDigest.getInstance("SHA-256").digest(key)
        return digest.take(8).joinToString(":") { "%02X".format(it) }
    }

    private fun readFully(input: InputStream, dest: ByteArray): Int {
        var offset = 0
        while (offset < dest.size) {
            val read = input.read(dest, offset, dest.size - offset)
            if (read == -1) break
            offset += read
        }
        return offset
    }

    private fun ByteArray.toHexString(): String = joinToString("") { "%02x".format(it) }

    data class EncryptionResult(
        val encryptedSizeBytes: Long,
        val encryptedMd5Hex: String
    )
}
