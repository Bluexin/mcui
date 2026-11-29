package be.bluexin.mcui.themes.serde.legacyformat.factory

import be.bluexin.mcui.themes.elements.Element
import be.bluexin.mcui.themes.elements.Interaction
import be.bluexin.mcui.themes.elements.RenderState
import be.bluexin.mcui.themes.elements.Transform
import be.bluexin.mcui.themes.miniscript.*
import be.bluexin.mcui.themes.miniscript.serialization.*
import be.bluexin.mcui.themes.serde.Factory
import be.bluexin.mcui.themes.serde.Factory.Context
import be.bluexin.mcui.themes.serde.legacyformat.xml.ChildrenXml
import be.bluexin.mcui.themes.serde.legacyformat.xml.ElementXml
import be.bluexin.mcui.themes.serde.legacyformat.xml.ExpressionIntermediate
import be.bluexin.mcui.themes.serde.legacyformat.xml.InteractionXml
import kotlin.reflect.KClass
import kotlin.reflect.KProperty0

internal sealed class LegacyFactory<IN : ElementXml, out OUT : Any>(
    val xmlType: KClass<out IN>
) : Factory<IN, OUT> {

    fun <T : ElementXml.WithRenderState> createRenderState(input: T, context: Context) = RenderState(
        enabled = input::enabled.compileBoolean(context) ?: CBoolean.TRUE,
        name = input.name,
    )

    fun <T : ElementXml.WithTransform> createTransform(input: T, context: Context) = Transform(
        x = input::x.compileDouble(context) ?: CDouble.ZERO,
        y = input::y.compileDouble(context) ?: CDouble.ZERO,
        z = input::z.compileDouble(context) ?: CDouble.ZERO,
        scale = input::scale.compileDouble(context)
    )

    fun createInteraction(
        input: InteractionXml?,
        context: Context,
        defaultWidth: CDouble = CDouble.ZERO,
        defaultHeight: CDouble = CDouble.ZERO,
    ): Interaction? {
        input ?: return null
        context.nested("interaction")
        val width = input::width.compileDouble(context)
        val height = input::height.compileDouble(context)
        val active = input::active.compileBoolean(context)
        val focusable = input::focusable.compileBoolean(context)
        val tooltip = input::tooltip.compileString(context)
        context.pop()

        return Interaction(
            id = input.id,
            width = width ?: defaultWidth,
            height = height ?: defaultHeight,
            active = active ?: CBoolean.TRUE,
            focusable = focusable ?: CBoolean.TRUE,
            tooltip = tooltip ?: CString.EMPTY,
        )
    }

    /**
     * Compiles this expression, reporting failures through [context] (which knows where we are in the theme).
     */
    private fun <C : CValue<*>> KProperty0<ExpressionIntermediate?>.compile(
        context: Context,
        adapter: BasicExpressionAdapter<C, *>,
    ): C? = this()?.let { value ->
        context.nested(this.name)
        val r = adapter.tryCompile(value)
        r.exceptionOrNull()?.let { context.error(it.compilationMessage(value)) }
        context.pop()
        r.getOrNull()
    }

    /**
     * Compiles this as a string expression. If it doesn't compile, the raw value is used as a static string instead
     * (without reporting anything), as it was most likely never meant to be an expression.
     */
    private fun KProperty0<ExpressionIntermediate?>.compileStringOrStatic(
        context: Context,
        transform: (String) -> String = { it },
    ): CString? = this()?.let { value ->
        StringExpressionAdapter.tryCompile(value).getOrElse {
            context.debug("${this.name} : '${value.expression}' is not an expression, using it as a static value")
            CString { transform(value.expression) }
        }
    }

    private fun Throwable.compilationMessage(value: ExpressionIntermediate) =
        message?.substringAfterLast("–––COMPILATION ERROR :\n", "")?.takeIf(String::isNotBlank)
            ?: "Failed to compile ${value.expression} : ${message ?: "unknown error"}"

    protected fun KProperty0<ExpressionIntermediate?>.compileInt(context: Context): CInt? =
        compile(context, IntExpressionAdapter)

    protected fun KProperty0<ExpressionIntermediate?>.compileDouble(context: Context): CDouble? =
        compile(context, DoubleExpressionAdapter)

    protected fun KProperty0<ExpressionIntermediate?>.compileString(context: Context): CString? =
        compile(context, StringExpressionAdapter)

    protected fun KProperty0<ExpressionIntermediate?>.compileBoolean(context: Context): CBoolean? =
        compile(context, BooleanExpressionAdapter)

    protected fun KProperty0<ExpressionIntermediate?>.compileUnit(context: Context): CUnit? =
        compile(context, UnitExpressionAdapter)

    protected fun KProperty0<ExpressionIntermediate?>.compileTextureCompat(context: Context): CResourceLocation? =
        compileStringOrStatic(context, String::lowercase)?.let(::CResourceLocation)

    protected fun createChildren(
        children: ChildrenXml?,
        context: Context,
        registry: LegacyFactoryRegistry
    ): List<Element> = children?.elements?.mapNotNull { childXml ->
        val childName = (childXml as? ElementXml.WithRenderState)?.name ?: "unknown"
        context.nested(childName)
        val result = registry.createFromXml(childXml, context)
        context.pop()

        if (result.isFailure) {
            context.error("Failed to create child element: ${result.exceptionOrNull()?.message}")
        }
        result.getOrNull()
    }.orEmpty()
}