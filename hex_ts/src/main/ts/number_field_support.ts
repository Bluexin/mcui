import type {CDouble, CInt, CString, CValue} from "@mcui/types/support";
import type {FragmentReference} from "@mcui/types/generated/FragmentReference";
import type {Group} from "@mcui/types/generated/Group";
import {
    argToVariable,
    attachFragment,
    bindHover,
    requireInteraction,
    setTooltip,
    typedFrameValue,
    typedStaticValue,
    type Value
} from "./widget_lib";

// GLFW key codes
const KEY_ESCAPE = 256
const KEY_ENTER = 257
const KEY_BACKSPACE = 259
/** GLFW modifier bit for Ctrl. */
const MOD_CONTROL = 2
const KEY_DELETE = 261
const KEY_RIGHT = 262
const KEY_LEFT = 263
const KEY_HOME = 268
const KEY_END = 269
const KEY_KP_ENTER = 335

/** Horizontal inset of the fragment's middle part, matching number_field.xml (the left/right caps are 6px). */
const CAP_WIDTH = 6

/** How far (in px) the cursor must move after pressing before it counts as a slider drag rather than a click. */
const DRAG_THRESHOLD = 3

export interface NumberFieldArgs {
    xPos?: CDouble;
    yPos?: CDouble;
    width?: CInt;
    label?: CString;
    tooltip?: Value | CValue;
    /** Reads the setting's current value (for starting an edit / scrolling). */
    getValue: () => number;
    /**
     * Jel expression evaluating to the setting's current value (eg `settings.int("ns", "key")`). Rendering
     * is driven off this each frame whenever not editing, so external changes to the setting show up.
     */
    valueExpression: string;
    /** Whole numbers only : disallows `.` while typing, and rounds slider/typed values. */
    integer?: boolean;
    min?: number;
    max?: number;
    /** Called with the new, already clamped (and for [integer], rounded) value. */
    setValue: (newValue: number) => void;
    variables?: Record<string, CValue>;
}

export interface NumberField {
    ref: FragmentReference;
}

function formatNumber(value: number, integer: boolean): string {
    if (integer) return `${Math.floor(value + 0.5)}`
    const rounded = Math.floor(value * 100 + 0.5) / 100
    const text = `${rounded}`
    return text.includes('.') ? text : `${text}.0`
}

/**
 * Creates a numeric setting field. A click (press and release without moving) starts keyboard entry,
 * with a movable caret (arrows, home/end, backspace/delete). For a field bounded on both sides, pressing
 * and dragging slides the value from the cursor position instead. Typing a digit without clicking first
 * also starts a fresh entry. Enter or clicking away commits an entry, Escape cancels it.
 */
export function createNumberField(parent: Group, args: NumberFieldArgs): NumberField {
    const integer = args.integer ?? false
    const hasMin = args.min !== undefined
    const hasMax = args.max !== undefined
    const bounded = hasMin && hasMax
    const min = args.min ?? 0
    const max = args.max ?? 0

    let editing = false
    let buffer = ''
    let caret = 0
    let pressX = 0
    let dragging = false

    const clamp = (v: number): number => {
        if (integer) v = Math.floor(v + 0.5)
        if (hasMin && v < min) v = min
        if (hasMax && v > max) v = max
        return v
    }

    const variables: Record<string, CValue> = {
        ...argToVariable(args.label, 'label', 'STRING'),
        ...argToVariable(args.xPos, 'xPos', 'DOUBLE'),
        ...argToVariable(args.yPos, 'yPos', 'DOUBLE'),
        ...argToVariable(args.width, 'initialWidth', 'INT'),
        shownValue: typedFrameValue(`"" + ${args.valueExpression}`, 'STRING', true),
        hasSlider: typedStaticValue(bounded, 'BOOLEAN'),
        ...(bounded && max > min ? {
            fraction: typedFrameValue(`(${args.valueExpression} - (${min})) / (${max} - (${min}) + 0.0)`, 'DOUBLE'),
        } : {}),
        ...args.variables
    }
    const field = attachFragment(parent, "mcui.hex2:number_field", variables)
    bindHover(field)
    setTooltip(field.group, args.tooltip)

    const width = (): number => {
        const w = field.getVariable('initialWidth')?.expression
        return w !== undefined ? Number(w) : 80
    }

    const refresh = () => {
        field.setVariable('editText', typedStaticValue(`${buffer.substring(0, caret)}|${buffer.substring(caret)}`, 'STRING'))
        field.setVariable('isEditing', typedStaticValue(editing))
    }

    const setCurrent = (v: number) => {
        args.setValue(clamp(v))
        refresh()
    }

    const startEditing = (initial: string) => {
        editing = true
        buffer = initial
        caret = initial.length
        refresh()
    }

    const commit = () => {
        if (!editing) return
        editing = false
        const parsed = buffer.length > 0 && buffer !== '-' && buffer !== '.' ? Number(buffer) : undefined
        if (parsed !== undefined && !isNaN(parsed)) setCurrent(parsed)
        else refresh()
    }

    const cancel = () => {
        if (!editing) return
        editing = false
        refresh()
    }

    const fromCursor = (x: number) => {
        const t = Math.min(1, Math.max(0, (x - CAP_WIDTH) / (width() - CAP_WIDTH * 2)))
        const raw = min + t * (max - min)
        // Doubles snap to 2 decimals to match what's displayed ; ints get rounded by clamp().
        setCurrent(integer ? raw : Math.floor(raw * 100 + 0.5) / 100)
    }

    const interaction = requireInteraction(field.group)
    interaction.onClick = (x) => {
        pressX = x
        dragging = false
        return true
    }
    if (bounded) interaction.onDrag = (x) => {
        if (!dragging && Math.abs(x - pressX) < DRAG_THRESHOLD) return true
        if (!dragging) {
            // Starting a slide abandons any keyboard entry in progress.
            dragging = true
            editing = false
        }
        fromCursor(x)
        return true
    }
    interaction.onRelease = () => {
        if (!dragging && !editing) startEditing(formatNumber(args.getValue(), integer))
        dragging = false
    }
    interaction.onScroll = (_x, _y, delta) => {
        const step = integer ? 1 : (bounded ? (max - min) / 100 : 1)
        setCurrent(args.getValue() + (delta > 0 ? step : -step))
        return true
    }
    interaction.onCharTyped = (codePoint) => {
        const isDigit = codePoint >= '0' && codePoint <= '9'
        const isMinus = codePoint === '-' && !(hasMin && min >= 0)
        const isDot = codePoint === '.' && !integer
        if (!isDigit && !isMinus && !isDot) return false
        if (!editing) startEditing('')
        // Only one `.`, and `-` only as the first character
        if (isDot && buffer.includes('.')) return true
        if (isMinus && (caret > 0 || buffer.startsWith('-'))) return true
        buffer = buffer.substring(0, caret) + codePoint + buffer.substring(caret)
        caret += 1
        refresh()
        return true
    }
    interaction.onKeyPressed = (keyCode, _scanCode, modifiers) => {
        if (keyCode === KEY_ENTER || keyCode === KEY_KP_ENTER) {
            if (!editing) return false
            commit()
            return true
        }
        if (keyCode === KEY_ESCAPE) {
            // Not editing : let the screen handle it (close / back).
            if (!editing) return false
            cancel()
            return true
        }
        if (keyCode === KEY_BACKSPACE || keyCode === KEY_DELETE) {
            if (!editing) startEditing(formatNumber(args.getValue(), integer))
            if (keyCode === KEY_BACKSPACE && caret > 0) {
                // Ctrl : clear back to just after the previous `.` (or the start) ; if the caret is
                // right after a `.`, that dot alone goes, so repeating walks back through the number.
                let from = caret - 1
                if ((modifiers & MOD_CONTROL) !== 0) {
                    const before = buffer.substring(0, caret)
                    const [kept] = string.gsub(before, "[^.]*$", "")
                    // Nothing stripped means the caret is right after a `.` : only that dot goes.
                    if (kept.length < before.length) from = kept.length
                }
                buffer = buffer.substring(0, from) + buffer.substring(caret)
                caret = from
            } else if (keyCode === KEY_DELETE) {
                buffer = buffer.substring(0, caret) + buffer.substring(caret + 1)
            }
            refresh()
            return true
        }
        if (editing && (keyCode === KEY_LEFT || keyCode === KEY_RIGHT || keyCode === KEY_HOME || keyCode === KEY_END)) {
            if (keyCode === KEY_LEFT) caret = Math.max(0, caret - 1)
            else if (keyCode === KEY_RIGHT) caret = Math.min(buffer.length, caret + 1)
            else if (keyCode === KEY_HOME) caret = 0
            else caret = buffer.length
            refresh()
            return true
        }
        return false
    }
    interaction.onLoseFocus = commit

    return {ref: field}
}
