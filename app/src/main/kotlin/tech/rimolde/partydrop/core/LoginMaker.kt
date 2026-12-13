package tech.rimolde.partydrop.core

import java.security.SecureRandom
import java.util.Random

/** The server's one login, in the same shape the partydrop scripts use. */
data class Login(val user: String, val password: String) {
    /** How it's saved for "Reuse the last login": user, a space, password. */
    fun toLine(): String = "$user $password"

    companion object {
        private val USER = Regex("admin_[a-z0-9]{6}")
        private val PASSWORD = Regex("[A-Za-z0-9]{20}")

        /** A saved login, or null when the line isn't one this app wrote. */
        fun parse(line: String): Login? {
            val parts = line.trim().split(' ')
            if (parts.size != 2) return null
            val (user, password) = parts
            if (!USER.matches(user) || !PASSWORD.matches(password)) return null
            return Login(user, password)
        }
    }
}

object LoginMaker {
    private const val LOWER = "abcdefghijklmnopqrstuvwxyz0123456789"
    private const val MIXED = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"

    /** admin_ plus 6 lowercase letters or digits, and a 20-character password. */
    fun make(random: Random = SecureRandom()): Login {
        fun pick(chars: String, n: Int) = buildString { repeat(n) { append(chars[random.nextInt(chars.length)]) } }
        return Login("admin_" + pick(LOWER, 6), pick(MIXED, 20))
    }
}
