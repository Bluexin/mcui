package be.bluexin.mcui.themes.elements

import be.bluexin.mcui.themes.miniscript.CValue
import be.bluexin.mcui.themes.miniscript.LibHelper

/**
 * Resolves [variables] against this fragment's [Fragment.expect] declarations, in place : any
 * expected variable not already present (or present with the wrong [CValue.type]) is filled from
 * the fragment's own default expression, and it's an error if any expected variable remains
 * unresolved afterward. Shared between the XML-driven path ([be.bluexin.mcui.themes.serde.legacyformat.factory.FragmentReferenceFactory],
 * whose `<fragmentReference>` XML supplies the initial [variables]) and the script-driven path
 * (`theme.loadFragment(...)`, whose Lua-supplied table supplies them instead) - only *where the
 * initial values come from* differs between the two ; resolving against [Fragment.expect] is the
 * same operation either way.
 */
internal fun Fragment.resolveVariables(
    variables: MutableMap<String, CValue<*>>,
    libHelper: LibHelper,
): MutableMap<String, CValue<*>> {
    val missing = expect.filter { (key, it) -> variables[key]?.type != it.type }
    libHelper.pushContext(expect.mapValues { (_, it) -> it.type })
    val defaults = missing.filterValues { it.hasExpression() }.onEach { (varName, it) ->
        variables[varName] = it.type.expressionAdapter.compile(it)
    }.keys
    libHelper.popContext()
    val realMissing = missing - defaults
    check(realMissing.isEmpty()) {
        "Missing variables $realMissing (present : ${variables.keys})"
    }
    return variables
}
