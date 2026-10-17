package be.bluexin.mcui.themes.elements

import be.bluexin.mcui.themes.miniscript.CBoolean
import be.bluexin.mcui.themes.miniscript.CInt
import be.bluexin.mcui.themes.miniscript.CString
import be.bluexin.mcui.themes.miniscript.LibHelper
import be.bluexin.mcui.themes.miniscript.serialization.JelType
import be.bluexin.mcui.themes.serde.legacyformat.xml.NamedExpressionIntermediate
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Regression coverage for [Fragment.resolveVariables], the helper extracted so the XML-driven
 * (`<fragmentReference>`) and script-driven (`theme.loadFragment(...)`) paths share one
 * "fill from declared defaults, error on anything still missing" implementation.
 */
class FragmentVariablesTest {

    private fun fragment(expect: Map<String, NamedExpressionIntermediate>) = Fragment(
        group = Group(
            renderState = RenderState(CBoolean.TRUE, "template"),
            transform = Transform.ZERO,
            children = mutableListOf(),
            texture = null,
            interaction = null,
        ),
        expect = expect,
    )

    @Test
    fun `an already-supplied variable of the right type is left untouched`() {
        val frag = fragment(mapOf("text" to NamedExpressionIntermediate(JelType.STRING)))
        val supplied = CString { "explicit" }
        val variables = mutableMapOf<String, be.bluexin.mcui.themes.miniscript.CValue<*>>("text" to supplied)

        val resolved = frag.resolveVariables(variables, LibHelper())

        assertEquals(supplied, resolved["text"])
    }

    @Test
    fun `a missing variable with a declared default gets filled in`() {
        val frag = fragment(
            mapOf("count" to NamedExpressionIntermediate(JelType.INT, expression = "42"))
        )

        val resolved = frag.resolveVariables(mutableMapOf(), LibHelper())

        assertTrue(resolved["count"] is CInt)
        assertEquals(JelType.INT, resolved["count"]?.type)
    }

    @Test
    fun `a missing variable with no default throws`() {
        val frag = fragment(
            mapOf("required" to NamedExpressionIntermediate(JelType.STRING, expression = ""))
        )

        val e = assertFailsWith<IllegalStateException> {
            frag.resolveVariables(mutableMapOf(), LibHelper())
        }
        assertTrue(e.message!!.contains("required"))
    }

    @Test
    fun `a variable supplied with the wrong type is treated as missing and re-resolved`() {
        val frag = fragment(
            mapOf("flag" to NamedExpressionIntermediate(JelType.BOOLEAN, expression = "true"))
        )
        // Supplied as the wrong CValue type (an Int where a Boolean is expected)
        val variables = mutableMapOf<String, be.bluexin.mcui.themes.miniscript.CValue<*>>("flag" to CInt.ZERO)

        val resolved = frag.resolveVariables(variables, LibHelper())

        assertTrue(resolved["flag"] is CBoolean)
    }
}
