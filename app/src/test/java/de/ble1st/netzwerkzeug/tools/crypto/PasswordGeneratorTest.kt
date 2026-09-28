package de.ble1st.netzwerkzeug.tools.crypto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordGeneratorTest {

    private val generator = PasswordGenerator()

    @Test
    fun `generated password has the requested length`() {
        val password = generator.generate(PasswordOptions(length = 24))
        assertEquals(24, password.length)
    }

    @Test
    fun `every requested character class appears at least once`() {
        repeat(20) { // SecureRandom-driven — a single run could luck into a false pass
            val password = generator.generate(
                PasswordOptions(length = 32, uppercase = true, lowercase = true, digits = true, symbols = true),
            )
            assertTrue(password.any { it.isUpperCase() })
            assertTrue(password.any { it.isLowerCase() })
            assertTrue(password.any { it.isDigit() })
            assertTrue(password.any { it in "!@#\$%^&*()-_=+[]{};:,.<>?/" })
        }
    }

    @Test
    fun `only the selected character classes are used`() {
        repeat(20) {
            val password = generator.generate(
                PasswordOptions(length = 16, uppercase = false, lowercase = true, digits = false, symbols = false),
            )
            assertTrue(password.all { it.isLowerCase() })
        }
    }

    @Test
    fun `falls back to lowercase when nothing is selected`() {
        val password = generator.generate(
            PasswordOptions(length = 10, uppercase = false, lowercase = false, digits = false, symbols = false),
        )
        assertEquals(10, password.length)
        assertTrue(password.all { it.isLowerCase() })
    }

    @Test
    fun `a length shorter than the number of selected classes is coerced up`() {
        val password = generator.generate(
            PasswordOptions(length = 1, uppercase = true, lowercase = true, digits = true, symbols = true),
        )
        assertEquals(4, password.length) // one guaranteed char per selected class
    }
}
