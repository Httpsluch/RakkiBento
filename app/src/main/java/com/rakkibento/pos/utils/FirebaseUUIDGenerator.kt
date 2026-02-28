package com.rakkibento.pos.utils

import kotlin.random.Random

object FirebaseUUIDGenerator {
    fun generateFirestoreId(): String {
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
        return (1..20)
            .map { chars[Random.nextInt(chars.length)] }
            .joinToString("")
    }
}