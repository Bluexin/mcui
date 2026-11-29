package be.bluexin.mcui.themes.elements

import be.bluexin.luajksp.annotations.LKExposed
import be.bluexin.luajksp.annotations.LuajExclude
import be.bluexin.luajksp.annotations.LuajExpose
import be.bluexin.mcui.themes.elements.visitor.ElementVisitor
import be.bluexin.mcui.themes.miniscript.CBoolean
import be.bluexin.mcui.themes.miniscript.CDouble
import org.luaj.vm2.LuaTable

@LuajExpose
interface Element : LKExposed {
    val transform: Transform

    /**
     * Null when this element isn't interactive, which is what lets visitors skip it entirely. Scripts
     * attach one through [addInteraction] ; there is deliberately no way to detach it once set, so the
     * screen's hovered/focused references can never point at an interaction that was removed.
     */
    @set:LuajExclude
    var interaction: Interaction?

    /**
     * Table to store arbitrary Lua data.
     */
    @LuajExpose
    var extra: LuaTable

    /**
     * Makes this element interactive, for scripts to add interaction to an element the theme didn't
     * declare one on. Returns the existing [Interaction] untouched (ignoring the arguments) if there
     * already is one, otherwise attaches and returns a fresh one with no-op handlers, active and
     * focusable, for the script to assign handlers onto.
     */
    @LuajExpose
    fun addInteraction(width: CDouble, height: CDouble): Interaction = interaction ?: Interaction(
        id = null,
        width = width,
        height = height,
        active = CBoolean.TRUE,
        focusable = CBoolean.TRUE,
    ).also { interaction = it }

    @LuajExclude
    fun visit(visitor: ElementVisitor, context: ElementVisitor.Context)

    /**
     * The z this element is ordered by among its siblings (drawing and hit-testing both follow that
     * order, so the highest ends up on top). Evaluated from the parent's scope ; elements whose
     * effective z depends on their own variable scope (see [FragmentReference]) override this.
     */
    @LuajExclude
    fun sortZ(context: ElementVisitor.Context): Double = transform.z()
}

/**
 * Dispatches this element's own [Element.interaction] (if any) to [visitor]. Every `visit()`
 * implementation calls this right after `visitor.transform(transform, context)`, factored out here
 * so there is exactly one place doing it rather than the same inline `interaction?.let { ... }`
 * repeated in every single [Element] subtype.
 */
@LuajExclude
fun Element.dispatchInteraction(visitor: ElementVisitor, context: ElementVisitor.Context) {
    interaction?.let { visitor.interact(it, transform, context) }
}

@LuajExpose
data class RenderState(
    var enabled: CBoolean,
    var name: String
)

@LuajExpose
data class Transform(
    var x: CDouble,
    var y: CDouble,
    var z: CDouble,
    var scale: CDouble?
) {
    companion object {
        val ZERO = Transform(CDouble.ZERO, CDouble.ZERO, CDouble.ZERO, null)
    }
}

/**
 * This element's effective scale, for dividing/multiplying descendant mouse coordinates or hit-test
 * bounds by. Treats an explicit scale of exactly `0.0` as `1.0` (rather than dividing by zero and
 * producing `NaN`/`Infinity`) - a scripted animation collapsing an element to scale `0` to hide it is
 * expected to also toggle [RenderState.enabled] if it shouldn't be interactive while collapsed.
 */
@LuajExclude
fun Transform.scaleOrOne(): Double = scale?.invoke()?.takeIf { it != 0.0 } ?: 1.0

