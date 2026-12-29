package com.avambella.localai.security

import java.security.MessageDigest

object Sha256Verifier {
    fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    fun matches(bytes: ByteArray, expectedHex: String): Boolean = sha256(bytes).equals(expectedHex.trim(), ignoreCase = true)
}
