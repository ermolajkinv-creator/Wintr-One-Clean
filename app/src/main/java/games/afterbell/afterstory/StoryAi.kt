package games.afterbell.afterstory

import android.content.Context
import android.content.Intent
import com.localmind.chat.ChatInference
import com.localmind.chat.MainActivity
import com.localmind.chat.ReplyObserver
import com.localmind.chat.Turn
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive

/** Use TerraOne's existing model library and single inference worker, never the network. */
internal class StoryAi(private val context: Context) {
    private val inference = ChatInference.get(context)
    private var used = false
    fun modelName(): String? {
        val file = inference.modelFile() ?: return null
        return context.getSharedPreferences("models", Context.MODE_PRIVATE)
            .getString("modelName", null)?.takeIf { it.isNotBlank() } ?: file.extension.uppercase()
    }

    fun openLibrary() {
        context.startActivity(Intent(context, MainActivity::class.java)
            .setAction("games.afterbell.SELECT_MODEL").putExtra("showLibrary", true))
    }

    suspend fun reply(history: List<Exchange>, question: String, system: String, partial: (String) -> Unit): String {
        val job = currentCoroutineContext()
        val previous = history.flatMap { listOf(Turn(true, it.player), Turn(false, it.answer)) }
        used = true
        return inference.askLocal(previous, question, system,
            ReplyObserver({ job.isActive }, partial), waitForEngine = false, requireGpu = true)
    }

    fun release() {
        if (used) inference.release()
        used = false
    }
}
