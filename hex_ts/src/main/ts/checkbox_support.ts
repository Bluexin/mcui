import type {CDouble, CInt, CString, CValue} from "@mcui/types/support";
import type {FragmentReference} from "@mcui/types/generated/FragmentReference";
import type {Group} from "@mcui/types/generated/Group";
import {argToVariable, attachFragment, bindHover, requireInteraction, setTooltip, type Value} from "./widget_lib";

export interface CheckboxArgs {
    currentValue?: CValue;
    xPos?: CDouble;
    yPos?: CDouble;
    width?: CInt;
    label?: CString;
    tooltip?: Value | CValue;
    /** Receives the checkbox's own FragmentReference, to update `currentValue` after toggling. */
    onClick?: (checkbox: FragmentReference) => boolean;
    variables?: Record<string, CValue>;
}

export function createCheckbox(parent: Group, args: CheckboxArgs): FragmentReference {
    const variables: Record<string, CValue> = {
        ...argToVariable(args.label, 'label', 'STRING'),
        ...argToVariable(args.currentValue, 'currentValue', 'BOOLEAN'),
        ...argToVariable(args.xPos, 'xPos', 'DOUBLE'),
        ...argToVariable(args.yPos, 'yPos', 'DOUBLE'),
        ...argToVariable(args.width, 'initialWidth', 'INT'),
        ...args.variables
    };

    const checkbox = attachFragment(parent, "mcui.hex2:checkbox_button", variables)
    bindHover(checkbox)
    setTooltip(checkbox.group, args.tooltip)
    if (args.onClick) {
        const onClick = args.onClick
        requireInteraction(checkbox.group).onClick = () => onClick(checkbox)
    }
    return checkbox
}
