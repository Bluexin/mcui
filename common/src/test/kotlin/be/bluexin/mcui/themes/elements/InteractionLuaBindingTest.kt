package be.bluexin.mcui.themes.elements

import be.bluexin.mcui.themes.elements.access.InteractionAccess
import be.bluexin.mcui.themes.miniscript.CBoolean
import be.bluexin.mcui.themes.miniscript.CDouble
import org.junit.jupiter.api.Test
import org.luaj.vm2.LuaValue
import org.luaj.vm2.lib.jse.JsePlatform
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Regression coverage for the luaj-ksp codegen bug where a *nullable* function-typed property
 * (`((Double, Double, Int) -> Boolean)?`) generated invalid Kotlin (a nullable supertype, and a
 * direct call on a nullable function reference without `?.invoke()`). [Interaction]'s handlers were
 * redesigned as non-nullable functions with no-op defaults specifically to avoid that codegen path -
 * this test closes the loop by verifying the resulting [InteractionAccess] binding actually works
 * end-to-end in both directions, not just that it compiles.
 */
class InteractionLuaBindingTest {

    private fun interaction() = Interaction(
        id = "test",
        width = CDouble.ZERO,
        height = CDouble.ZERO,
        active = CBoolean.TRUE,
        focusable = CBoolean.TRUE,
    )

    @Test
    fun `a Lua function assigned to onClick is callable from Kotlin`() {
        val interaction = interaction()
        val globals = JsePlatform.standardGlobals()
        globals["subject"] = InteractionAccess(interaction)

        globals.load(
            """
            subject.onClick = function(x, y, button)
                return x == 1.5 and y == 2.5 and button == 0
            end
            """.trimIndent(),
            "test"
        ).call()

        assertTrue(interaction.onClick(1.5, 2.5, 0), "the Lua-assigned handler should have run and returned true")
    }

    @Test
    fun `a Kotlin function assigned to onClick is callable from Lua`() {
        val interaction = interaction()
        interaction.onClick = { x, y, button -> x == 3.0 && y == 4.0 && button == 1 }

        val globals = JsePlatform.standardGlobals()
        globals["subject"] = InteractionAccess(interaction)

        val result = globals.load(
            "return subject.onClick(3.0, 4.0, 1)",
            "test"
        ).call()

        assertEquals(LuaValue.TRUE, result)
    }

    @Test
    fun `onClick defaults to a no-op returning false`() {
        assertEquals(false, interaction().onClick(0.0, 0.0, 0))
    }
}
