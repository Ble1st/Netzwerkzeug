package de.ble1st.netzwerkzeug.tools.crypto

import java.security.SecureRandom
import kotlin.random.asKotlinRandom

data class PasswordOptions(
    val length: Int = 16,
    val uppercase: Boolean = true,
    val lowercase: Boolean = true,
    val digits: Boolean = true,
    val symbols: Boolean = true,
)

/** Generates passwords from [SecureRandom] (same source [de.ble1st.netzwerkzeug.tools.net.TlsInspector]
 * uses for its trust-all context) — never a plain [kotlin.random.Random]. */
class PasswordGenerator {

    private val secureRandom = SecureRandom()

    /** Draws one guaranteed character from every selected set first, then fills the rest of
     * [PasswordOptions.length] from the combined pool, then shuffles — a naive "pick from the
     * union each time" can produce a long password that happens to contain zero digits even
     * though digits were requested. Falls back to lowercase if nothing at all is selected, since
     * an empty character pool can't produce anything. */
    fun generate(options: PasswordOptions): String {
        val pools = buildList {
            if (options.uppercase) add(UPPERCASE)
            if (options.lowercase) add(LOWERCASE)
            if (options.digits) add(DIGITS)
            if (options.symbols) add(SYMBOLS)
        }.ifEmpty { listOf(LOWERCASE) }

        val length = options.length.coerceAtLeast(pools.size)
        val required = pools.map { pool -> pool[secureRandom.nextInt(pool.length)] }
        val combinedPool = pools.joinToString("")
        val fillerCount = length - required.size
        val filler = (0 until fillerCount).map { combinedPool[secureRandom.nextInt(combinedPool.length)] }
        return (required + filler).shuffled(secureRandom.asKotlinRandom()).joinToString("")
    }

    private companion object {
        const val UPPERCASE = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        const val LOWERCASE = "abcdefghijklmnopqrstuvwxyz"
        const val DIGITS = "0123456789"
        const val SYMBOLS = "!@#\$%^&*()-_=+[]{};:,.<>?/"
    }
}
