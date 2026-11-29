package be.bluexin.mcui.themes.loader

import be.bluexin.mcui.Constants
import be.bluexin.mcui.themes.elements.*
import be.bluexin.mcui.themes.meta.ThemeDefinition
import be.bluexin.mcui.themes.meta.ThemeMetadata
import be.bluexin.mcui.themes.miniscript.CBoolean
import be.bluexin.mcui.themes.miniscript.LibHelper
import be.bluexin.mcui.themes.serde.legacyformat.factory.FragmentFactory
import be.bluexin.mcui.themes.serde.legacyformat.factory.HudFactory
import be.bluexin.mcui.themes.serde.legacyformat.factory.LegacyFormatContext
import be.bluexin.mcui.themes.serde.legacyformat.xml.FragmentXml
import be.bluexin.mcui.themes.serde.legacyformat.xml.HudXml
import be.bluexin.mcui.themes.serde.legacyformat.xml.NamedExpressionIntermediate
import be.bluexin.mcui.util.append
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.packs.resources.ResourceManager
import nl.adaptivity.xmlutil.XmlStreaming
import nl.adaptivity.xmlutil.serialization.XML
import nl.adaptivity.xmlutil.serialization.XmlSerializationPolicy
import org.koin.core.annotation.Single
import java.io.InputStream

/**
 * The "legacy_xml" format loader.
 *
 * Builds the `elements.*` tree from the old-format XML DTOs through the factory pipeline
 * ([HudFactory]/[FragmentFactory]).
 */
@Single
class LegacyXmlThemeLoader internal constructor(
    private val hudFactory: HudFactory,
    private val fragmentFactory: FragmentFactory,
    private val libHelper: LibHelper,
) : AbstractThemeLoader() {

    override val formatId: String = ThemeMetadata.LEGACY_XML

    internal val xml by lazy {
        XML {
            defaultPolicy {
                encodeDefault = XmlSerializationPolicy.XmlEncodeDefault.NEVER
            }
            indent = 4
            autoPolymorphic = true
        }
    }

    private inline fun <reified T> InputStream.load(): T = use {
        xml.decodeFromReader(XmlStreaming.newReader(it, Charsets.UTF_8.name()))
    }

    /**
     * Builds the [LegacyFormatContext] shared by every entrypoint below - lazily resolves/caches
     * fragments (by their theme fragment id) through [fragmentFactory].
     */
    private fun contextFor(resourceManager: ResourceManager, theme: ThemeDefinition): LegacyFormatContext {
        val fragmentPaths = theme.fragments
        return LegacyFormatContext(theme.id.toString(), fragmentFactory) { id ->
            fragmentPaths[id]?.let { path -> loadFragmentXml(resourceManager, path) }
        }
    }

    override fun buildHud(
        resourceManager: ResourceManager,
        theme: ThemeDefinition,
    ): Hud? = runCatching {
        val location = theme.themeRoot.append("/${ThemeDefinition.HUD_FILE}")
        val hudXml = loadHudXml(resourceManager, location)

        hudFactory.create(hudXml, contextFor(resourceManager, theme)).getOrThrow()
    }.onFailure {
        Constants.LOG.warn("Failed to load modern element tree for $theme", it)
        AbstractThemeLoader.Reporter += it.message ?: "unknown error"
    }.getOrNull()

    /**
     * Eagerly builds a single [Fragment][be.bluexin.mcui.themes.elements.Fragment], by resource-
     * location id looked up in [ThemeDefinition.fragments], wrapped in a fresh [FragmentReference]
     * with [variables] resolved against the fragment's own `<expect>` declarations.
     */
    override fun buildFragmentRoot(
        resourceManager: ResourceManager,
        theme: ThemeDefinition,
        fragmentId: ResourceLocation,
        variables: Map<String, NamedExpressionIntermediate>,
    ): FragmentReference? = runCatching {
        val context = contextFor(resourceManager, theme)
        val fragment = context.loadFragment(fragmentId)
            ?: error("No fragment registered for $fragmentId in ${theme.id}")
        val resolved = fragment.resolveVariables(mutableMapOf(), libHelper, variables)

        FragmentReference(
            renderState = RenderState(CBoolean.TRUE, fragmentId.toString()),
            transform = Transform.ZERO,
            group = fragment.group,
            variables = resolved,
            interaction = null,
            expectedTypes = fragment.expect.mapValues { (_, it) -> it.type },
        )
    }.onFailure {
        Constants.LOG.warn("Failed to load fragment $fragmentId for $theme", it)
        AbstractThemeLoader.Reporter += it.message ?: "unknown error"
    }.getOrNull()

    internal fun loadHudXml(resourceManager: ResourceManager, location: ResourceLocation): HudXml =
        resourceManager.getResourceOrThrow(location).open().load()

    internal fun loadFragmentXml(resourceManager: ResourceManager, location: ResourceLocation): FragmentXml? = try {
        resourceManager.getResource(location).map { resource ->
            resource.open().use { stream -> stream.load<FragmentXml>() }
        }.orElse(null)
    } catch (e: Throwable) {
        AbstractThemeLoader.Reporter += "Failed to load fragment $location : ${e.message}"
        null
    }
}