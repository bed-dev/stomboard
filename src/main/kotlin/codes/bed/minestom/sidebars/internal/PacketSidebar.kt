package codes.bed.minestom.sidebars.internal

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.minestom.server.entity.Player
import net.minestom.server.network.packet.server.play.ResetScorePacket
import net.minestom.server.network.packet.server.play.ScoreboardObjectivePacket
import net.minestom.server.network.packet.server.play.TeamsPacket
import net.minestom.server.network.packet.server.play.UpdateScorePacket
import net.minestom.server.scoreboard.Scoreboard
import net.minestom.server.scoreboard.Sidebar
import java.util.Collections
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.atomic.AtomicInteger

/**
 * Internal sidebar implementation with explicit score packets that keep Bedrock clients in sync.
 */
internal class PacketSidebar(private var title: Component) : Scoreboard {
    private val viewers = CopyOnWriteArraySet<Player>()
    private val lines = linkedMapOf<String, ScoreboardLine>()
    private val availableColorSlots = ArrayDeque((0..15).toList())
    private val objectiveName = "$SCOREBOARD_PREFIX${COUNTER.incrementAndGet()}"

    fun setTitle(newTitle: Component) {
        title = newTitle
        sendPacketToViewers(
            ScoreboardObjectivePacket(
                objectiveName,
                2,
                newTitle,
                ScoreboardObjectivePacket.Type.INTEGER,
                null
            )
        )
    }

    fun createLine(line: ScoreboardLine) {
        check(lines.size < MAX_LINES_COUNT) { "You cannot have more than $MAX_LINES_COUNT lines" }
        require(!lines.containsKey(line.id)) { "Line id '${line.id}' already exists" }
        require(availableColorSlots.isNotEmpty()) { "No line color slot available" }

        line.attach(availableColorSlots.removeFirst())
        lines[line.id] = line

        sendPacketsToViewers(
            line.team.creationPacket,
            line.createScorePacket(objectiveName)
        )
    }

    fun updateLineContent(id: String, content: Component) {
        val line = lines[id] ?: return
        line.refreshContent(content)

        sendPacketsToViewers(
            line.team.updatePrefixPacket(content),
            line.updateScorePacket(objectiveName)
        )
    }

    fun updateLineScore(id: String, score: Int) {
        val line = lines[id] ?: return
        line.line = score
        sendPacketToViewers(line.updateScorePacket(objectiveName))
    }

    fun removeLine(id: String) {
        val line = lines.remove(id) ?: return
        sendPacketsToViewers(
            line.removeScorePacket(objectiveName),
            line.team.destructionPacket
        )
        availableColorSlots.addLast(line.colorSlot)
    }

    override fun addViewer(player: Player): Boolean {
        val result = viewers.add(player)
        if (result) {
            player.sendPacket(getCreationObjectivePacket(title, ScoreboardObjectivePacket.Type.INTEGER))
        }

        player.sendPacket(getDisplayScoreboardPacket(1))
        lines.values.forEach { line ->
            player.sendPacket(line.team.creationPacket)
            player.sendPacket(line.createScorePacket(objectiveName))
        }
        return result
    }

    override fun removeViewer(player: Player): Boolean {
        val result = viewers.remove(player)
        if (!result) {
            return false
        }

        player.sendPacket(destructionObjectivePacket)
        lines.values.forEach { line ->
            player.sendPacket(line.removeScorePacket(objectiveName))
            player.sendPacket(line.team.destructionPacket)
        }
        return true
    }

    override fun getViewers(): Set<Player> = Collections.unmodifiableSet(viewers)

    override fun getObjectiveName(): String = objectiveName

    internal class ScoreboardLine(
        val id: String,
        private val initialContent: Component,
        var line: Int,
        private val numberFormat: Sidebar.NumberFormat? = null
    ) {
        private val teamName = "$TEAM_PREFIX${COUNTER.incrementAndGet()}"
        private var entityName: String = ""
        internal var colorSlot: Int = -1
            private set

        internal lateinit var team: SidebarTeam
            private set

        internal fun attach(slot: Int) {
            colorSlot = slot
            entityName = "\u00A7${slot.toString(16)}"
            team = SidebarTeam(teamName, initialContent, Component.empty(), entityName)
        }

        internal fun refreshContent(newContent: Component) {
            team.refreshPrefix(newContent)
        }

        internal fun createScorePacket(objectiveName: String): UpdateScorePacket {
            return scorePacket(objectiveName)
        }

        internal fun updateScorePacket(objectiveName: String): UpdateScorePacket {
            return scorePacket(objectiveName)
        }

        internal fun removeScorePacket(objectiveName: String): ResetScorePacket {
            return ResetScorePacket(entityName, objectiveName)
        }

        private fun scorePacket(objectiveName: String): UpdateScorePacket {
            return UpdateScorePacket(entityName, objectiveName, line, Component.empty(), numberFormat)
        }
    }

    internal class SidebarTeam(
        private val teamName: String,
        var prefix: Component,
        private val suffix: Component,
        private val entityName: String
    ) {
        private val displayName = Component.text("stomboard")
        private val friendlyFlags: Byte = 0x00
        private val nameTagVisibility = TeamsPacket.NameTagVisibility.NEVER
        private val collisionRule = TeamsPacket.CollisionRule.NEVER
        private val teamColor = NamedTextColor.DARK_GREEN

        val creationPacket: TeamsPacket
            get() {
                val action = TeamsPacket.CreateTeamAction(
                    displayName,
                    friendlyFlags,
                    nameTagVisibility,
                    collisionRule,
                    teamColor,
                    prefix,
                    suffix,
                    listOf(entityName)
                )
                return TeamsPacket(teamName, action)
            }

        val destructionPacket: TeamsPacket
            get() = TeamsPacket(teamName, TeamsPacket.RemoveTeamAction())

        fun updatePrefixPacket(newPrefix: Component): TeamsPacket {
            val action = TeamsPacket.UpdateTeamAction(
                displayName,
                friendlyFlags,
                nameTagVisibility,
                collisionRule,
                teamColor,
                newPrefix,
                suffix
            )
            return TeamsPacket(teamName, action)
        }

        fun refreshPrefix(newPrefix: Component) {
            prefix = newPrefix
        }
    }

    private companion object {
        private const val SCOREBOARD_PREFIX = "sb-"
        private const val TEAM_PREFIX = "sbt-"
        private const val MAX_LINES_COUNT = 15
        private val COUNTER = AtomicInteger(0)
    }
}

