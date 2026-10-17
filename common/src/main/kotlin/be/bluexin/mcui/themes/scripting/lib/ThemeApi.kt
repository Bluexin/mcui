package be.bluexin.mcui.themes.scripting.lib

import be.bluexin.luajksp.annotations.LuajExpose
import be.bluexin.luajksp.annotations.LuajLib
import be.bluexin.mcui.themes.elements.Element
import be.bluexin.mcui.themes.elements.Group
import be.bluexin.mcui.themes.loader.ThemeLoaderRegistry
import be.bluexin.mcui.themes.meta.ThemeDefinition
import be.bluexin.mcui.themes.miniscript.CValue
import be.bluexin.mcui.themes.miniscript.LKResourceLocation
import be.bluexin.mcui.util.Client
import net.minecraft.resources.ResourceLocation

/**
 * The `theme` Lua/TS API. A fresh instance is built per theme (see `LuaJManager.getEnvFor`),
 * so [screens] is naturally theme-scoped.
 */
@LuajLib("theme")
class ThemeApi(
    private val theme: ThemeDefinition,
    private val themeLoaderRegistry: ThemeLoaderRegistry,
) {
    private val screens = mutableMapOf<ResourceLocation, (Element) -> Unit>()

    /**
     * Registers a wire-up callback for the screen with the given [id] : once opened, the callback receives
     * the screen's live loaded root, for looking up children by [be.bluexin.mcui.themes.elements.Interaction.id]
     * and assigning handlers (`onClick`, `onScroll`, `onMouseEnter`, ...) onto them.
     */
    @LuajExpose
    fun registerScreen(id: LKResourceLocation, callback: (Element) -> Unit): Boolean {
        screens[id] = callback
        return true
    }

    /**
     * Loads a single `<widget>` root by id (looked up in this theme's `widgets/` folder), as a fresh,
     * independent tree - for a script to attach into a live [Group] via [Group.addChild].
     */
    @LuajExpose
    fun loadWidget(widgetId: LKResourceLocation): Group? =
        themeLoaderRegistry.resolve(theme.metadata)
            ?.buildWidgetRoot(Client.resourceManager, theme, widgetId)

    /**
     * Loads a single [Fragment][be.bluexin.mcui.themes.elements.Fragment] by id (looked up in this
     * theme's `fragments/` folder), as a fresh, independent tree - for a script to attach into a live
     * [Group] via [Group.addChild]. Safe to call multiple times for the same [fragmentId] to build
     * several independent instances of a reusable component.
     *
     * [variables] supplies values for the fragment's `<expect>`ed variables - each entry's Lua value
     * must be a table shaped like `{type = "STRING", expression = "..."}` (the generic wire format
     * used whenever a `CValue`'s type can't be inferred from context, since it isn't known here until
     * the fragment itself is loaded). Variables not supplied fall back to the fragment's own declared
     * defaults ; it's an error if any remain unresolved.
     */
    @LuajExpose
    fun loadFragment(fragmentId: LKResourceLocation, variables: Map<String, CValue<*>>?): Element? =
        themeLoaderRegistry.resolve(theme.metadata)
            ?.buildFragmentRoot(Client.resourceManager, theme, fragmentId, variables.orEmpty())

    /**
     * The screens this theme's script registered, for [be.bluexin.mcui.themes.meta.ThemeAnalyzer] to
     * read back after running the script. Not `@LuajExpose`d - Kotlin-side only.
     */
    internal fun registeredScreens(): Map<ResourceLocation, (Element) -> Unit> = screens.toMap()
}
