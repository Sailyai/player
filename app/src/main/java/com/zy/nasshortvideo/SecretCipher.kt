package com.zy.nasshortvideo

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * 敏感字符串加解密：AndroidKeyStore 中的不可导出 AES-256 密钥 + AES/GCM/NoPadding。
 *
 * 目的：SMB 密码不再以明文落在 SharedPreferences。
 * 密钥由系统 TEE/StrongBox 保管、不进入应用进程内存之外的存储，
 * 即使 SharedPreferences 文件被备份导出，也无法还原出密码。
 *
 * 密文格式："enc:v1:" + Base64( iv(12B) || ciphertext+tag )。
 * 不带该前缀的值视为旧版本遗留明文（向后兼容），下一次保存时自动升级为密文。
 */
object SecretCipher {

    private const val TAG = "SecretCipher"
    private const val KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "zy.nasshortvideo.secret.v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_LEN = 12
    private const val TAG_BITS = 128
    private const val PREFIX = "enc:v1:"

    @Volatile
    private var cachedKey: SecretKey? = null

    @Synchronized
    private fun key(): SecretKey {
        cachedKey?.let { return it }
        val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        val existing = (ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
        val k = existing ?: KeyGenerator
            .getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
            .apply {
                init(
                    KeyGenParameterSpec.Builder(
                        KEY_ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                    )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .build()
                )
            }
            .generateKey()
        cachedKey = k
        return k
    }

    /**
     * 加密。空串原样返回（避免无意义密文）；
     * 加解密子系统异常时降级为明文，保证配置功能不被一个硬件问题整体阻塞。
     */
    fun encrypt(plain: String): String {
        if (plain.isEmpty()) return plain
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key())
            val payload = cipher.iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            PREFIX + Base64.encodeToString(payload, Base64.NO_WRAP)
        } catch (e: Exception) {
            Log.w(TAG, "encrypt failed, falling back to plaintext", e)
            plain
        }
    }

    /**
     * 解密。语义约定：
     * - 空串 → 返回 ""（无密码是合法状态）
     * - 旧版本明文（无前缀）→ 原样返回，兼容升级前的存量配置
     * - 密文损坏 / 密钥失效（如换机、清除密钥）→ 返回 null，调用方应视为"需重新输入密码"
     */
    fun decryptOrNull(stored: String): String? {
        if (stored.isEmpty()) return ""
        if (!stored.startsWith(PREFIX)) return stored
        return try {
            val payload = Base64.decode(stored.removePrefix(PREFIX), Base64.NO_WRAP)
            if (payload.size <= IV_LEN) return null
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, payload, 0, IV_LEN))
            String(cipher.doFinal(payload, IV_LEN, payload.size - IV_LEN), Charsets.UTF_8)
        } catch (e: Exception) {
            Log.w(TAG, "decrypt failed", e)
            null
        }
    }
}
