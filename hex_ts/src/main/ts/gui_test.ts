import type {Element} from "@mcui/types/generated/Element";
import type {FragmentReference} from "@mcui/types/generated/FragmentReference";
import type {Group} from "@mcui/types/generated/Group";
import {addBackButton, addMenu, addMenuPage} from "./menu_support";
import {loadExpandingButton, resourceLocation, typedStaticValue} from "./widget_lib";

const buttons: FragmentReference[] = []

const colourMask = ' & 0xAFAFAFFF'

const colourButtons = (colour: string) => {
    buttons.forEach(button => {
        button.setVariable('colour', typedStaticValue(`(int) ${colour}`, 'INT'))
        button.setVariable('hoverColour', typedStaticValue(`(int) ${colour} ${colourMask}`, 'INT'))
    })
}

// A plain `function` expression, not an arrow - arrows can't declare `this`, and this needs an
// explicit `this: void` or TSTL compiles it expecting a Lua self parameter (since it can't otherwise
// tell this callback is invoked directly from Kotlin, not through a Lua method call).
theme.registerScreen(resourceLocation('mcui:tstestgui'), function (this: void, root: Element) {
    // The screen's own root is itself just a Fragment with no `<expect>`ed variables - there's no
    // dedicated "widget" concept any more, so it's spliced into like any other Group.
    const group = root as unknown as Group

    const menu = addMenu(group)
    const page1 = addMenuPage(menu, 'p1')
    const page2 = addMenuPage(menu, 'p2', 'p1')

    buttons.push(loadExpandingButton(page1.content, "Orange button", (xPos, yPos, mb) => {
        print("Hit Orange with " + mb)
        colourButtons('0xDEA51FFFL')
        return true
    }, 12, -30))

    buttons.push(loadExpandingButton(page1.content, "Pink button", (xPos, yPos, mb) => {
        print("Hit Pink with " + mb)
        colourButtons('0xDE1FBAFFL')
        return true
    }, 0, -10))

    buttons.push(loadExpandingButton(page1.content, "Blue button", (xPos, yPos, mb) => {
        print("Hit Blue with " + mb)
        colourButtons('0x1F85DEFFL')
        return true
    }, 12, 10))

    loadExpandingButton(page1.content, "Page 2", () => {
        menu.open('p2')
        return true
    }, 0, 30)

    // TODO : dropdownSupport

    addBackButton(page2, {
        xPos: 50, yPos: 70
    })

    menu.open('p1')
})
