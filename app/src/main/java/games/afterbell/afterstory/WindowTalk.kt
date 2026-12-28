package games.afterbell.afterstory

import android.content.Context
import games.afterbell.cross.Crossroads
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONException

internal data class WindowTurn(val actor: Route, val node: String, val exchange: Exchange, val run: Int)

/** One thread per room. Only the auditorium is a conversation between several people. */
internal class WindowTalk(
    private val context: Context,
    private val render: () -> Unit,
    private val stream: (String) -> Unit
) {
    val mail = Letters(context)
    val local by lazy { StoryAi(context) }
    private val memory = context.getSharedPreferences("sudo_window_talk", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var request: Job? = null
    val busy get() = request != null
    var error = ""
        private set
    var partial = ""
        private set

    fun ready() = local.modelName() != null
    fun selectModel() = local.openLibrary()

    fun groupActor(): Route = routes.firstOrNull { it.id == memory.getString("speaker", null) }
        ?: routes.first { it.id == "yuna" }

    fun select(actor: Route) {
        memory.edit().putString("speaker", actor.id).apply()
    }

    private fun draftKey(room: String, actor: Route) = "draft.$room." + actor.id
    fun draft(room: String, actor: Route) = memory.getString(draftKey(room, actor), "").orEmpty()
    fun remember(room: String, actor: Route, text: String) {
        memory.edit().putString(draftKey(room, actor), text.take(420)).apply()
    }

    fun log(room: String): List<WindowTurn> = try {
        val records = JSONArray(memory.getString("log.$room", "[]"))
        (0 until records.length()).mapNotNull { i ->
            val t = records.getJSONArray(i)
            val actor = routes.find { it.id == t.getString(0) && (room == "all" || it.id == room) }
            actor?.let { WindowTurn(it, t.getString(1), Exchange(t.getString(2), t.getString(3), t.optString(5).ifEmpty { null }), t.optInt(4)) }
        }
    } catch (_: JSONException) { emptyList() }

    // Keep old visits readable, but never let a replay inherit clues from an earlier ending.
    private fun runNumber(room: String) = memory.getInt("run.$room", 0)

    fun current(room: String): List<WindowTurn> {
        val run = runNumber(room)
        return log(room).filter { it.run == run }
    }

    private fun mood(s: WindowState, actor: Route, turns: List<WindowTurn>, text: String, rival: String?): Echo =
        Attachment.read(actor.id, turns.filter { it.actor == actor }.map { it.exchange }, text,
            WindowStory.page(s).ending != null, rival)

    fun echo(s: WindowState, actor: Route): Echo? {
        val turns = current(s.id)
        val last = turns.lastOrNull()?.takeIf { it.node == s.node && it.actor == actor } ?: return null
        return mood(s, actor, turns.dropLast(1), last.exchange.player, last.exchange.rival)
    }

    fun newRun(room: String) {
        memory.edit().putInt("run.$room", runNumber(room) + 1).apply()
    }

    fun clear(room: String) {
        cancel()
        val editor = memory.edit().remove("log.$room")
        routes.forEach { editor.remove(draftKey(room, it)) }
        editor.apply()
    }

    private fun append(s: WindowState, actor: Route, exchange: Exchange) {
        val now = WindowTurn(actor, s.node, exchange, runNumber(s.id))
        val data = JSONArray()
        (log(s.id).takeLast(47) + now).forEach {
            data.put(JSONArray().put(it.actor.id).put(it.node).put(it.exchange.player).put(it.exchange.answer).put(it.run).put(it.exchange.rival.orEmpty()))
        }
        memory.edit().putString("log." + s.id, data.toString()).remove(draftKey(s.id, actor)).apply()
    }

    fun cancel() {
        request?.cancel()
        request = null
        error = ""
        partial = ""
    }

    fun close() {
        cancel()
        scope.cancel()
        local.release()
    }

    fun send(s: WindowState, actor: Route, question: String, choice: String?) {
        val message = question.trim().take(420)
        if (busy || message.isBlank()) return
        remember(s.id, actor, message)
        mail.beforeSend(actor.id, message)
        if (!ready()) {
            error = local.help + " Реплика сохранена."
            render()
            return
        }
        val turns = current(s.id)
        val rival = mail.rival(actor.id, message)
        val echo = mood(s, actor, turns, message, rival)
        val previous = recentTurns(turns.map { turn ->
            val old = turn.exchange
            if (s.id == "all") old.copy(answer = turn.actor.name + " — " + old.answer) else old
        })
        error = ""
        partial = ""
        val task = scope.launch(start = CoroutineStart.LAZY) {
            val owner = currentCoroutineContext()[Job]
            try {
                val persona = context.assets.open("afterstory/" + actor.id + ".txt").bufferedReader().use { it.readText() }
                val match = if (s.id == "all") null else Crossroads.match(context, actor.id)
                val instruction = WindowDialogue.instruction(s, actor, persona, match, choice) +
                    EveningPlay.memory(context, s.id) + "\n" + RoomLight.read(context).direction + echo.instruction()
                val answer = local.reply(previous, message, instruction) { part ->
                    scope.launch {
                        if (request === owner) {
                            partial = part
                            stream(part)
                        }
                    }
                }.trim()
                ensureActive()
                check(answer.isNotEmpty()) { "Модель не ответила. Попробуй другую реплику." }
                if (request === owner) {
                    val turn = Exchange(message, answer, rival)
                    append(s, actor, turn)
                    mail.replied(actor.id, turn, personal = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: LinkageError) {
                if (request === owner) error = local.help
            } catch (e: Exception) {
                if (request === owner) error = "Реплика сохранена. " + (e.message?.take(160)
                    ?: local.help)
            } finally {
                if (request === owner) {
                    request = null
                    partial = ""
                    render()
                }
            }
        }
        request = task
        render()
        task.start()
    }
}
