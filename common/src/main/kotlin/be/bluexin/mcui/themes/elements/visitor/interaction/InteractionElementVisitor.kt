package be.bluexin.mcui.themes.elements.visitor.interaction

import be.bluexin.mcui.themes.elements.*
import be.bluexin.mcui.themes.elements.visitor.ElementVisitor
import be.bluexin.mcui.themes.elements.visitor.GLOperations

/**
 * Hit-tests the element tree against [ElementVisitor.Context.mouse], reusing the exact same
 * traversal [RenderingElementVisitor][be.bluexin.mcui.themes.elements.visitor.renderer.RenderingElementVisitor]
 * uses for rendering (same z-sort, same [be.bluexin.mcui.themes.elements.RepetitionGroup] loop-variable
 * pushing, same [be.bluexin.mcui.themes.elements.FragmentReference] variable scoping) so the two can
 * never drift apart as new element types are added.
 *
 * Children are already visited bottom-to-top by z (painter's-algorithm order, matching render order),
 * so simply letting every hit overwrite [lastHit] and continuing the traversal means the *last* match
 * after a full traversal is the topmost element under the cursor.
 */
internal class InteractionElementVisitor : ElementVisitor {
    private var lastHit: HitResult? = null

    override fun start(renderState: RenderState, context: ElementVisitor.Context): Boolean = renderState.enabled()
    override fun transform(transform: Transform, context: ElementVisitor.Context) {}
    override fun popTransform(context: ElementVisitor.Context) {}
    override fun draw(context: ElementVisitor.Context, body: GLOperations.() -> Unit) {}

    override fun interact(interaction: Interaction, transform: Transform, context: ElementVisitor.Context) {
        if (!interaction.active()) return
        val mx = context.mouse.x()
        val my = context.mouse.y()
        val x0 = transform.x()
        val y0 = transform.y()
        // RenderingElementVisitor.transform() scales the element's own drawing after translating to
        // (x0, y0), so the clickable box has to grow by the same factor to match what's rendered.
        val scale = transform.scaleOrOne()
        if (mx in x0..(x0 + interaction.width() * scale) && my in y0..(y0 + interaction.height() * scale)) {
            // Evaluated here rather than later : fragment variables (e.g. `valueTooltip`) are only in scope during traversal.
            lastHit = HitResult(interaction, (mx - x0) / scale, (my - y0) / scale, interaction.tooltip())
        }
    }

    /**
     * Hit-tests [element] (and its subtree) against [context], returning the topmost interactive
     * element under the cursor, or null when nothing was hit.
     */
    fun resolve(element: Element, context: ElementVisitor.Context): HitResult? {
        lastHit = null
        visit(element, context)
        return lastHit
    }

    data class HitResult(val interaction: Interaction, val localX: Double, val localY: Double, val tooltip: String = "")
}
