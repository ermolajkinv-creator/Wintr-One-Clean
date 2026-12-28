package games.afterbell.afterstory

import android.content.Context
import android.content.Intent
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.localmind.chat.ChatInference
import com.localmind.chat.MainActivity
import com.localmind.chat.Mode
import com.localmind.chat.ReplyObserver
import com.localmind.chat.Turn
import kotlinx.coroutines.*
import java.util.UUID

/** Both backends run on the device. The game has its own selection and respects TerraCode's opt-out. */
internal class StoryAi(private val context: Context) {
    private val inference = ChatInference.get(context)
    private val prefs = context.getSharedPreferences("models", Context.MODE_PRIVATE)
    private var usedGpu = false
    val enabled get() = prefs.getBoolean("nanoAllowed", true)
    val nano get() = prefs.getBoolean("afterStoryNano", false)
    val label get() = if (nano) "AICore" else "TerraCode"
    val help get() = if (nano) "Проверь Gemini Nano в разделе AICore или выбери модель для GPU."
        else "Выбери AICore или модель для GPU."

    fun enable() { prefs.edit().putBoolean("nanoAllowed", true).apply() }
    fun select(useNano: Boolean) {
        if (useNano && !enabled) return
        prefs.edit().putBoolean("afterStoryNano", useNano).apply()
        if (useNano) release()
    }

    fun fileName(): String? {
        val file = inference.modelFile() ?: return null
        return prefs.getString("modelName", null)?.takeIf { it.isNotBlank() } ?: file.extension.uppercase()
    }

    fun modelName(): String? = if (nano) "Gemini Nano".takeIf { enabled } else fileName()

    fun openLibrary() {
        context.startActivity(Intent(context, MainActivity::class.java)
            .setAction("games.afterbell.SELECT_MODEL").putExtra("showLibrary", true))
    }

    private fun requireAccess() = check(enabled) { "AICore отключён в TerraCode." }

    // Only the explicit download action can start downloading the system model.
    suspend fun status(download: Boolean = false, report: (Long) -> Unit = {}): Int {
        requireAccess()
        val client = inference.nanoClient(Mode.NANO)
        try {
            suspend fun checkNow(): Int {
                requireAccess()
                val status = withTimeoutOrNull(20_000L) { client.checkStatus() }
                    ?: error("AICore не ответил. Повтори проверку.")
                requireAccess()
                return status
            }
            val initial = checkNow()
            if (!download || initial != FeatureStatus.DOWNLOADABLE) return initial
            withTimeoutOrNull(15 * 60_000L) {
                client.download().collect { event ->
                    requireAccess()
                    when (event) {
                        is DownloadStatus.DownloadProgress -> report(event.totalBytesDownloaded)
                        is DownloadStatus.DownloadFailed -> throw event.e
                        else -> Unit
                    }
                }
            } ?: error("Загрузка занимает слишком много времени. Проверь статус AICore.")
            return checkNow()
        } finally {
            client.close()
        }
    }

    suspend fun reply(history: List<Exchange>, question: String, system: String, partial: (String) -> Unit): String {
        val job = currentCoroutineContext()
        val previous = history.flatMap { listOf(Turn(true, it.player), Turn(false, it.answer)) }
        if (nano) {
            // Pass only the bounded transcript from this room, never a cached session from another route.
            val result = try {
                when (status()) {
                    FeatureStatus.AVAILABLE -> {
                        check(nano) { "Выбор модели изменился. Повтори запрос." }
                        withTimeoutOrNull(120_000L) {
                            val generation = currentCoroutineContext()
                            val observer = ReplyObserver({ generation.isActive && enabled && nano }, partial)
                            inference.askNano(Mode.NANO, UUID.randomUUID().toString(),
                                previous, question, system, shortReply = observer)
                        } ?: error("Gemini Nano долго не отвечает. Повтори запрос или выбери GPU.")
                    }
                    FeatureStatus.DOWNLOADABLE -> error("Открой AICore и загрузи Gemini Nano.")
                    FeatureStatus.DOWNLOADING -> error("AICore ещё загружает Gemini Nano.")
                    else -> error("На этом устройстве Gemini Nano пока недоступна. Выбери GPU.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                throw IllegalStateException(if (e is IllegalStateException) e.message ?: help else help, e)
            }
            job.ensureActive()
            requireAccess()
            check(nano) { "Выбор модели изменился. Повтори запрос." }
            check(result.isNotBlank()) { "Gemini Nano не ответила. Измени реплику или выбери GPU." }
            return result
        }
        usedGpu = true
        return inference.askLocal(previous, question, system,
            ReplyObserver({ job.isActive }, partial), waitForEngine = false, requireGpu = true)
    }

    fun release() {
        if (usedGpu) inference.release()
        usedGpu = false
    }
}
