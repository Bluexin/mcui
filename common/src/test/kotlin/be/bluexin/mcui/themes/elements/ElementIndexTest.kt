package be.bluexin.mcui.themes.elements

import be.bluexin.mcui.themes.miniscript.CBoolean
import be.bluexin.mcui.themes.miniscript.CDouble
import be.bluexin.mcui.themes.miniscript.CInt
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

class ElementIndexTest {

    private fun renderState(name: String) = RenderState(CBoolean.TRUE, name)

    private fun interaction(id: String) = Interaction(
        id = id,
        width = CDouble.ZERO,
        height = CDouble.ZERO,
        active = CBoolean.TRUE,
        focusable = CBoolean.TRUE,
    )

    private fun rectangle(name: String, interactionId: String?) = Rectangle(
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
        interaction = interactionId?.let(::interaction),
    )

    @Test
    fun `Group findById locates a nested descendant by interaction id`() {
        val target = rectangle("target", interactionId = "confirmButton")
        val group = Group(
            renderState = renderState("root"),
            transform = Transform.ZERO,
            children = mutableListOf(
                rectangle("decoration", interactionId = null),
                Group(
                    renderState = renderState("nested"),
                    transform = Transform.ZERO,
                    children = mutableListOf(target),
                    texture = null,
                    interaction = null,
                ),
            ),
            texture = null,
            interaction = null,
        )

        assertSame(target, group.findById("confirmButton"))
        assertNull(group.findById("missing"))
    }

    @Test
    fun `Hud findById searches across all named parts`() {
        val target = rectangle("target", interactionId = "settingsButton")
        val hud = Hud(
            name = "test_hud",
            parts = mapOf(
                "HOTBAR" to Group(
                    renderState = renderState("hotbar"),
                    transform = Transform.ZERO,
                    children = mutableListOf(),
                    texture = null,
                    interaction = null,
                ),
                "STATUS" to Group(
                    renderState = renderState("status"),
                    transform = Transform.ZERO,
                    children = mutableListOf(target),
                    texture = null,
                    interaction = null,
                ),
            ),
        )

        assertEquals(target, hud.findById("settingsButton"))
    }

    /**
     * A reusable "Card" template (modeled here as two [FragmentReference]s sharing the same internal
     * id "confirmButton") must be addressable per-instance without its internal ids colliding across
     * instances - see [ElementIndex]'s and [Group.findById]'s docs for the scoping rationale.
     */
    private fun card(cardId: String) = FragmentReference(
        renderState = renderState(cardId),
        transform = Transform.ZERO,
        group = Group(
            renderState = renderState("${cardId}_content"),
            transform = Transform.ZERO,
            children = mutableListOf(rectangle("confirmButton", interactionId = "confirmButton")),
            texture = null,
            interaction = null,
        ),
        variables = mutableMapOf(),
        interaction = interaction(cardId),
    )

    @Test
    fun `FragmentReference findById is scoped to its own instance, not the whole screen`() {
        val card1 = card("card1")
        val card2 = card("card2")
        val root = Group(
            renderState = renderState("root"),
            transform = Transform.ZERO,
            children = mutableListOf(card1, card2),
            texture = null,
            interaction = null,
        )

        // Reaching each Card by its own id, then scoping the lookup to that instance : each resolves
        // to its own button, not the other instance's.
        assertEquals(card1, root.findById("card1"))
        assertEquals(card2, root.findById("card2"))
        assertSame(card1.group.children.single(), card1.findById("confirmButton"))
        assertSame(card2.group.children.single(), card2.findById("confirmButton"))
        assertSame(
            card1.findById("confirmButton"),
            (root.findById("card1") as FragmentReference).findById("confirmButton")
        )

        // An *unscoped* root-wide lookup spanning both instances is a documented footgun, not a
        // crash : it silently resolves to whichever instance was visited first.
        assertSame(card1.group.children.single(), root.findById("confirmButton"))
    }
}
