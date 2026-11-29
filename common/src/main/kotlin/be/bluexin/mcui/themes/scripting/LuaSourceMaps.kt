package be.bluexin.mcui.themes.scripting

import be.bluexin.mcui.logger
import be.bluexin.mcui.util.Client
import be.bluexin.mcui.util.debug
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import net.minecraft.resources.ResourceLocation
import kotlin.jvm.optionals.getOrNull

/**
 * Resolves Lua error locations (`chunk.lua:line`) back to the original TypeScript source, using the
 * `.lua.map` file `tstl` emits alongside a compiled script's `.lua` (same path, `.map` appended) -
 * autodetected per chunk the first time one of its errors is seen, rather than relying on `tstl`'s own
 * `sourceMapTraceback` option, which needs the `debug` library. That library gets loaded briefly to
 * grab `sethook` for the script instruction-limit safety net, then is immediately removed from script
 * userspace (see [LuaJManager.enableDebugSafely]), so `sourceMapTraceback`'s runtime helper would just
 * fail trying to call it.
 *
 * Only line-level, not column-level : a Lua error only ever gives us a line, never a column, and
 * without `debug.traceback` there's only ever the one error site, never a full call stack - so this
 * reads as much of the source map format as that needs, nothing more.
 */
object LuaSourceMaps {
    private val logger = logger()
    private val cache = mutableMapOf<String, SourceMap?>()

    // LuaJ doesn't strip the "@" chunk-name marker from its own error messages (unlike stock Lua),
    // so the pattern tolerates either.
    private val chunkLineRegex = Regex("""@?(\S+\.lua):(\d+)""")

    /**
     * Returns [message] with every resolvable `chunk.lua:line` reference followed by the original
     * location in parentheses, e.g. `theme.lua:12` becomes `theme.lua:12 (gui_test.ts:4)`. A chunk
     * with no matching `.lua.map` (hand-written Lua, or a build that didn't emit one) is left as-is.
     */
    fun translate(message: String): String = chunkLineRegex.replace(message) { match ->
        val (chunk, lineText) = match.destructured
        val line = lineText.toIntOrNull()
        val original = line?.let { sourceMapFor(chunk)?.originalLocation(it) }
        if (original != null) "${match.value} ($original)" else match.value
    }

    // translate() can be called from a resource reload's background thread (ThemeAnalyzer) at the
    // same time as the client thread (InteractionScreen/DebugCommands/LuaJManager) - synchronized
    // since this is only ever hit on error paths, not a hot path worth a lock-free cache for.
    private fun sourceMapFor(chunk: String): SourceMap? = synchronized(cache) {
        cache.getOrPut(chunk) {
            runCatching {
                val rl = ResourceLocation(chunk)
                val mapRl = ResourceLocation(rl.namespace, "${rl.path}.map")
                Client.resourceManager.getResource(mapRl).getOrNull()?.open()?.use {
                    SourceMap.parse(it.readBytes().decodeToString())
                }
            }.onFailure { logger.debug(it) { "No readable source map for $chunk" } }.getOrNull()
        }
    }
}

internal class SourceMap(private val sources: List<String>, mappings: String) {
    // generated line (1-based) -> (source index, original line (1-based))
    private val lines: Map<Int, Pair<Int, Int>> = buildMap {
        var generatedLine = 1
        var sourceIndex = 0
        var originalLine = 0
        var originalColumn = 0
        for (lineSegments in mappings.split(';')) {
            var generatedColumn = 0
            var firstOnLine = true
            for (segment in lineSegments.split(',')) {
                if (segment.isEmpty()) continue
                val fields = decodeVlq(segment)
                generatedColumn += fields[0]
                if (fields.size > 1) {
                    sourceIndex += fields[1]
                    originalLine += fields[2]
                    originalColumn += fields[3]
                }
                if (firstOnLine) {
                    this[generatedLine] = sourceIndex to (originalLine + 1)
                    firstOnLine = false
                }
            }
            generatedLine++
        }
    }

    fun originalLocation(generatedLine: Int): String? {
        val (sourceIndex, originalLine) = lines[generatedLine] ?: return null
        val source = sources.getOrNull(sourceIndex)?.substringAfterLast('/') ?: return null
        return "$source:$originalLine"
    }

    companion object {
        @Serializable
        private data class RawSourceMap(
            val version: Int = 3,
            val sources: List<String> = emptyList(),
            val mappings: String = "",
        )

        private val json = Json { ignoreUnknownKeys = true }

        private const val BASE64_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

        fun parse(text: String): SourceMap {
            val raw = json.decodeFromString<RawSourceMap>(text)
            return SourceMap(raw.sources, raw.mappings)
        }

        /** Decodes one comma-separated segment's Base64 VLQ fields (each zig-zag signed). */
        private fun decodeVlq(segment: String): IntArray {
            val fields = mutableListOf<Int>()
            var i = 0
            while (i < segment.length) {
                var value = 0
                var shift = 0
                var more: Boolean
                do {
                    val digit = BASE64_ALPHABET.indexOf(segment[i])
                    i++
                    more = (digit and 0x20) != 0
                    value += (digit and 0x1F) shl shift
                    shift += 5
                } while (more)
                val negative = (value and 1) == 1
                value = value shr 1
                fields += if (negative) -value else value
            }
            return fields.toIntArray()
        }
    }
}
