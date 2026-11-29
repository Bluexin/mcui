import type {CDouble, CInt, CString, CValue} from "@mcui/types/support";
import type {FragmentReference} from "@mcui/types/generated/FragmentReference";
import type {Group} from "@mcui/types/generated/Group";
import {
    argToVariable,
    attachFragment,
    bindHover,
    fromArg,
    requireInteraction,
    setTooltip,
    typedStaticValue,
    type Value
} from "./widget_lib";

export interface DropdownOption {
    key: string;
    labelLocalization?: CValue;
    tooltipLocalization?: CValue;
    variables?: Record<string, CValue>;
}

export interface DropdownArgs {
    currentValue?: CValue;
    key?: string;
    xPos?: CDouble;
    yPos?: CDouble;
    width?: CInt;
    label?: CString;
    tooltip?: Value | CValue;
    setValue?: (newValue: CValue) => void;
    variables?: Record<string, CValue>;
    options: DropdownOption[];
}

export interface Dropdown {
    ref: FragmentReference;

    /** Pushes a fresh `currentValue` without going through `setValue` - for a caller to resync the
     *  dropdown's displayed value after the underlying setting changed some other way. */
    reloadValue(newValue: CValue): void;
}

function loadDropdown(parent: Group, args: DropdownArgs): FragmentReference {
    const label = args.label !== undefined
        ? fromArg(args.label, 'STRING')
        : typedStaticValue(`format("mcui.${args.key}.label")`, 'STRING', true)
    const variables: Record<string, CValue> = {
        label,
        ...argToVariable(args.currentValue, 'currentValue', 'STRING'),
        ...argToVariable(args.xPos, 'xPos', 'DOUBLE'),
        ...argToVariable(args.yPos, 'yPos', 'DOUBLE'),
        ...argToVariable(args.width, 'initialWidth', 'INT'),
        ...args.variables
    };

    const dropdown = attachFragment(parent, "mcui.hex2:choice_dropdown", variables)
    bindHover(dropdown)
    setTooltip(dropdown.group, args.tooltip)
    requireInteraction(dropdown.group).onClick = () => {
        const isOpen = dropdown.getVariable('isOpen')?.expression === 'true'
        dropdown.setVariable('isOpen', typedStaticValue(!isOpen))
        return true
    }
    // Clicking a focusable interaction already requests focus for it (InteractionScreen.mouseClicked),
    // so there's no separate "request focus" call needed here - just react to losing it.
    requireInteraction(dropdown.group).onLoseFocus = () => {
        dropdown.setVariable('isOpen', typedStaticValue(false))
    }
    return dropdown
}

function loadDropdownOption(parent: Group, args: DropdownOption, index: number, currentValue: CValue | undefined, onSelect: (value: CValue) => void): FragmentReference {
    const variables: Record<string, CValue> = {
        ...argToVariable(currentValue, 'currentValue', 'STRING'),
        thisValue: typedStaticValue(args.key, 'STRING'),
        yPos: typedStaticValue(index * 16),
        ...(args.labelLocalization !== undefined ? {translateValue: args.labelLocalization} : {}),
        ...(args.tooltipLocalization !== undefined ? {valueTooltip: args.tooltipLocalization} : {}),
        ...args.variables
    };

    const option = attachFragment(parent, "mcui.hex2:choice_option", variables)
    bindHover(option)
    requireInteraction(option.group).onClick = () => {
        onSelect(typedStaticValue(args.key, 'STRING'))
        return true
    }
    return option
}

export function createDropdown(parent: Group, args: DropdownArgs): Dropdown {
    const dropdown = loadDropdown(parent, args)

    const selectValue = (newValue: CValue) => {
        dropdown.setVariable('isOpen', typedStaticValue(false))
        dropdown.setVariable('currentValue', newValue)
        options.forEach(o => o.setVariable('currentValue', newValue))
        args.setValue?.(newValue)
    }

    const content = dropdown.group.findById('content') as unknown as Group
    const options: FragmentReference[] = args.options.map((option, index) =>
        loadDropdownOption(content, option, index, args.currentValue, selectValue))

    return {
        ref: dropdown,
        reloadValue: (newValue) => {
            dropdown.setVariable('currentValue', newValue)
            options.forEach(o => o.setVariable('currentValue', newValue))
        },
    }
}
