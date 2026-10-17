package be.bluexin.mcui.themes.elements

import be.bluexin.luajksp.annotations.LKExposed
import be.bluexin.luajksp.annotations.LuajExclude
import be.bluexin.luajksp.annotations.LuajExpose
import be.bluexin.mcui.themes.elements.visitor.ElementVisitor
import be.bluexin.mcui.themes.miniscript.CBoolean
import be.bluexin.mcui.themes.miniscript.CDouble

@LuajExpose
interface Element : LKExposed {
    val transform: Transform
    val interaction: Interaction?

    @LuajExclude
    fun visit(visitor: ElementVisitor, context: ElementVisitor.Context)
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

