package be.bluexin.mcui.screens

import be.bluexin.mcui.Constants
import be.bluexin.mcui.themes.elements.Element
import be.bluexin.mcui.themes.elements.Interaction
import be.bluexin.mcui.themes.elements.visitor.ElementVisitor
import be.bluexin.mcui.themes.elements.visitor.interaction.InteractionElementVisitor
import be.bluexin.mcui.themes.elements.visitor.renderer.ModernElementRenderer
import be.bluexin.mcui.themes.miniscript.HudDrawContext
import be.bluexin.mcui.themes.miniscript.PartialTicksTracker
import be.bluexin.mcui.themes.miniscript.PoseStackTracker
import be.bluexin.mcui.themes.miniscript.api.GameContext
import be.bluexin.mcui.themes.miniscript.profile
import be.bluexin.mcui.themes.scripting.LuaSourceMaps
import com.mojang.blaze3d.vertex.PoseStack
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import org.joml.Vector2d
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Renders and drives mouse interaction for theme screens.
 */
class InteractionScreen(
    private val screenId: ResourceLocation,
    private val root: Element,
) : Screen(Component.literal(screenId.toString())), KoinComponent {

    private val partialTicksTracker: PartialTicksTracker by inject()
    private val poseStackTracker: PoseStackTracker by inject()
    private val modernElementRenderer: ModernElementRenderer by inject()
    private val gameContext: GameContext by inject()
    private val hudDrawContext: HudDrawContext by inject()

    private val focusChain = FocusChain()
    private var hovered: Interaction? = null
    private var pressed: Pressed? = null

    private class Pressed(val interaction: Interaction, val originX: Double, val originY: Double, val button: Int)

    private val baseContext by lazy {
        ElementVisitor.Context(
            gameInfo = gameContext,
            mouse = Vector2d(-1.0, -1.0),
            profile = { key, block -> hudDrawContext.profile(key, block) },
            pushVariables = hudDrawContext::pushContext,
            popVariables = hudDrawContext::popContext,
        )
    }

    private fun context(mouseX: Double, mouseY: Double) = baseContext.copy(mouse = Vector2d(mouseX, mouseY))

    /**
     * Re-resolves the topmost interactive element under (mouseX, mouseY) : this isn't cached across
     * calls, since element positions/sizes are driven by continuously reactive [be.bluexin.mcui.themes.miniscript.CValue]
     * bindings (see [Interaction]'s own doc comment) that can change from one call to the next even at
     * the exact same mouse position (an animation, a timer, ...), not just when the mouse moves.
     */
    private fun resolveHit(mouseX: Double, mouseY: Double) =
        InteractionElementVisitor().resolve(root, context(mouseX, mouseY))

    override fun render(poseStack: PoseStack, mouseX: Int, mouseY: Int, partialTick: Float) {
        renderBackground(poseStack)
        partialTicksTracker.partialTicks = partialTick
        poseStackTracker.withStack(poseStack) {
            modernElementRenderer.render(root, poseStack, Vector2d(mouseX.toDouble(), mouseY.toDouble()))
        }
        val hit = resolveHit(mouseX.toDouble(), mouseY.toDouble())
        dispatchHover(hit)
        super.render(poseStack, mouseX, mouseY, partialTick)
        // Last, so it draws on top of everything else.
        hit?.tooltip?.takeIf(String::isNotBlank)?.let { renderTooltipText(poseStack, it, mouseX, mouseY) }
    }

    override fun mouseClicked(mouseX: Double, mouseY: Double, button: Int): Boolean {
        val hit = resolveHit(mouseX, mouseY) ?: run {
            focusChain.request(null)
            return super.mouseClicked(mouseX, mouseY, button)
        }

        focusChain.request(hit.interaction.takeIf { it.focusable() })
        val handled = hit.interaction.safeInvoke("onClick") {
            onClick(hit.localX, hit.localY, button)
        } ?: false

        // Remember where the pressed interaction's origin is on screen, so drags can keep reporting
        // local coordinates for it even after the cursor leaves its bounds.
        pressed = Pressed(hit.interaction, mouseX - hit.localX, mouseY - hit.localY, button)

        return handled || super.mouseClicked(mouseX, mouseY, button)
    }

    override fun mouseDragged(mouseX: Double, mouseY: Double, button: Int, dragX: Double, dragY: Double): Boolean {
        val captured = pressed?.takeIf { it.button == button }
            ?: return super.mouseDragged(mouseX, mouseY, button, dragX, dragY)

        val handled = captured.interaction.safeInvoke("onDrag") {
            onDrag(mouseX - captured.originX, mouseY - captured.originY, button)
        } ?: false

        return handled || super.mouseDragged(mouseX, mouseY, button, dragX, dragY)
    }

    override fun mouseReleased(mouseX: Double, mouseY: Double, button: Int): Boolean {
        val captured = pressed?.takeIf { it.button == button }
            ?: return super.mouseReleased(mouseX, mouseY, button)
        pressed = null

        captured.interaction.safeInvoke("onRelease") {
            onRelease(mouseX - captured.originX, mouseY - captured.originY, button)
        }
        return super.mouseReleased(mouseX, mouseY, button)
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, delta: Double): Boolean {
        val hit = resolveHit(mouseX, mouseY) ?: return super.mouseScrolled(mouseX, mouseY, delta)

        val handled = hit.interaction.safeInvoke("onScroll") {
            onScroll(hit.localX, hit.localY, delta)
        } ?: false

        return handled || super.mouseScrolled(mouseX, mouseY, delta)
    }

    override fun keyPressed(keyCode: Int, scanCode: Int, modifiers: Int): Boolean {
        val focused = focusChain.focused ?: return super.keyPressed(keyCode, scanCode, modifiers)

        val handled = focused.safeInvoke("onKeyPressed") {
            onKeyPressed(keyCode, scanCode, modifiers)
        } ?: false

        return handled || super.keyPressed(keyCode, scanCode, modifiers)
    }

    override fun keyReleased(keyCode: Int, scanCode: Int, modifiers: Int): Boolean {
        val focused = focusChain.focused ?: return super.keyReleased(keyCode, scanCode, modifiers)

        val handled = focused.safeInvoke("onKeyReleased") {
            onKeyReleased(keyCode, scanCode, modifiers)
        } ?: false

        return handled || super.keyReleased(keyCode, scanCode, modifiers)
    }

    override fun charTyped(codePoint: Char, modifiers: Int): Boolean {
        val focused = focusChain.focused ?: return super.charTyped(codePoint, modifiers)

        val handled = focused.safeInvoke("onCharTyped") {
            onCharTyped(codePoint, modifiers)
        } ?: false

        return handled || super.charTyped(codePoint, modifiers)
    }

    /**
     * Lines are split on `\n`, and each one is wrapped to half the screen width (as vanilla does).
     */
    private fun renderTooltipText(poseStack: PoseStack, text: String, mouseX: Int, mouseY: Int) {
        val lines = text.lines().flatMap { font.split(Component.literal(it), width / 2) }
        if (lines.isNotEmpty()) renderTooltip(poseStack, lines, mouseX, mouseY)
    }

    private fun dispatchHover(hit: InteractionElementVisitor.HitResult?) {
        val current = hit?.interaction
        if (current === hovered) return

        hovered?.safeInvoke("onMouseLeave") { onMouseLeave() }
        hovered = current

        if (hit != null && current != null) {
            current.safeInvoke("onMouseEnter") {
                onMouseEnter(hit.localX, hit.localY)
            }
        }
    }

    override fun isPauseScreen(): Boolean = false

    private class FocusChain {
        var focused: Interaction? = null
            private set

        fun request(target: Interaction?) {
            if (target === focused) return
            focused?.safeInvoke("onLoseFocus") { onLoseFocus() }
            focused = target
            target?.safeInvoke("onFocusGained") { onFocusGained() }
        }
    }
}

/**
 * Invokes a script-assigned handler, catching any exception it throws instead of letting the screen
 * crash.
 *
 * Deliberately does *not* reset the handler to a no-op after a throw : a [be.bluexin.mcui.themes.elements.RepetitionGroup]
 * visits the same shared [Interaction] instance once per loop iteration, so disarming it here would
 * silently break every other iteration's handler for one iteration's bug, not just the one that failed.
 *
 * Known limitation : the luaj-ksp-generated Lua->Kotlin function wrapper invokes the Lua closure
 * directly, bypassing [be.bluexin.mcui.themes.scripting.LuaJManager]'s per-invocation instruction
 * limit hook - a handler with a runaway loop can still hang the client. This only guards against
 * thrown exceptions (the common failure mode), not infinite loops.
 */
private inline fun <T> Interaction.safeInvoke(what: String, call: Interaction.() -> T): T? =
    try {
        call()
    } catch (e: Throwable) {
        Constants.LOG.error(
            "Handler '$what' on interaction '$id' threw : ${LuaSourceMaps.translate(e.message ?: e.toString())}",
            e
        )
        null
    }
