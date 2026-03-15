package codes.bed.minestom.sidebars

import codes.bed.minestom.sidebars.internal.PacketSidebar
import net.kyori.adventure.text.Component
import net.minestom.server.entity.Player
import net.minestom.server.scoreboard.Sidebar as MinestomSidebar
import java.util.function.Consumer

/**
 * Represents one sidebar definition with mutable title and lines.
 */
open class Sidebar(initialTitle: String, lines: List<String>) {
    private val sidebar = PacketSidebar(render(initialTitle, emptyMap()))
    private val lineTemplates: MutableList<String> = lines.take(MAX_LINES).toMutableList()
    private val renderedLines: MutableList<LineDefinition> = mutableListOf()
    private var titleMode: TitleMode = TitleMode.TEMPLATE
    private var staticTitle: Component? = null

    var title: String = initialTitle
        private set

    init {
        renderedLines += lineTemplates.map {
            LineDefinition.TemplateLine(it, MinestomSidebar.NumberFormat.blank())
        }
        rebuildLines(emptyMap())
    }

    open fun assign(player: Player, replacers: Map<String, String> = emptyMap()) {
        SidebarManager.global.assign(player, this, replacers)
    }

    fun updateTitle(newTitle: String, replacers: Map<String, String> = emptyMap()) {
        title = newTitle
        titleMode = TitleMode.TEMPLATE
        staticTitle = null
        sidebar.setTitle(render(newTitle, replacers))
    }

    fun updateLine(index: Int, newLine: String, replacers: Map<String, String> = emptyMap()) {
        if (index !in lineTemplates.indices) {
            return
        }

        lineTemplates[index] = newLine
        if (index < renderedLines.size) {
            val previous = renderedLines[index]
            renderedLines[index] = LineDefinition.TemplateLine(newLine, previous.numberFormat)
        }
        sidebar.updateLineContent(lineId(index), render(newLine, replacers))
    }

    fun update(configure: UpdateBuilder.() -> Unit) {
        val builder = UpdateBuilder()
        builder.configure()
        applyUpdate(builder)
    }

    fun update(configure: Consumer<UpdateBuilder>) {
        val builder = UpdateBuilder()
        configure.accept(builder)
        applyUpdate(builder)
    }

    internal fun addViewer(player: Player) {
        sidebar.addViewer(player)
    }

    internal fun removeViewer(player: Player) {
        sidebar.removeViewer(player)
    }

    internal fun refresh(replacers: Map<String, String>) {
        when (titleMode) {
            TitleMode.TEMPLATE -> sidebar.setTitle(render(title, replacers))
            TitleMode.STATIC -> staticTitle?.let(sidebar::setTitle)
        }

        renderedLines.forEachIndexed { index, definition ->
            sidebar.updateLineContent(lineId(index), definition.render(replacers))
        }
    }

    private fun lineId(index: Int): String = "line_$index"

    private fun render(template: String, replacers: Map<String, String>): Component {
        return Component.text(applyReplacers(template, replacers))
    }

    private fun applyReplacers(template: String, replacers: Map<String, String>): String {
        if (replacers.isEmpty()) {
            return template
        }

        val keys = replacers.keys.sortedWith(compareByDescending<String> { it.length }.thenBy { it })
        val pattern = keys.joinToString("|") { Regex.escape(it) }.toRegex()
        return pattern.replace(template) { replacers[it.value] ?: it.value }
    }

    private fun applyUpdate(builder: UpdateBuilder) {
        when (val nextTitle = builder.title) {
            is UpdateTitle.TemplateTitle -> updateTitle(nextTitle.value)
            is UpdateTitle.StaticTitle -> {
                titleMode = TitleMode.STATIC
                staticTitle = nextTitle.value
                sidebar.setTitle(nextTitle.value)
            }
            null -> {}
        }

        if (builder.replaceLines) {
            renderedLines.clear()
            renderedLines += builder.lines.take(MAX_LINES)
            lineTemplates.clear()
            lineTemplates += renderedLines.mapNotNull { line ->
                (line as? LineDefinition.TemplateLine)?.template
            }
            rebuildLines(emptyMap())
        }
    }

    private fun rebuildLines(replacers: Map<String, String>) {
        repeat(MAX_LINES) { index ->
            sidebar.removeLine(lineId(index))
        }

        val lineCount = renderedLines.size
        renderedLines.forEachIndexed { index, definition ->
            sidebar.createLine(
                PacketSidebar.ScoreboardLine(
                    id = lineId(index),
                    initialContent = definition.render(replacers),
                    line = lineCount - index,
                    numberFormat = definition.numberFormat
                )
            )
        }
    }

    class UpdateBuilder internal constructor() {
        internal var title: UpdateTitle? = null
        internal val lines: MutableList<LineDefinition> = mutableListOf()
        internal var replaceLines: Boolean = false

        fun title(value: String): UpdateBuilder {
            title = UpdateTitle.TemplateTitle(value)
            return this
        }

        fun title(value: Component): UpdateBuilder {
            title = UpdateTitle.StaticTitle(value)
            return this
        }

        fun clearLines(): UpdateBuilder {
            lines.clear()
            replaceLines = true
            return this
        }

        fun line(value: String): UpdateBuilder {
            return line(value, MinestomSidebar.NumberFormat.blank())
        }

        fun line(value: String, numberFormat: MinestomSidebar.NumberFormat?): UpdateBuilder {
            lines += LineDefinition.TemplateLine(value, numberFormat)
            replaceLines = true
            return this
        }

        fun line(value: Component): UpdateBuilder {
            return line(value, MinestomSidebar.NumberFormat.blank())
        }

        fun line(value: Component, numberFormat: MinestomSidebar.NumberFormat?): UpdateBuilder {
            lines += LineDefinition.StaticLine(value, numberFormat)
            replaceLines = true
            return this
        }
    }

    internal sealed interface UpdateTitle {
        data class TemplateTitle(val value: String) : UpdateTitle
        data class StaticTitle(val value: Component) : UpdateTitle
    }

    private enum class TitleMode {
        TEMPLATE,
        STATIC
    }

    internal sealed interface LineDefinition {
        val numberFormat: MinestomSidebar.NumberFormat?

        fun render(replacers: Map<String, String>): Component

        data class TemplateLine(
            val template: String,
            override val numberFormat: MinestomSidebar.NumberFormat?
        ) : LineDefinition {
            override fun render(replacers: Map<String, String>): Component {
                if (replacers.isEmpty()) {
                    return Component.text(template)
                }

                val keys = replacers.keys.sortedWith(compareByDescending<String> { it.length }.thenBy { it })
                val pattern = keys.joinToString("|") { Regex.escape(it) }.toRegex()
                return Component.text(pattern.replace(template) { replacers[it.value] ?: it.value })
            }
        }

        data class StaticLine(
            val content: Component,
            override val numberFormat: MinestomSidebar.NumberFormat?
        ) : LineDefinition {
            override fun render(replacers: Map<String, String>): Component = content
        }
    }

    private companion object {
        private const val MAX_LINES = 15
    }
}

