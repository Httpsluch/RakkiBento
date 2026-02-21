package com.rakkibento.pos.utils

import android.util.Log
import org.mindrot.jbcrypt.BCrypt

object PasswordHasher {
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
}
