package be.bluexin.mcui.themes.scripting

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LuaSourceMapsTest {

    @Test
    fun `resolves a hand-crafted mapping`() {
        // Generated line 1 -> original line 1, generated line 2 -> original line 5, both in foo.ts.
        val map = SourceMap.parse(
            """{"version":3,"sources":["foo.ts"],"mappings":"AAAA;AAIA"}"""
        )

        assertEquals("foo.ts:1", map.originalLocation(1))
        assertEquals("foo.ts:5", map.originalLocation(2))
        assertNull(map.originalLocation(3))
    }

    @Test
    fun `resolves a real tstl-emitted map`() {
        val mapFile = File("../hex_ts/dist/gui_settings.lua.map")
        if (!mapFile.exists()) return // dist/ is a build output, skip if hex_ts hasn't been built yet

        val map = SourceMap.parse(mapFile.readText())
        val luaLine = mapFile.resolveSibling("gui_settings.lua").readLines()
            .indexOfFirst { it.contains("registerScreen") } + 1
        check(luaLine > 0) { "Couldn't find registerScreen call in compiled gui_settings.lua" }

        val original = map.originalLocation(luaLine)
        assertEquals("gui_settings.ts", original?.substringBeforeLast(':'))
    }

    @Test
    fun `translate leaves untranslatable chunks untouched`() {
        assertEquals(
            "attempt to call a nil value",
            LuaSourceMaps.translate("attempt to call a nil value")
        )
        // No .lua.map exists for this made-up chunk, so it's left as-is rather than crashing.
        assertEquals(
            "@mcui:themes/hex2/scripts/nonexistent.lua:12: boom",
            LuaSourceMaps.translate("@mcui:themes/hex2/scripts/nonexistent.lua:12: boom")
        )
    }
}
