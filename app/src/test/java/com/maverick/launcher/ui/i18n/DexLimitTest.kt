package com.maverick.launcher.ui.i18n

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A DEX method may take at most 255 argument registers (long/double = 2, `this` = 1). Data classes with very many
 * fields (Strings) hit it in the synthetic default constructor / copy$default and the app dies at start with
 * VerifyError. Keep a small margin; move groups of fields into their own class (like [UpdateStrings]) when this fails.
 */
class DexLimitTest {
    private fun registers(m: java.lang.reflect.Executable): Int =
        m.parameterTypes.map { if (it == Long::class.javaPrimitiveType || it == Double::class.javaPrimitiveType) 2 else 1 }.sum() +
            (if (java.lang.reflect.Modifier.isStatic(m.modifiers)) 0 else 1)

    @Test
    fun stringsFitInDex() {
        val all = Strings::class.java.declaredConstructors.toList() + Strings::class.java.declaredMethods.toList()
        val worst = all.maxOf { registers(it) }
        assertTrue("Strings needs $worst argument registers (max 255, keep ≤ 250)", worst <= 250)
    }
}
