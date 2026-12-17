package com.example.draevx.core.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware/AndroidKeyStore-backed AES-256-GCM vault for securing sensitive OAuth tokens.
 * Never logs or exposes plaintext keys.
 */
class KeyStoreTokenVault(private val context: Context) {

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "draevx_neural_core_token_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val PREF_NAME = "draevx_secure_vault"
    }

    private val prefs by lazy {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    fun isKeyStoreAvailable(): Boolean = runCatching {
        getOrCreateKey() != null
    }.getOrDefault(false)

    private fun getOrCreateKey(): SecretKey? {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    fun storeSecret(key: String, plaintext: String): Boolean = runCatching {
        val secretKey = getOrCreateKey() ?: return false
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
        val encoded = Base64.encodeToString(combined, Base64.NO_WRAP)
        prefs.edit().putString(sanitizeKey(key), encoded).apply()
        true
    }.getOrDefault(false)

    fun readSecret(key: String): String? = runCatching {
        val encoded = prefs.getString(sanitizeKey(key), null) ?: return null
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        if (combined.size <= 12) return null
        val iv = combined.copyOfRange(0, 12)
        val ciphertext = combined.copyOfRange(12, combined.size)
        val secretKey = getOrCreateKey() ?: return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }.getOrNull()

    fun deleteSecret(key: String) {
        prefs.edit().remove(sanitizeKey(key)).apply()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    private fun sanitizeKey(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9._-]"), "_")
}

/**
 * Prevents path traversal (Zip Slip) during archive extraction and file resolution.
 */
object SafeArchiveExtractor {

    fun resolveConfinedFile(baseDir: File, relativePath: String): File {
        val baseCanonical = baseDir.canonicalFile
        val normalized = relativePath.replace('\\', '/').trimStart('/')
        val candidate = File(baseCanonical, normalized).canonicalFile
        val basePrefix = baseCanonical.path + File.separator
        require(candidate.path == baseCanonical.path || candidate.path.startsWith(basePrefix)) {
            "Blocked path traversal attempt outside confined directory: $relativePath"
        }
        return candidate
    }

    fun extractZipSafely(
        zipFile: File,
        destinationDir: File,
        maxTotalBytes: Long = 512L * 1024L * 1024L
    ): Result<List<File>> = runCatching {
        if (!destinationDir.exists()) destinationDir.mkdirs()
        val extracted = mutableListOf<File>()
        var totalExtractedBytes = 0L

        java.util.zip.ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
            var entry = zis.nextEntry
            val buffer = ByteArray(8192)
            while (entry != null) {
                val outFile = resolveConfinedFile(destinationDir, entry.name)
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    outFile.outputStream().buffered().use { out ->
                        var read: Int
                        while (zis.read(buffer).also { read = it } != -1) {
                            totalExtractedBytes += read
                            if (totalExtractedBytes > maxTotalBytes) {
                                error("Archive exceeded safe extraction limit ($maxTotalBytes bytes)")
                            }
                            out.write(buffer, 0, read)
                        }
                    }
                    extracted.add(outFile)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        extracted
    }
}

/**
 * Cryptographic hash verification for Minecraft JARs, libraries, mods, and assets.
 */
object IntegrityVerifier {

    fun computeHash(file: File, algorithm: String = "SHA-1"): String {
        val digest = java.security.MessageDigest.getInstance(algorithm)
        file.inputStream().buffered().use { input ->
            val buf = ByteArray(8192)
            var n: Int
            while (input.read(buf).also { n = it } != -1) {
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun verifyFile(file: File, expectedHash: String?, algorithm: String = "SHA-1"): Boolean {
        if (!file.exists() || !file.isFile) return false
        if (expectedHash.isNullOrBlank()) return file.length() > 0L
        return computeHash(file, algorithm).equals(expectedHash.trim(), ignoreCase = true)
    }
}
