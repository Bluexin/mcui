package be.bluexin.mcui.themes.meta

import be.bluexin.mcui.Constants
import be.bluexin.mcui.themes.elements.Element
import be.bluexin.mcui.themes.scripting.LuaJManager
import be.bluexin.mcui.themes.scripting.LuaSourceMaps
import net.minecraft.resources.ResourceLocation
import org.koin.core.annotation.Single

@Single
class ThemeAnalyzer(
    private val luaJManager: LuaJManager
) {

    /**
     * Runs a theme's (optional) main Lua script and collects the screens it registered.
     * The HUD itself is not a screen : it is loaded separately by [ThemeManager].
     */
    fun analyzeThemeScreens(
        theme: ThemeDefinition,
        successReport: (() -> String) -> Unit,
        failureReport: (() -> String) -> Unit,
    ): Map<ResourceLocation, (Element) -> Unit> {
        // Forces a fresh ThemeApi (and thus an empty screen registry) for this run - see
        // LuaJManager.registeredScreens.
        luaJManager.clearGlobals(theme)
        theme.scripts[theme.themeResource("theme")]
            ?.let { luaJManager.runMainScript(it, theme) }
            ?.let { retVal ->
                val result = retVal.arg1().checkboolean()
                val resultValue = retVal.arg(2)

                if (!result) {
                    failureReport { "Failed to run scripts for theme ${theme.id} : ${LuaSourceMaps.translate(resultValue.toString())}" }
                } else {
                    successReport { "Successfully run scripts for ${theme.id}, result: $resultValue" }
                }
            }

        return luaJManager.registeredScreens(theme)
    }

    companion object {
        val HUD = ResourceLocation(Constants.MOD_ID, "hud")
        val MCUI_SETTINGS = ResourceLocation(Constants.MOD_ID, "settings")

        /**
         * Screen IDs the mod actually opens and lets users pick a theme for.
         * Themes may register other screens (e.g. test screens) : those stay reachable through the debug
         * command, but are not offered in the theme selection UI.
         */
        val SUPPORTED_SCREENS: Set<ResourceLocation> = setOf(HUD, MCUI_SETTINGS)
    }
}