package be.bluexin.mcui.themes.scripting.lib

import be.bluexin.luajksp.annotations.LuajExpose
import be.bluexin.luajksp.annotations.LuajLib
import org.lwjgl.glfw.GLFW

/**
 * The `keys` Lua/TS API : GLFW key codes and modifier bit masks, for use with
 * [be.bluexin.mcui.themes.elements.Interaction]'s `onKeyPressed` / `onKeyReleased`.
 * Test modifiers with `(modifiers & keys.MOD_CONTROL) != 0`.
 */
@LuajLib("keys")
object KeysApi {
    @LuajExpose
    val KEY_ESCAPE = GLFW.GLFW_KEY_ESCAPE
    @LuajExpose
    val KEY_ENTER = GLFW.GLFW_KEY_ENTER
    @LuajExpose
    val KEY_KP_ENTER = GLFW.GLFW_KEY_KP_ENTER
    @LuajExpose
    val KEY_TAB = GLFW.GLFW_KEY_TAB
    @LuajExpose
    val KEY_SPACE = GLFW.GLFW_KEY_SPACE
    @LuajExpose
    val KEY_BACKSPACE = GLFW.GLFW_KEY_BACKSPACE
    @LuajExpose
    val KEY_DELETE = GLFW.GLFW_KEY_DELETE
    @LuajExpose
    val KEY_INSERT = GLFW.GLFW_KEY_INSERT
    @LuajExpose
    val KEY_RIGHT = GLFW.GLFW_KEY_RIGHT
    @LuajExpose
    val KEY_LEFT = GLFW.GLFW_KEY_LEFT
    @LuajExpose
    val KEY_DOWN = GLFW.GLFW_KEY_DOWN
    @LuajExpose
    val KEY_UP = GLFW.GLFW_KEY_UP
    @LuajExpose
    val KEY_PAGE_UP = GLFW.GLFW_KEY_PAGE_UP
    @LuajExpose
    val KEY_PAGE_DOWN = GLFW.GLFW_KEY_PAGE_DOWN
    @LuajExpose
    val KEY_HOME = GLFW.GLFW_KEY_HOME
    @LuajExpose
    val KEY_END = GLFW.GLFW_KEY_END

    @LuajExpose
    val MOD_SHIFT = GLFW.GLFW_MOD_SHIFT
    @LuajExpose
    val MOD_CONTROL = GLFW.GLFW_MOD_CONTROL
    @LuajExpose
    val MOD_ALT = GLFW.GLFW_MOD_ALT
    @LuajExpose
    val MOD_SUPER = GLFW.GLFW_MOD_SUPER
}
