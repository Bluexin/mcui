package be.bluexin.mcui.themes.serde.legacyformat.xml

import kotlinx.serialization.Serializable
import nl.adaptivity.xmlutil.serialization.XmlElement
import nl.adaptivity.xmlutil.serialization.XmlSerialName

@Serializable
sealed interface ElementXml {

    companion object {
        const val DEFAULT_NAME = "anonymous"
    }

    interface WithRenderState {
        val name: String
        val enabled: AnonymousExpressionIntermediate?
    }

    interface WithTransform {
        val x: AnonymousExpressionIntermediate?
        val y: AnonymousExpressionIntermediate?
        val z: AnonymousExpressionIntermediate?
        val scale: AnonymousExpressionIntermediate?
    }
}

/**
 * Bounds/id/activity for hit-testing plus a focusable flag - the structural half of the shared
 * interaction model. Handlers themselves are assigned from script after load, not from XML - see
 * [be.bluexin.mcui.themes.elements.Interaction].
 */
@Serializable
@XmlSerialName("interaction")
data class InteractionXml(
    val id: String? = null,

    @XmlElement
    @XmlSerialName("width")
    val width: AnonymousExpressionIntermediate? = null,

    @XmlElement
    @XmlSerialName("height")
    val height: AnonymousExpressionIntermediate? = null,

    @XmlElement
    @XmlSerialName("active")
    val active: AnonymousExpressionIntermediate? = null,

    @XmlElement
    @XmlSerialName("focusable")
    val focusable: AnonymousExpressionIntermediate? = null,

    @XmlElement
    @XmlSerialName("tooltip")
    val tooltip: AnonymousExpressionIntermediate? = null,
)
