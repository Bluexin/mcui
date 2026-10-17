package be.bluexin.mcui.themes.elements

import be.bluexin.mcui.Constants

/**
 * Structural, one-time walk building an id -> [Element] index for the subtree rooted at [this],
 * used to back [Group.findById]/[Hud.findById]/[FragmentReference.findById].
 *
 * Ids only need to be unique within the **subtree** being indexed, not across the whole screen - each
 * [Group]/[Hud]/[FragmentReference] lazily computes its own independent index over just its own
 * children, so two different screens (or two unrelated subtrees within one screen) may reuse the
 * same id with no conflict. This is what makes reusable components safe to reuse: a "Card" built as
 * a [Fragment] can use short, fixed internal ids (`"confirmButton"`) in its own template, and each
 * [FragmentReference] instantiating it indexes those ids independently.
 */
internal fun Element.indexById(): Map<String, Element> {
    val out = LinkedHashMap<String, Element>()

    fun visit(element: Element) {
        element.interaction?.id?.let { id ->
            if (out.putIfAbsent(id, element) != null) {
                Constants.LOG.warn("Duplicate interaction id '$id' within this root ; the first one wins")
            }
        }
        when (element) {
            is Group -> element.children.forEach(::visit)
            is RepetitionGroup -> element.children.forEach(::visit)
            is FragmentReference -> visit(element.group)
            is Hud -> element.parts.values.forEach(::visit)
            else -> Unit
        }
    }

    visit(this)
    return out
}
