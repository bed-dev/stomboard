package codes.bed.minestom.sidebars

import net.minestom.server.entity.Player
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/**
 * Manages sidebar assignment, placeholder updates and optional animation tasks.
 */
class SidebarManager(
    private val scheduler: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor { runnable ->
        Thread(runnable, "stomboard-animator").apply { isDaemon = true }
    }
) : AutoCloseable {

    private data class Session(
        val player: Player,
        val sidebar: Sidebar,
        val replacers: MutableMap<String, String>,
        val tasks: MutableMap<String, ScheduledFuture<*>> = ConcurrentHashMap()
    )

    private val sessions = ConcurrentHashMap<UUID, Session>()

    fun assign(player: Player, sidebar: Sidebar, replacers: Map<String, String> = emptyMap()) {
        remove(player)

        val session = Session(player, sidebar, replacers.toMutableMap())
        sessions[player.uuid] = session

        sidebar.refresh(session.replacers)
        sidebar.addViewer(player)
    }

    fun updateTitle(player: Player, newTitle: String) {
        withSession(player) { session ->
            session.sidebar.updateTitle(newTitle, session.replacers)
        }
    }

    fun updateLine(player: Player, index: Int, newLine: String) {
        withSession(player) { session ->
            session.sidebar.updateLine(index, newLine, session.replacers)
        }
    }

    fun setReplacers(player: Player, replacers: Map<String, String>) {
        withSession(player) { session ->
            session.replacers.clear()
            session.replacers.putAll(replacers)
            session.sidebar.refresh(session.replacers)
        }
    }

    fun addReplacers(player: Player, replacers: Map<String, String>) {
        withSession(player) { session ->
            session.replacers.putAll(replacers)
            session.sidebar.refresh(session.replacers)
        }
    }

    fun animateTitle(player: Player, frames: List<String>, intervalMs: Long) {
        if (frames.isEmpty()) {
            return
        }

        var index = 0
        startTask(player, TASK_TITLE, intervalMs) {
            val session = sessions[player.uuid] ?: return@startTask
            session.sidebar.updateTitle(frames[index], session.replacers)
            index = (index + 1) % frames.size
        }
    }

    fun animateLine(player: Player, lineIndex: Int, frames: List<String>, intervalMs: Long) {
        if (frames.isEmpty()) {
            return
        }

        var index = 0
        startTask(player, lineTaskKey(lineIndex), intervalMs) {
            val session = sessions[player.uuid] ?: return@startTask
            session.sidebar.updateLine(lineIndex, frames[index], session.replacers)
            index = (index + 1) % frames.size
        }
    }

    fun animateReplacers(player: Player, intervalMs: Long, provider: () -> Map<String, String>) {
        startTask(player, TASK_REPLACERS, intervalMs) {
            val session = sessions[player.uuid] ?: return@startTask
            session.replacers.clear()
            session.replacers.putAll(provider())
            session.sidebar.refresh(session.replacers)
        }
    }

    fun stopAnimations(player: Player) {
        withSession(player) { session ->
            clearTasks(session)
        }
    }

    fun remove(player: Player) {
        val session = sessions.remove(player.uuid) ?: return
        clearTasks(session)
        session.sidebar.removeViewer(player)
    }

    override fun close() {
        sessions.values.forEach { session ->
            clearTasks(session)
            session.sidebar.removeViewer(session.player)
        }
        sessions.clear()
        scheduler.shutdownNow()
    }

    private fun startTask(player: Player, key: String, intervalMs: Long, task: () -> Unit) {
        val session = sessions[player.uuid] ?: return
        session.tasks.remove(key)?.cancel(true)

        val future = scheduler.scheduleAtFixedRate(
            {
                if (!player.isOnline) {
                    remove(player)
                    return@scheduleAtFixedRate
                }
                task()
            },
            0,
            intervalMs.coerceAtLeast(50),
            TimeUnit.MILLISECONDS
        )

        session.tasks[key] = future
    }

    private inline fun withSession(player: Player, action: (Session) -> Unit) {
        val session = sessions[player.uuid] ?: return
        action(session)
    }

    private fun clearTasks(session: Session) {
        session.tasks.values.forEach { it.cancel(true) }
        session.tasks.clear()
    }

    private fun lineTaskKey(index: Int): String = "line-$index"

    companion object {
        private const val TASK_TITLE = "title"
        private const val TASK_REPLACERS = "replacers"

        @JvmField
        val global: SidebarManager = SidebarManager()
    }
}

