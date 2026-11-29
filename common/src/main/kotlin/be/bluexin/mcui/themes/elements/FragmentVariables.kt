package be.bluexin.mcui.themes.elements

import be.bluexin.mcui.Constants
import be.bluexin.mcui.themes.miniscript.CValue
import be.bluexin.mcui.themes.miniscript.LibHelper
import be.bluexin.mcui.themes.miniscript.serialization.compileVariable
import be.bluexin.mcui.themes.serde.legacyformat.xml.NamedExpressionIntermediate

/**
 * Resolves [variables] against this fragment's [Fragment.expect] declarations, in place : any
 * expected variable not already present (or present with the wrong [CValue.type]) is filled from
 * the fragment's own default expression, and it's an error if any expected variable remains
 * unresolved afterward. Shared between the XML-driven path ([be.bluexin.mcui.themes.serde.legacyformat.factory.FragmentReferenceFactory],
 * whose `<fragmentReference>` XML supplies the initial [variables]) and the script-driven path
 * (`theme.loadFragment(...)`, whose Lua-supplied table supplies them instead) - only *where the
 * initial values come from* differs between the two ; resolving against [Fragment.expect] is the
 * same operation either way.
 *
 * [deferred] holds script-supplied expressions not compiled yet : they're compiled here, inside this
 * fragment's `<expect>` context, so they may reference the fragment's own expected variables.
 */
internal fun Fragment.resolveVariables(
    variables: MutableMap<String, CValue<*>>,
    libHelper: LibHelper,
    deferred: Map<String, NamedExpressionIntermediate> = emptyMap(),
): MutableMap<String, CValue<*>> {
    libHelper.pushContext(expect.mapValues { (_, it) -> it.type })
    val missing: Map<String, NamedExpressionIntermediate>
    val defaults: Set<String>
    try {
        // Script-supplied expressions can refer to this fragment's own expected variables, so they
        // can only be compiled here, with the expect context active.
        deferred.forEach { (varName, it) -> variables[varName] = it.type.compileVariable(it) }
        variables.forEach { (varName, it) ->
            val expected = expect[varName]
            if (expected == null) Constants.LOG.warn("Variable '$varName' isn't declared in <expect>, it will be ignored")
            else if (expected.type != it.type) Constants.LOG.warn(
                "Variable '$varName' is ${it.type} but <expect> declares ${expected.type}, falling back to the default if any"
            )
        }
        missing = expect.filter { (key, it) -> variables[key]?.type != it.type }
        defaults = missing.filterValues { it.hasExpression() }.onEach { (varName, it) ->
            variables[varName] = it.type.compileVariable(it)
        }.keys
    } finally {
        libHelper.popContext()
    }
    val realMissing = missing - defaults
    check(realMissing.isEmpty()) {
        "Missing variables $realMissing (present : ${variables.keys})"
    }
    return variables
}
