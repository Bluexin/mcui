package be.bluexin.mcui.themes.elements

import be.bluexin.luajksp.annotations.LuajExclude
import be.bluexin.luajksp.annotations.LuajExpose
import be.bluexin.mcui.deprecated.api.elements.animator.internal.minus
import be.bluexin.mcui.themes.elements.access.FragmentReferenceAccess
import be.bluexin.mcui.themes.elements.visitor.ElementVisitor
import be.bluexin.mcui.themes.miniscript.CValue
import be.bluexin.mcui.themes.miniscript.DeferredCValue
import be.bluexin.mcui.themes.miniscript.LibHelper
import be.bluexin.mcui.themes.miniscript.serialization.JelType
import be.bluexin.mcui.themes.miniscript.serialization.compileVariable
import org.joml.Vector2d
import org.koin.core.context.GlobalContext
import org.luaj.vm2.LuaTable
import org.luaj.vm2.LuaValue

@LuajExpose
data class FragmentReference(
    val renderState: RenderState,
    override val transform: Transform,
    val group: Group,
    @LuajExclude
    val variables: MutableMap<String, CValue<*>>,
    @set:LuajExclude override var interaction: Interaction?,
    /** Types of the fragment's `<expect>`ed variables, the compile context for [setVariable]. */
    @LuajExclude
    val expectedTypes: Map<String, JelType> = emptyMap(),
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
     * A fragment's own `<z>` lives on its root [group], whose expression can depend on the
     * fragment's variables (e.g. `isHovered`), so it has to be evaluated with them in scope - the
     * sibling sort in the parent would otherwise only ever see this reference's own transform.
     */
    @LuajExclude
    override fun sortZ(context: ElementVisitor.Context): Double {
        context.pushVariables(variables)
        try {
            return transform.z() + group.transform.z()
        } finally {
            context.popVariables()
        }
    }

    /**
     * Add or overwrite a variable to the context. The expression is compiled with this fragment's
     * `<expect>`ed variables in scope.
     */
    @LuajExpose
    fun setVariable(key: String, variable: DeferredCValue) {
        val libHelper = GlobalContext.get().get<LibHelper>()
        val context = variables.mapValues { (_, it) -> it.type } + expectedTypes
        libHelper.pushContext(context)
        try {
            variables[key] = variable.intermediate.type.compileVariable(variable.intermediate)
        } finally {
            libHelper.popContext()
        }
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

    override var extra: LuaTable = LuaTable()
}
