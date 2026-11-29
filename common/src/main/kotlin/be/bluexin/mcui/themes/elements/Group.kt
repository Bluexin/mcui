package be.bluexin.mcui.themes.elements

import be.bluexin.luajksp.annotations.LuajExclude
import be.bluexin.luajksp.annotations.LuajExpose
import be.bluexin.mcui.deprecated.api.elements.animator.internal.minus
import be.bluexin.mcui.themes.elements.access.GroupAccess
import be.bluexin.mcui.themes.elements.visitor.ElementVisitor
import be.bluexin.mcui.themes.miniscript.CResourceLocation
import org.joml.Vector2d
import org.luaj.vm2.LuaTable
import org.luaj.vm2.LuaValue

@LuajExpose
data class Group(
    val renderState: RenderState,
    override val transform: Transform,
    val children: MutableList<Element>,
    val texture: CResourceLocation?,
    @set:LuajExclude override var interaction: Interaction?,
) : Element {

    @LuajExclude
    override fun visit(visitor: ElementVisitor, context: ElementVisitor.Context) {
        if (visitor.start(renderState, context)) {
            visitor.transform(transform, context)
            dispatchInteraction(visitor, context)

            // Bind group texture if present (optimization for children sharing same texture)
            texture?.let { tex ->
                visitor.draw(context) {
                    bindTexture(tex)
                }
            }

            // Transform mouse coordinates relative to group position (and scale, so descendants
            // hit-test/render correctly under a scaled group)
            val relativeContext = context.copy(
                mouse = (context.mouse - Vector2d(transform.x(), transform.y())) / transform.scaleOrOne()
            )

            // Visit children in z-order
            children.sortedBy { it.sortZ(context) }.forEach { child ->
                child.visit(visitor, relativeContext)
            }

            visitor.popTransform(context)
        }
    }

    @LuajExclude
    override fun toLua(): LuaValue = GroupAccess(this)

    /**
     * Looks up a descendant by [Interaction.id], for a theme's wire-up script to assign handlers
     * onto after the tree loads. Null when no element in this group's subtree has that id.
     *
     * Recomputed on every call rather than cached : [children] is mutable ([addChild]/[removeChild]/
     * [clearChildren]), so a cached index could go stale after a script edits the tree.
     *
     * Scoped to just this group's own subtree - ids only need to be unique *within one call's worth
     * of subtree*, not across the whole screen. This matters for reusable components (e.g. a "Card"
     * [Fragment] used multiple times via [FragmentReference]) : each instance's internal ids (like
     * `"confirmButton"`) can repeat safely as long as a script reaches that *specific* instance first
     * (via [FragmentReference.findById], or by indexing into a parent's [children] by position)
     * before calling `findById` on it, rather than calling it on a root that spans several instances
     * of the same template.
     */
    @LuajExpose
    fun findById(id: String): Element? = indexById()[id]

    /**
     * Appends [child] to this group, for a script to dynamically build up the tree at runtime (e.g.
     * attaching a [FragmentReference] returned by `theme.loadFragment(...)`) beyond what a fixed
     * XML-authored [RepetitionGroup] can express.
     */
    @LuajExpose
    fun addChild(child: Element) {
        children += child
    }

    /**
     * Removes [child] from this group, if present. Matches by reference rather than by structural
     * equality, so it removes exactly the instance passed in - important since two dynamically
     * loaded fragments (or otherwise structurally identical elements) can compare equal without
     * being the same instance.
     */
    @LuajExpose
    fun removeChild(child: Element) {
        val index = children.indexOfFirst { it === child }
        if (index >= 0) children.removeAt(index)
    }

    /**
     * Removes all children from this group.
     */
    @LuajExpose
    fun clearChildren() {
        children.clear()
    }

    override var extra: LuaTable = LuaTable()
}
