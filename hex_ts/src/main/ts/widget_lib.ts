import type {CDouble, CInt, CString, CValue, JelType, LKResourceLocation, TypeSpecificCValue} from "@mcui/types/support"
import type {FragmentReference} from "@mcui/types/generated/FragmentReference"
import type {Group} from "@mcui/types/generated/Group"
import type {Element} from "@mcui/types/generated/Element"
import type {Interaction} from "@mcui/types/generated/Interaction"

export type Value = string | number | boolean

export function staticValue(value: Value): TypeSpecificCValue & { cache: 'STATIC' } {
    if (typeof value === 'string') {
        value = `"${value}"`
    } else {
        value = value.toString()
    }
    return {
        expression: value,
        cache: 'STATIC'
    }
}

export function typedStaticValue<JTYPE extends JelType>(
    value: Value,
    jtype?: JTYPE,
    nowrap?: boolean
): CValue & { type: JTYPE, cache: 'STATIC' } {
    if (!jtype) {
        switch (typeof value) {
            // Casting as in this case JTYPE can not be more strict
            case 'string':
                jtype = "STRING" as JTYPE
                break
            case 'boolean':
                jtype = "BOOLEAN" as JTYPE
                break
            case 'number':
                jtype = "DOUBLE" as JTYPE
                break
            default:
                return error(`Unhandled type ${typeof value}`)
        }
    }
    if (typeof value !== 'string') {
        value = value.toString()
    }
    if (jtype === 'STRING' && !nowrap) {
        value = `"${value}"`
    }
    return {
        expression: value,
        cache: 'STATIC',
        type: jtype
    }
}

export function typedFrameValue<JTYPE extends JelType>(
    value: Value,
    jtype?: JTYPE,
    nowrap?: boolean
): CValue & { type: JTYPE, cache: 'PER_FRAME' } {
    return {
        ...typedStaticValue(value, jtype, nowrap),
        cache: 'PER_FRAME'
    }
}

export function fromArg(
    arg: Value | CValue,
    valueType: JelType,
    defaultValue: (value: Value, type: JelType, nowrap: boolean) => CValue = typedStaticValue,
): CValue {
    if (typeof arg === 'object') {
        return arg as CValue
    } else {
        return defaultValue(arg as Value, valueType, false)
    }
}

export function argToVariable<OUT>(
    source: Value | CValue | undefined,
    key: keyof OUT,
    valueType: JelType,
): OUT | {} {
    return (source !== undefined ? {[key]: fromArg(source, valueType)} : {})
}

/**
 * `ThemeApi.loadFragment`/`registerScreen` take a real `LKResourceLocation` (a `net.minecraft.resources.ResourceLocation`
 * under the hood), not a bare string - this builds one from a `"namespace:path"` string.
 */
export function resourceLocation(id: string): LKResourceLocation {
    const sep = id.indexOf(':')
    const namespace = sep >= 0 ? id.substring(0, sep) : 'minecraft'
    const path = sep >= 0 ? id.substring(sep + 1) : id
    return {namespace, path, string: id}
}

/**
 * Loads [fragmentId] with [variables] and attaches the result to [parent] - the replacement for the
 * old "load a standalone widget by id" helper, now that there's no separate Widget concept : every
 * reusable sub-tree is a [be.bluexin.mcui.themes.elements.Fragment], loaded via `theme.loadFragment`
 * and spliced in manually via `Group.addChild` (it's no longer attached automatically).
 */
export function attachFragment(parent: Group, fragmentId: string, variables: Record<string, CValue> = {}): FragmentReference {
    const loaded = theme.loadFragment(resourceLocation(fragmentId), variables) as unknown as FragmentReference | undefined
    if (!loaded) {
        return error(`Unable to load fragment ${fragmentId}`)
    }
    parent.addChild(loaded)
    return loaded
}

/** Returns the group's interaction, failing loudly if it has none. */
export function requireInteraction(group: Element | null): Interaction {
    const interaction = group?.interaction
    if (!interaction) return error(`Element has no interaction`)
    return interaction
}

/** Finds a child by id, failing loudly if missing. */
export function requireById(group: Group, id: string): Element {
    const found = group.findById(id)
    if (!found) return error(`No element with id ${id}`)
    return found
}

/**
 * Wires the hover-state visuals every button fragment (label_button, icon_button_expanding_label, ...)
 * drives off its own `isHovered` <expect>ed variable - replacement for their old inline `<onMouseOver>`
 * blocks, which assigned that same variable imperatively.
 */
export function bindHover(fragment: FragmentReference): void {
    bindNamedHover(fragment, undefined, 'isHovered')
}

/**
 * Same as [bindHover], but for a fragment with several interactive parts : binds hover on the child
 * element [id] (found via `findById`) to the fragment's [variable]. Without an [id], the fragment's
 * own group interaction is used.
 */
export function bindNamedHover(fragment: FragmentReference, id: string | undefined, variable: string): void {
    const interaction = requireInteraction(id === undefined ? fragment.group : requireById(fragment.group, id))
    interaction.onMouseEnter = () => fragment.setVariable(variable, typedStaticValue(true))
    interaction.onMouseLeave = () => fragment.setVariable(variable, typedStaticValue(false))
}

/**
 * Sets [tooltip] on [group]'s interaction. Lines are separated by `\n` ; a tooltip evaluating to a
 * blank string is not shown. A plain string is taken as a literal, a CValue as an expression.
 */
export function setTooltip(group: Element | null, tooltip: Value | CValue | undefined): void {
    if (tooltip === undefined) return
    requireInteraction(group).tooltip = fromArg(tooltip, 'STRING') as CString
}

/** Arguments for button configuration */
export interface ButtonArgs {
    xPos?: CDouble;
    yPos?: CDouble;
    width?: CInt;
    label?: CString;
    tooltip?: Value | CValue;
    onClick?: Interaction['onClick'];
    variables?: Record<string, CValue>;
}

export function loadButton(parent: Group, args: ButtonArgs): FragmentReference {
    const variables: Record<string, CValue> = {
        ...argToVariable(args.label, 'text', 'STRING'),
        ...argToVariable(args.xPos, 'xPos', 'DOUBLE'),
        ...argToVariable(args.yPos, 'yPos', 'DOUBLE'),
        ...argToVariable(args.width, 'initialWidth', 'INT'),
        ...args.variables
    };

    const button = attachFragment(parent, "mcui.hex2:label_button", variables)
    bindHover(button)
    setTooltip(button.group, args.tooltip)
    if (args.onClick) {
        requireInteraction(button.group).onClick = args.onClick
    }
    return button
}

export function loadExpandingButton(
    parent: Group,
    text: string,
    onClick: Interaction['onClick'],
    x: number,
    y: number
): FragmentReference {
    const button = attachFragment(parent, "mcui.hex2:icon_button_expanding_label", {
        text: typedStaticValue(text, 'STRING'),
        xPos: typedStaticValue(x),
        yPos: typedStaticValue(y)
    })
    bindHover(button)
    requireInteraction(button.group).onClick = onClick
    return button
}

export interface CancelApplyArgs {
    onCancel: Interaction['onClick'];
    onApply: Interaction['onClick'];
}

export function loadCancelApplyButtons(parent: Group, args: CancelApplyArgs): FragmentReference {
    const buttons = attachFragment(parent, "mcui.hex2:cancel_apply_buttons", {
        yPos: typedStaticValue(-10)
    })
    bindNamedHover(buttons, 'cancel', 'isCancelHovered')
    bindNamedHover(buttons, 'apply', 'isApplyHovered')
    requireInteraction(requireById(buttons.group, 'cancel')).onClick = args.onCancel
    requireInteraction(requireById(buttons.group, 'apply')).onClick = args.onApply
    return buttons
}
