package com.rakkibento.pos.utils

import android.util.Base64
import android.util.Log
import org.mindrot.jbcrypt.BCrypt
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import org.bouncycastle.util.encoders.Hex

data class FirebaseHashConfig(
    val base64SignerKey: String,
    val base64SaltSeparator: String,
    val rounds: Int,     // "rounds" field  — typically 8
    val memCost: Int     // "mem_cost" field — typically 14
)

object PasswordHasher {

    private val FIREBASE_HASH_CONFIG = FirebaseHashConfig(
        base64SignerKey     = "2qk7aB/Zi+8Dt5zfnh3RHltn+37LPj99TxzN97Ruyovou/Q2d+28umKl7fhOEtDnD0O+BsaDdMX3lLJ6nNek6Q==",
        base64SaltSeparator = "Bw==",
        rounds              = 8,
        memCost             = 14
    )

    fun hashPassword(password: String): String {
        return BCrypt.hashpw(password, BCrypt.gensalt())
    }

    fun checkPassword(password: String, hashed: String): Boolean {
        return try {
            val normalizedHash = if (hashed.startsWith("\$2b\$")) {
                hashed.replaceFirst("\$2b\$", "\$2a\$")
            } else hashed

            BCrypt.checkpw(password, normalizedHash)
        } catch (e: Exception) {
            false
        }
    }

    fun checkFirebasePassword(
        password: String,
        base64Hash: String,
        base64Salt: String
    ): Boolean {
        return try {
            val signerKey     = Base64.decode(FIREBASE_HASH_CONFIG.base64SignerKey, Base64.DEFAULT)
            val saltSeparator = Base64.decode(FIREBASE_HASH_CONFIG.base64SaltSeparator, Base64.DEFAULT)
            val salt          = Base64.decode(base64Salt, Base64.DEFAULT)
            val storedHash    = Base64.decode(base64Hash, Base64.DEFAULT)

            val combinedSalt = salt + saltSeparator

            val n = 1 shl FIREBASE_HASH_CONFIG.rounds  // 2^rounds
            val derivedKey = org.bouncycastle.crypto.generators.SCrypt.generate(
                password.toByteArray(Charsets.UTF_8),
                combinedSalt,
                n, FIREBASE_HASH_CONFIG.memCost, 1,
                32
            )

            val cipher = Cipher.getInstance("AES/CTR/NoPadding")
            cipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(signerKey, "AES"),
                IvParameterSpec(derivedKey.copyOfRange(0, 16))
            )
            cipher.doFinal(ByteArray(storedHash.size)).contentEquals(storedHash)
        } catch (e: Exception) {
            Log.e("PasswordHasher", "Firebase scrypt check failed", e)
            false
        }
    }
}
