package codes.bed.minestom.sidebars.testing

import codes.bed.minestom.sidebars.Sidebar
import codes.bed.minestom.sidebars.SidebarManager
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.minestom.server.MinecraftServer
import net.minestom.server.command.CommandSender
import net.minestom.server.command.builder.Command
import net.minestom.server.command.builder.arguments.ArgumentType
import net.minestom.server.command.builder.arguments.Argument
import net.minestom.server.entity.GameMode
import net.minestom.server.entity.Player
import net.minestom.server.event.player.AsyncPlayerConfigurationEvent
import net.minestom.server.event.player.PlayerDisconnectEvent
import net.minestom.server.event.player.PlayerSpawnEvent
import net.minestom.server.instance.block.Block
import net.minestom.server.instance.generator.GenerationUnit
import net.minestom.server.coordinate.Pos
import org.slf4j.LoggerFactory
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Local development server for quickly testing stomboard behavior in-game.
 */
object TestServer {
    private val logger = LoggerFactory.getLogger(TestServer::class.java)
    private val manager = SidebarManager.global
    private val assignedSidebars = ConcurrentHashMap<UUID, Sidebar>()
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

    @JvmStatic
    fun main(args: Array<String>) {
        val minecraftServer = MinecraftServer.init()
        val instance = MinecraftServer.getInstanceManager().createInstanceContainer()
        instance.setGenerator { unit: GenerationUnit ->
            unit.modifier().fillHeight(0, 40, Block.GRASS_BLOCK)
        }

        val globalEvents = MinecraftServer.getGlobalEventHandler()
        globalEvents.addListener(AsyncPlayerConfigurationEvent::class.java) { event: AsyncPlayerConfigurationEvent ->
            event.spawningInstance = instance
            event.player.respawnPoint = Pos(0.0, 42.0, 0.0)
            logger.info("Configured {} for test instance", event.player.username)
        }

        globalEvents.addListener(PlayerSpawnEvent::class.java) { event: PlayerSpawnEvent ->
            event.player.gameMode = GameMode.CREATIVE
            event.player.sendMessage(
                Component.text("Creative mode enabled. Run /sidebar help for demo commands.")
                    .color(NamedTextColor.GREEN)
            )
        }

        globalEvents.addListener(PlayerDisconnectEvent::class.java) { event: PlayerDisconnectEvent ->
            manager.remove(event.player)
            assignedSidebars.remove(event.player.uuid)
        }

        registerSidebarCommand()

        val host = System.getenv("TEST_SERVER_HOST") ?: "0.0.0.0"
        val port = (System.getenv("TEST_SERVER_PORT") ?: "25565").toIntOrNull() ?: 25565

        Runtime.getRuntime().addShutdownHook(Thread {
            logger.info("Stopping stomboard test server")
            manager.close()
        })

        logger.info("Starting stomboard test server at {}:{}", host, port)
        minecraftServer.start(host, port)
    }

    private fun registerSidebarCommand() {
        val sidebarCommand = Command("sidebar")
        val onLiteral = ArgumentType.Literal("on")
        val offLiteral = ArgumentType.Literal("off")
        val animateLiteral = ArgumentType.Literal("animate")
        val stopLiteral = ArgumentType.Literal("stop")
        val replacersLiteral = ArgumentType.Literal("replacers")
        val helpLiteral = ArgumentType.Literal("help")
        val titleLiteral = ArgumentType.Literal("title")
        val lineLiteral = ArgumentType.Literal("line")

        val titleText: Argument<Array<String>> = ArgumentType.StringArray("titleText")
        val lineIndex = ArgumentType.Integer("index")
        val lineText: Argument<Array<String>> = ArgumentType.StringArray("lineText")

        sidebarCommand.setDefaultExecutor { sender, _ ->
            sendHelp(sender)
        }

        sidebarCommand.addSyntax({ sender, _ -> assignDemoSidebar(sender) }, onLiteral)
        sidebarCommand.addSyntax({ sender, _ -> removeSidebar(sender) }, offLiteral)
        sidebarCommand.addSyntax({ sender, _ -> startAnimations(sender) }, animateLiteral)
        sidebarCommand.addSyntax({ sender, _ -> stopAnimations(sender) }, stopLiteral)
        sidebarCommand.addSyntax({ sender, _ -> refreshReplacers(sender) }, replacersLiteral)
        sidebarCommand.addSyntax({ sender, _ -> sendHelp(sender) }, helpLiteral)

        sidebarCommand.addSyntax({ sender, context ->
            setTitle(sender, context.get(titleText).joinToString(" "))
        }, titleLiteral, titleText)

        sidebarCommand.addSyntax({ sender, context ->
            setLine(sender, context.get(lineIndex), context.get(lineText).joinToString(" "))
        }, lineLiteral, lineIndex, lineText)

        MinecraftServer.getCommandManager().register(sidebarCommand)
        logger.info("Registered /sidebar test command")
    }

    private fun assignDemoSidebar(sender: CommandSender) {
        val player = sender as? Player ?: return sender.sendNotPlayerError()
        val sidebar = Sidebar(
            initialTitle = "Stomboard Demo",
            lines = listOf(
                "Player: {player}",
                "Mode: {mode}",
                "",
                "Online: {online}",
                "Time: {time}"
            )
        )

        assignedSidebars[player.uuid] = sidebar
        manager.assign(player, sidebar, defaultReplacers(player))
        player.sendMessage(Component.text("Assigned demo sidebar.").color(NamedTextColor.GREEN))
    }

    private fun removeSidebar(sender: CommandSender) {
        val player = sender as? Player ?: return sender.sendNotPlayerError()
        manager.remove(player)
        assignedSidebars.remove(player.uuid)
        player.sendMessage(Component.text("Removed sidebar.").color(NamedTextColor.YELLOW))
    }

    private fun setTitle(sender: CommandSender, value: String) {
        val player = sender as? Player ?: return sender.sendNotPlayerError()
        manager.updateTitle(player, value)
        player.sendMessage(Component.text("Sidebar title updated.").color(NamedTextColor.GREEN))
    }

    private fun setLine(sender: CommandSender, index: Int, value: String) {
        val player = sender as? Player ?: return sender.sendNotPlayerError()
        if (index !in 0..14) {
            player.sendMessage(Component.text("Line index must be between 0 and 14.").color(NamedTextColor.RED))
            return
        }

        manager.updateLine(player, index, value)
        player.sendMessage(Component.text("Updated line $index.").color(NamedTextColor.GREEN))
    }

    private fun refreshReplacers(sender: CommandSender) {
        val player = sender as? Player ?: return sender.sendNotPlayerError()
        manager.addReplacers(player, defaultReplacers(player) + ("{mode}" to "Creative"))
        player.sendMessage(Component.text("Replacers refreshed.").color(NamedTextColor.GREEN))
    }

    private fun startAnimations(sender: CommandSender) {
        val player = sender as? Player ?: return sender.sendNotPlayerError()
        manager.animateTitle(player, listOf("Stomboard Demo", "Sidebar Tests", "Minestom 2026"), 700)
        manager.animateLine(
            player = player,
            lineIndex = 1,
            frames = listOf("Mode: Creative", "Mode: Builder", "Mode: Architect"),
            intervalMs = 900
        )
        manager.animateReplacers(player, 1000) {
            defaultReplacers(player)
        }

        player.sendMessage(Component.text("Animations started. Use /sidebar stop to halt.").color(NamedTextColor.AQUA))
    }

    private fun stopAnimations(sender: CommandSender) {
        val player = sender as? Player ?: return sender.sendNotPlayerError()
        manager.stopAnimations(player)
        player.sendMessage(Component.text("Animations stopped.").color(NamedTextColor.YELLOW))
    }

    private fun sendHelp(sender: CommandSender) {
        sender.sendMessage(Component.text("stomboard test commands:").color(NamedTextColor.GOLD))
        sender.sendMessage(Component.text("/sidebar on - assign demo sidebar"))
        sender.sendMessage(Component.text("/sidebar off - remove active sidebar"))
        sender.sendMessage(Component.text("/sidebar title <text> - update title"))
        sender.sendMessage(Component.text("/sidebar line <index> <text> - update a line"))
        sender.sendMessage(Component.text("/sidebar replacers - refresh placeholders"))
        sender.sendMessage(Component.text("/sidebar animate - animate title/line/replacers"))
        sender.sendMessage(Component.text("/sidebar stop - stop active animations"))
    }

    private fun defaultReplacers(player: Player): Map<String, String> {
        return mapOf(
            "{player}" to player.username,
            "{mode}" to player.gameMode.name,
            "{online}" to MinecraftServer.getConnectionManager().onlinePlayers.size.toString(),
            "{time}" to LocalTime.now().format(timeFormatter)
        )
    }

    private fun CommandSender.sendNotPlayerError() {
        sendMessage(Component.text("This command can only be used by players.").color(NamedTextColor.RED))
    }
}




