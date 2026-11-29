import type {FragmentReference} from "@mcui/types/generated/FragmentReference";
import type {Group} from "@mcui/types/generated/Group";
import {attachFragment, type ButtonArgs, loadButton, typedStaticValue} from "./widget_lib";

export interface Menu {
    ref: FragmentReference;

    open(pageKey: string): boolean;
}

/**
 * Adds a paged menu to the given parent group
 */
export function addMenu(parent: Group): Menu {
    const ref = attachFragment(parent, "mcui.hex2:menu_parent")

    const menu: Menu = {
        ref,
        open: (pageKey) => {
            const trimmedPageKey = pageKey.replaceAll('"', '');
            ref.group.children.forEach(childElement => {
                // Every child here was attached via addMenuPage/attachFragment, so this is always a
                // FragmentReference wrapping a "menu_page" fragment.
                const child = childElement as unknown as FragmentReference;
                if (child.group.renderState.name === 'menu_page') {
                    const childKey = (child.getVariable('pageKey')?.expression ?? '').replaceAll('"', '');
                    child.setVariable('isOpen', typedStaticValue(childKey === trimmedPageKey));
                }
            })
            return true;
        }
    }

    return menu
}

export interface MenuPage {
    ref: FragmentReference;
    /** The page's recentred content area (see menu_page.xml's "content" sub-group) - attach into this, not `ref.group`, or children won't get the screen-centering offset. */
    content: Group;

    close(): boolean;
}

/**
 * Adds a page to the menu
 */
export function addMenuPage(menu: Menu, key: string, parentKey?: string): MenuPage {
    const ref = attachFragment(menu.ref.group, "mcui.hex2:menu_page", {
        pageKey: typedStaticValue(key, "STRING"),
        parentPageKey: typedStaticValue(parentKey || '', "STRING"),
    })
    return {
        ref,
        content: ref.group.findById('content') as unknown as Group,
        close: () => menu.open(parentKey ?? '')
    }
}

/**
 * Adds a button to navigate to the parent page
 */
export function addBackButton(page: MenuPage, args?: Partial<ButtonArgs>): void {
    loadButton(
        page.content,
        {
            yPos: -10,
            width: 160,
            label: typedStaticValue('format("mcui.screen.back")', 'STRING', true),
            onClick: () => page.close(),
            ...(args ?? {})
        }
    );
}

/**
 * Adds a button to navigate to another page
 */
export function addButtonToPage(
    menu: Menu,
    onPageContent: Group,
    toPage: string,
    label?: ((id: string) => string) | null,
    args?: Partial<ButtonArgs>
): void {
    loadButton(
        onPageContent,
        {
            // nowrap: `label`, when given, returns a JEL expression (e.g. `format("...")`) to
            // evaluate, not a literal string to quote - same as addBackButton's label below.
            label: typedStaticValue(
                (label ? label(toPage) : toPage),
                "STRING",
                label != null
            ),
            xPos: -80,
            width: 160,
            onClick: () => menu.open(toPage),
            ...(args ?? {})
        }
    );
}
