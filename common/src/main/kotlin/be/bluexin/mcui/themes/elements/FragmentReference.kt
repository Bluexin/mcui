package be.bluexin.mcui.themes.elements

import be.bluexin.luajksp.annotations.LuajExclude
import be.bluexin.luajksp.annotations.LuajExpose
import be.bluexin.mcui.deprecated.api.elements.animator.internal.minus
import be.bluexin.mcui.themes.elements.access.FragmentReferenceAccess
import be.bluexin.mcui.themes.elements.visitor.ElementVisitor
import be.bluexin.mcui.themes.miniscript.CValue
import org.joml.Vector2d
import org.luaj.vm2.LuaValue

@LuajExpose
data class FragmentReference(
    val renderState: RenderState,
    override val transform: Transform,
    val group: Group,
    @LuajExclude
    val variables: MutableMap<String, CValue<*>>,
    override val interaction: Interaction?,
) : Element {

    @LuajExclude
    override fun visit(visitor: ElementVisitor, context: ElementVisitor.Context) {
        if (visitor.start(renderState, context)) {
            visitor.transform(transform, context)
            dispatchInteraction(visitor, context)

            // Transform mouse coordinates relative to this reference's own position (and scale),
            // same as Group/RepetitionGroup - visitor.transform() above only pushes the PoseStack
            // for rendering, it doesn't touch context.mouse.
            val relativeContext = context.copy(
                mouse = (context.mouse - Vector2d(transform.x(), transform.y())) / transform.scaleOrOne()
            )

            context.pushVariables(variables)
            try {
                group.visit(visitor, relativeContext)
            } finally {
                context.popVariables()
            }
            visitor.popTransform(context)
        }
    }

    @LuajExclude
    override fun toLua(): LuaValue = FragmentReferenceAccess(this)

    /**
     * Add or overwrite a variable to the context
     */
    @LuajExpose
    fun setVariable(key: String, variable: CValue<*>) {
        variables[key] = variable
    }

    /**
     * Get a variable from the context
     */
    @LuajExpose
    fun getVariable(key: String): CValue<*>? = variables[key]

    /**
     * Looks up a descendant of this fragment reference's own [group] by [Interaction.id]. Scoped to
     * just this instance's subtree - reusing the same template (e.g. a "Card" `Fragment`) multiple
     * times within one screen is safe as long as each instance is reached individually (via its own
     * `interaction.id`, or by position through a parent's `children`) before calling this, since the
     * template's internal ids are only unique *within one instance*, not across the whole screen.
     */
    @LuajExpose
    fun findById(id: String): Element? = group.findById(id)
}
