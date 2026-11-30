import type {BooleanSetting} from "@mcui/types/generated/BooleanSetting";
import type {ChoiceSetting} from "@mcui/types/generated/ChoiceSetting";
import type {Element} from "@mcui/types/generated/Element";
import type {DoubleSetting} from "@mcui/types/generated/DoubleSetting";
import type {Group} from "@mcui/types/generated/Group";
import type {IntSetting} from "@mcui/types/generated/IntSetting";
import type {Setting} from "@mcui/types/generated/Setting";
import type {CValue, LKResourceLocation} from "@mcui/types/support";
import {createCheckbox} from "./checkbox_support";
import {createDropdown, type Dropdown} from "./choice_dropdown_support";
import {createNumberField} from "./number_field_support";
import {addBackButton, addButtonToPage, addMenu, addMenuPage, type Menu, type MenuPage} from "./menu_support";
import {
    loadButton,
    loadCancelApplyButtons,
    resourceLocation,
    typedFrameValue,
    typedStaticValue,
    type Value
} from "./widget_lib";

function settingTooltip(setting: Setting): Value | CValue | undefined {
    return setting.commentKey
        ? typedStaticValue(`format("${setting.commentKey}")`, 'STRING', true)
        : setting.comment ?? undefined
}

function settingsTabName(id: string): string {
    return `format("mcui.screen.settings.theme", format("mcui.theme.${id.replaceAll(':', '.')}.name"))`
}

function settingsCategoryName(id: string): string {
    return `format("mcui.screen.settings.${id.replaceAll(':', '.')}")`
}

function getOrCreate<K, V>(map: Map<K, V>, key: K, create: () => V): V {
    let value = map.get(key)
    if (value === undefined) {
        value = create()
        map.set(key, value)
    }
    return value
}

interface ThemeDropdownEntry {
    screenId: LKResourceLocation;
    dropdown: Dropdown;
}

function addThemeSettings(parent: Group, changes: Map<string, string>): ThemeDropdownEntry[] {
    return settings.allScreenIds().map((screenId, index) => {
        const screenLocalKey = `${screenId.namespace}.screen.${screenId.path}`
        const currentValue = settings.getScreenConfiguration(screenId)

        const dropdown = createDropdown(parent, {
            currentValue: typedStaticValue(`mcui.theme.${currentValue ? currentValue.string : 'none'}`),
            key: screenLocalKey,
            label: typedStaticValue(`format("${screenLocalKey}.name")`, 'STRING', true),
            yPos: index * 20 + 10,
            width: 160,
            options: settings.getThemesImplementingScreenId(screenId).map(it => {
                const i18nKey = `mcui.theme.${it.string}`
                return {
                    key: i18nKey,
                    variables: {initialWidth: typedStaticValue(80, 'INT')}
                }
            }),
            setValue: (newValue) => {
                const themeId = newValue.expression.replace('mcui.theme.', '').replaceAll('"', '')
                changes.set(screenId.string, themeId)
            },
        })

        return {screenId, dropdown}
    })
}

function addThemeSelectionPageContent(themeSelectionPage: MenuPage): void {
    const changes = new Map<string, string>()
    const content = themeSelectionPage.content

    loadCancelApplyButtons(content, {
        onCancel: () => {
            themeSelectionPage.close()
            if (changes.size > 0) {
                changes.clear()
                entries.forEach(({screenId, dropdown}) => {
                    const newValue = settings.getScreenConfiguration(screenId)
                    dropdown.reloadValue(typedStaticValue(`mcui.theme.${newValue ? newValue.string : 'none'}`))
                })
            }
            return true
        },
        onApply: () => {
            themeSelectionPage.close()
            changes.forEach((themeId, screenIdString) => settings.setScreenConfiguration(screenIdString, themeId))
            changes.clear()
            return true
        },
    })
    const entries = addThemeSettings(content, changes)
}

function booleanSettingButton(parent: Group, setting: BooleanSetting, index: number): void {
    const screenLocalKey = `mcui.theme.${setting.namespace.string}.setting.${setting.key.string}.name`.replaceAll(':', '/')
    const fullLabel = `formatOr("${screenLocalKey}", "${setting.key.path}")`

    createCheckbox(parent, {
        yPos: index * 20 + 10,
        width: 160,
        label: typedFrameValue(fullLabel, 'STRING', true),
        tooltip: settingTooltip(setting),
        currentValue: typedFrameValue(`settings.boolean("${setting.namespace.string}", "${setting.key.string}")`, 'BOOLEAN'),
        onClick: (checkbox) => {
            const newVal = !setting.getValue()
            setting.setValue(newVal)
            checkbox.setVariable('currentValue', typedStaticValue(newVal))
            return true
        },
    })
}

function choiceSettingButton(parent: Group, setting: ChoiceSetting, index: number): void {
    const screenLocalKey = `mcui.theme.${setting.namespace.string}.setting.${setting.key.string}`.replaceAll(':', '/')

    createDropdown(parent, {
        currentValue: typedFrameValue(`settings.string("${setting.namespace.string}", "${setting.key.string}")`, 'STRING', true),
        key: screenLocalKey,
        label: typedStaticValue(`format("${screenLocalKey}.name")`, 'STRING', true),
        tooltip: settingTooltip(setting),
        yPos: index * 20 + 10,
        width: 160,
        options: setting.values.map(it => ({
            key: it,
            variables: {
                initialWidth: typedStaticValue(80, 'INT'),
                translateValue: typedFrameValue(`format("${screenLocalKey}" + "/" + thisValue + ".name")`, 'STRING', true),
            },
        })),
        setValue: (newValue) => setting.setValue(newValue.expression.replaceAll('"', '')),
        variables: {
            translateValue: typedFrameValue(`format("${screenLocalKey}" + "/" + currentValue + ".name")`, 'STRING', true),
        },
    })
}

function numberSettingField(
    parent: Group,
    setting: IntSetting | DoubleSetting,
    integer: boolean,
    index: number
): void {
    const screenLocalKey = `mcui.theme.${setting.namespace.string}.setting.${setting.key.string}.name`.replaceAll(':', '/')

    createNumberField(parent, {
        yPos: index * 20 + 10,
        width: 160,
        label: typedFrameValue(`formatOr("${screenLocalKey}", "${setting.key.path}")`, 'STRING', true),
        tooltip: settingTooltip(setting),
        getValue: () => setting.getValue(),
        valueExpression: `settings.${integer ? 'int' : 'double'}("${setting.namespace.string}", "${setting.key.string}")`,
        integer,
        min: setting.min ?? undefined,
        max: setting.max ?? undefined,
        setValue: (newValue) => setting.setValue(newValue),
    })
}

function settingButton(parent: Group, setting: Setting, index: number): void {
    if (type(setting) === 'BooleanSetting') {
        booleanSettingButton(parent, setting as BooleanSetting, index)
    } else if (type(setting) === 'ChoiceSetting') {
        choiceSettingButton(parent, setting as ChoiceSetting, index)
    } else if (type(setting) === 'IntSetting') {
        numberSettingField(parent, setting as IntSetting, true, index)
    } else if (type(setting) === 'DoubleSetting') {
        numberSettingField(parent, setting as DoubleSetting, false, index)
    } else {
        const screenLocalKey = `mcui.theme.${setting.namespace.string}.setting.${setting.key.string}.name`.replaceAll(':', '/')
        const settingArgs = `("${setting.namespace.string}", "${setting.key.string}")`
        let valueString = `"unknown"` // static fallback - every other Setting kind we know about is handled below
        if (type(setting) === 'StringSetting') valueString = `settings.string${settingArgs}`
        else if (type(setting) === 'ResourceLocationSetting') valueString = `settings.resourceLocation${settingArgs}`

        const fullLabel = `format("mcui.screen.settinglabel", formatOr("${screenLocalKey}", "${setting.key.path}"), ${valueString})`

        loadButton(parent, {
            yPos: index * 20 + 10,
            width: 160,
            label: typedFrameValue(fullLabel, 'STRING', true),
            variables: {
                active: typedStaticValue(false),
            },
        })
    }
}

// A plain `function` expression, not an arrow - arrows can't declare `this`, and this needs an
// explicit `this: void` or TSTL compiles it expecting a Lua self parameter (since it can't otherwise
// tell this callback is invoked directly from Kotlin, not through a Lua method call).
theme.registerScreen(resourceLocation('mcui:settings'), function (this: void, root: Element) {
    print('Starting to analyse settings')
    const menu: Menu = addMenu(root as unknown as Group)
    const rootPage = addMenuPage(menu, 'root').content

    addButtonToPage(menu, rootPage, 'themeselection', () => `format("mcui.screen.settings.themeselection")`, {yPos: -10})

    const themes = addMenuPage(menu, 'themeselection', 'root')
    addThemeSelectionPageContent(themes)

    const topCategories = new Map<string, Map<string, Setting[]>>()
    const allSettings = settings.listAll()
    print(`Analyzing ${allSettings.length} settings`)
    for (const v of allSettings) {
        const topLevel = getOrCreate(topCategories, v.namespace.string, () => new Map())
        // noinspection JSMismatchedCollectionQueryUpdate
        const category = getOrCreate<string, Setting[]>(topLevel, `${v.namespace.string}/${v.key.namespace}`, () => [])
        category.push(v)
    }
    print('Analyzed settings')

    let yPos = 10
    topCategories.forEach((topLevelValue, topLevelName) => {
        addButtonToPage(menu, rootPage, topLevelName, settingsTabName, {yPos})

        const topLevel = addMenuPage(menu, topLevelName, 'root')
        addBackButton(topLevel)

        let tlN = 0
        const tlContent = topLevel.content
        topLevelValue.forEach((catValue, catName) => {
            addButtonToPage(menu, tlContent, catName, settingsCategoryName, {yPos: tlN * 20 + 10})
            const category = addMenuPage(menu, catName, topLevelName)
            addBackButton(category, {yPos: -10, width: 160})

            let catN = 0
            const catContent = category.content
            catValue.forEach(setting => {
                if (setting.showInUI) {
                    settingButton(catContent, setting, catN)
                    catN++
                }
            })

            tlN++
        })
        yPos += 20
    })

    menu.open('root')
})
