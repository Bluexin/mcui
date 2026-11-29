package be.bluexin.mcui.themes.elements.visitor.interaction

import be.bluexin.mcui.themes.elements.*
import be.bluexin.mcui.themes.elements.visitor.ElementVisitor
import be.bluexin.mcui.themes.miniscript.CBoolean
import be.bluexin.mcui.themes.miniscript.CDouble
import be.bluexin.mcui.themes.miniscript.CInt
import be.bluexin.mcui.themes.miniscript.CString
import be.bluexin.mcui.themes.miniscript.api.GameContext
import io.mockk.mockk
import org.joml.Vector2d
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.koin.core.context.GlobalContext.startKoin
import org.koin.dsl.module
import org.koin.test.junit5.AutoCloseKoinTest
import kotlin.test.assertEquals
import kotlin.test.assertNull

class InteractionElementVisitorTest : AutoCloseKoinTest() {

    @BeforeEach
    fun setup() {
        startKoin {
            modules(module { single<GameContext> { mockk(relaxed = true) } })
        }
    }

    private fun context(mouseX: Double, mouseY: Double) = ElementVisitor.Context(
        gameInfo = mockk<GameContext>(relaxed = true),
        mouse = Vector2d(mouseX, mouseY),
    )

    private fun renderState(name: String) = RenderState(CBoolean.TRUE, name)

    private fun interaction(
        id: String,
        width: Double = 10.0,
        height: Double = 10.0,
        active: Boolean = true,
        tooltip: String = "",
    ) = Interaction(
        id = id,
        width = CDouble { width },
        height = CDouble { height },
        active = if (active) CBoolean.TRUE else CBoolean.FALSE,
        focusable = CBoolean.TRUE,
        tooltip = CString { tooltip },
    )

    private fun rectangle(name: String, x: Double, y: Double, z: Double, interaction: Interaction?) = Rectangle(
        renderState = renderState(name),
        transform = Transform(CDouble { x }, CDouble { y }, CDouble { z }, null),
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
        interaction = interaction,
    )

    @Test
    fun `hits an element within its bounds`() {
        val element = rectangle("a", x = 0.0, y = 0.0, z = 0.0, interaction = interaction("a"))
        val hit = InteractionElementVisitor().resolve(element, context(5.0, 5.0))
        assertEquals("a", hit?.interaction?.id)
        assertEquals(5.0, hit?.localX)
        assertEquals(5.0, hit?.localY)
    }

    @Test
    fun `hit carries the evaluated tooltip`() {
        val element =
            rectangle("a", x = 0.0, y = 0.0, z = 0.0, interaction = interaction("a", tooltip = "line1\nline2"))
        assertEquals("line1\nline2", InteractionElementVisitor().resolve(element, context(5.0, 5.0))?.tooltip)
    }

    @Test
    fun `misses an element outside its bounds`() {
        val element = rectangle("a", x = 0.0, y = 0.0, z = 0.0, interaction = interaction("a"))
        assertNull(InteractionElementVisitor().resolve(element, context(20.0, 20.0)))
    }

    @Test
    fun `misses an inactive element`() {
        val element = rectangle("a", x = 0.0, y = 0.0, z = 0.0, interaction = interaction("a", active = false))
        assertNull(InteractionElementVisitor().resolve(element, context(5.0, 5.0)))
    }

    @Test
    fun `skips elements with no interaction`() {
        val element = rectangle("a", x = 0.0, y = 0.0, z = 0.0, interaction = null)
        assertNull(InteractionElementVisitor().resolve(element, context(5.0, 5.0)))
    }

    @Test
    fun `topmost overlapping element by z wins`() {
        val group = Group(
            renderState = renderState("group"),
            transform = Transform.ZERO,
            children = mutableListOf(
                rectangle("bottom", x = 0.0, y = 0.0, z = 0.0, interaction = interaction("bottom")),
                rectangle("top", x = 0.0, y = 0.0, z = 1.0, interaction = interaction("top")),
            ),
            texture = null,
            interaction = null,
        )
        val hit = InteractionElementVisitor().resolve(group, context(5.0, 5.0))
        assertEquals("top", hit?.interaction?.id)
    }

    @Test
    fun `mouse coordinates are divided by group scale for descendant hit-testing`() {
        val group = Group(
            renderState = renderState("group"),
            transform = Transform(CDouble.ZERO, CDouble.ZERO, CDouble.ZERO, CDouble { 2.0 }),
            children = mutableListOf(
                rectangle("child", x = 10.0, y = 10.0, z = 0.0, interaction = interaction("child")),
            ),
            texture = null,
            interaction = null,
        )
        // Screen-space (30, 30) maps to (15, 15) in the scaled group's local space, hitting the
        // child's [10,20]x[10,20] box.
        val hit = InteractionElementVisitor().resolve(group, context(30.0, 30.0))
        assertEquals("child", hit?.interaction?.id)
    }

    @Test
    fun `mouse coordinates account for a FragmentReference's own translation and scale`() {
        // Regression test : FragmentReference.visit() used to push its own transform onto the
        // PoseStack (correct for rendering) without ever adjusting context.mouse for it, so anything
        // interactive inside a positioned/scaled FragmentReference hit-tested against the wrong
        // coordinates. This mirrors the Group scale test above, but through a FragmentReference
        // wrapping the group instead of a plain Group - e.g. `theme.loadFragment(...)` followed by
        // the script setting `.transform.x`/`.y`/`.scale` to position the loaded Card.
        val fragmentReference = FragmentReference(
            renderState = renderState("card"),
            transform = Transform(CDouble { 20.0 }, CDouble { 20.0 }, CDouble.ZERO, CDouble { 2.0 }),
            group = Group(
                renderState = renderState("card_content"),
                transform = Transform.ZERO,
                children = mutableListOf(
                    rectangle("confirmButton", x = 10.0, y = 10.0, z = 0.0, interaction = interaction("confirmButton")),
                ),
                texture = null,
                interaction = null,
            ),
            variables = mutableMapOf(),
            interaction = null,
        )

        // Screen-space (50, 50) : subtract the reference's own (20, 20) offset -> (30, 30), then
        // divide by its scale of 2 -> (15, 15), landing inside the button's [10,20]x[10,20] box.
        val hit = InteractionElementVisitor().resolve(fragmentReference, context(50.0, 50.0))
        assertEquals("confirmButton", hit?.interaction?.id)

        // (15, 15) falls inside the button's raw, untransformed [10,20]x[10,20] box - it would have
        // been a (wrong) hit under the old bug, where the reference's own transform was never applied
        // to the mouse at all. With the fix, (15,15) - (20,20) is negative, a clean miss.
        val miss = InteractionElementVisitor().resolve(fragmentReference, context(15.0, 15.0))
        assertNull(miss)
    }
}
