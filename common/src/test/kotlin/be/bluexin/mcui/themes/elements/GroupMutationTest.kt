package be.bluexin.mcui.themes.elements

import be.bluexin.mcui.themes.miniscript.CBoolean
import be.bluexin.mcui.themes.miniscript.CDouble
import be.bluexin.mcui.themes.miniscript.CInt
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

/**
 * Regression coverage for [Group.addChild]/[removeChild]/[clearChildren] - the mutation API that
 * replaces the old `loadFragment`/`loadWidget`'s "splice into an existing live parent" capability,
 * now built on direct object binding instead of a serialization round-trip.
 */
class GroupMutationTest {

    private fun renderState(name: String) = RenderState(CBoolean.TRUE, name)

    private fun rectangle(name: String, interactionId: String? = null) = Rectangle(
        renderState = renderState(name),
        transform = Transform.ZERO,
        geometry = Rectangle.Geometry(
            rgba = null,
            width = CDouble.ZERO,
            height = CDouble.ZERO,
            texture = null,
            sourceX = CDouble.ZERO,
            sourceY = CDouble.ZERO,
            sourceWidth = CDouble.ZERO,
            sourceHeight = CDouble.ZERO,
            textureWidth = CInt.ZERO,
            textureHeight = CInt.ZERO,
        ),
        interaction = interactionId?.let {
            Interaction(
                id = it,
                width = CDouble.ZERO,
                height = CDouble.ZERO,
                active = CBoolean.TRUE,
                focusable = CBoolean.TRUE
            )
        },
    )

    private fun emptyGroup(name: String = "root") = Group(
        renderState = renderState(name),
        transform = Transform.ZERO,
        children = mutableListOf(),
        texture = null,
        interaction = null,
    )

    @Test
    fun `addChild appends and is immediately visible through children and findById`() {
        val group = emptyGroup()
        val child = rectangle("card", interactionId = "confirmButton")

        group.addChild(child)

        assertEquals(listOf<Element>(child), group.children)
        assertSame(child, group.findById("confirmButton"))
    }

    @Test
    fun `two dynamically loaded instances of the same template stay independent`() {
        // Mirrors theme.loadFragment(id) called twice for a reusable "Card" : each call already
        // produces an independent object graph (LegacyFormatContext.loadFragment doesn't cache the
        // built Fragment, only the parsed XML), so attaching both to the same parent must not collide.
        val container = emptyGroup("cardsContainer")
        val card1 = rectangle("card", interactionId = "confirmButton")
        val card2 = rectangle("card", interactionId = "confirmButton")

        container.addChild(card1)
        container.addChild(card2)

        assertEquals(2, container.children.size)
        // Root-wide findById is the documented footgun (first wins) ; the two instances are still
        // both genuinely present and independently mutable.
        assertSame(card1, container.findById("confirmButton"))
    }

    @Test
    fun `removeChild removes a specific child and findById reflects it immediately`() {
        val group = emptyGroup()
        val child = rectangle("card", interactionId = "confirmButton")
        group.addChild(child)

        group.removeChild(child)

        assertEquals(emptyList<Element>(), group.children)
        assertNull(group.findById("confirmButton"))
    }

    @Test
    fun `clearChildren empties the group`() {
        val group = emptyGroup()
        group.addChild(rectangle("a", interactionId = "a"))
        group.addChild(rectangle("b", interactionId = "b"))

        group.clearChildren()

        assertEquals(emptyList<Element>(), group.children)
        assertNull(group.findById("a"))
        assertNull(group.findById("b"))
    }

    @Test
    fun `findById is not cached across mutation`() {
        val group = emptyGroup()
        assertNull(group.findById("late"))

        val child = rectangle("late", interactionId = "late")
        group.addChild(child)

        assertNotNull(group.findById("late"))
    }
}
