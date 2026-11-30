package be.bluexin.mcui.themes.elements

import be.bluexin.luajksp.annotations.LuajExpose
import be.bluexin.mcui.themes.miniscript.CBoolean
import be.bluexin.mcui.themes.miniscript.CDouble
import be.bluexin.mcui.themes.miniscript.CString

/**
 * Shared interaction capability attachable to any [Element] : bounds for hit-testing plus
 * script-assignable event handlers. Handlers are plain imperative callbacks fired off real input
 * events - distinct from the [CDouble]/[CBoolean] fields here, which are Miniscript's continuously
 * reactive expression bindings, re-evaluated on every read.
 *
 * Runtime state (currently-hovered/focused id) deliberately does *not* live here : [Element]s are
 * data classes with structural equality, and a [RepetitionGroup] visits the same shared [Interaction]
 * instance once per loop iteration, so there is no single instance to hang per-iteration state off of.
 * That state instead lives in the visitor/screen driving a given interaction pass.
 *
 * Handlers are non-nullable with no-op defaults (matching the old `Widget.onClick`'s own convention)
 * rather than nullable function types : the luaj-ksp codegen for a nullable function-typed property
 * currently emits invalid Kotlin (a nullable supertype, and a direct call on a nullable function
 * reference), so this also sidesteps that. "Disarming" a faulty handler means resetting it to its
 * default no-op, not nulling it out.
 */
@LuajExpose
data class Interaction(
    var id: String?,
    var width: CDouble,
    var height: CDouble,
    var active: CBoolean,
    var focusable: CBoolean,
    /**
     * Tooltip text shown while this interaction is the hovered one. Lines are separated by `\n`.
     * Evaluated during hit-testing (so fragment variables are in scope) ; a blank result means
     * no tooltip is shown. Non-nullable with an empty default for the same codegen reason as the handlers.
     */
    var tooltip: CString = CString.EMPTY,
    var onClick: (mouseX: Double, mouseY: Double, button: Int) -> Boolean = { _, _, _ -> false },
    var onScroll: (mouseX: Double, mouseY: Double, delta: Double) -> Boolean = { _, _, _ -> false },
    var onMouseEnter: (mouseX: Double, mouseY: Double) -> Unit = { _, _ -> },
    var onMouseLeave: () -> Unit = {},
    var onFocusGained: () -> Unit = {},
    var onLoseFocus: () -> Unit = {},
    /**
     * Only ever fired for the currently *focused* interaction (see [onFocusGained]/[onLoseFocus]) -
     * unlike the mouse handlers, there is no hit-testing involved, since a key press carries no
     * position of its own.
     */
    var onKeyPressed: (keyCode: Int, scanCode: Int, modifiers: Int) -> Boolean = { _, _, _ -> false },
    var onKeyReleased: (keyCode: Int, scanCode: Int, modifiers: Int) -> Boolean = { _, _, _ -> false },
    var onCharTyped: (codePoint: Char, modifiers: Int) -> Boolean = { _, _ -> false },
    /**
     * Fired while a mouse button that was pressed *on this interaction* is held and the mouse moves -
     * even once the cursor has left its bounds (the press "captures" the drag), which is what makes
     * sliders usable. Coordinates are local to this interaction, like [onClick]'s, and may be outside
     * `[0, width]` / `[0, height]`.
     */
    var onDrag: (mouseX: Double, mouseY: Double, button: Int) -> Boolean = { _, _, _ -> false },
    /** Fired once when a drag started by a press on this interaction ends. */
    var onRelease: (mouseX: Double, mouseY: Double, button: Int) -> Unit = { _, _, _ -> },
)
