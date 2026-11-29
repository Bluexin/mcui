package be.bluexin.mcui.themes.miniscript.serialization

import be.bluexin.mcui.themes.miniscript.CString
import be.bluexin.mcui.themes.miniscript.CValue
import be.bluexin.mcui.themes.serde.legacyformat.xml.ExpressionIntermediate

import kotlinx.serialization.SerialName

@SerialName("type")
@Suppress("unused")
enum class JelType(
    val typeName: String,
    val expressionAdapter: BasicExpressionAdapter<*, *>,
) {
    STRING("String", StringExpressionAdapter),
    DOUBLE("Double", DoubleExpressionAdapter),
    INT("Int", IntExpressionAdapter),
    BOOLEAN("Boolean", BooleanExpressionAdapter),
    UNIT("Unit", UnitExpressionAdapter),
    ERROR("Error", UnitExpressionAdapter),
}

/**
 * Compiles a theme variable's expression. String variables that don't compile as an expression are used
 * as static values instead (they're most likely plain strings / resource locations), anything else is reported.
 */
internal fun JelType.compileVariable(expression: ExpressionIntermediate): CValue<*> =
    if (this == JelType.STRING) {
        StringExpressionAdapter.tryCompile(expression).getOrElse { CString { expression.expression } }
    } else expressionAdapter.compile(expression)
