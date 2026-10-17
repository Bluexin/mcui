--- @module theme
local theme = {}

---
--- Registers a wire-up callback for the screen with the given id : once opened, the callback
--- receives the screen's live loaded root, for looking up children by `Interaction.id` (see
--- `Group.findById`) and assigning handlers (`onClick`, `onScroll`, `onMouseEnter`, ...) onto them.
---@param id LKResourceLocation|string
---@param callback fun(root: Element)
---@return boolean whether the operation was successful
function theme.registerScreen(id, callback)
    return false
end

---
--- Loads a single `<widget>` root by id (looked up in this theme's `widgets/` folder), as a fresh,
--- independent tree - for a script to attach into a live Group via `Group:addChild(...)`.
---@param widgetId LKResourceLocation|string
---@return Group|nil
function theme.loadWidget(widgetId)
    return nil
end

---
--- Loads a single Fragment by id (looked up in this theme's `fragments/` folder), as a fresh,
--- independent tree - for a script to attach into a live Group via `Group:addChild(...)`. Safe to
--- call multiple times for the same fragmentId to build several independent instances of a reusable
--- component (e.g. a "Card").
---
--- variables supplies values for the fragment's `<expect>`ed variables - each entry must be a table
--- shaped like `{type = "STRING", expression = "..."}` (the generic wire format used whenever a
--- CValue's type can't be inferred from context, since it isn't known here until the fragment itself
--- is loaded). Variables not supplied fall back to the fragment's own declared defaults ; it's an
--- error if any remain unresolved.
---@param fragmentId LKResourceLocation|string
---@param variables table<string, table>|nil
---@return Element|nil
function theme.loadFragment(fragmentId, variables)
    return nil
end

return theme
