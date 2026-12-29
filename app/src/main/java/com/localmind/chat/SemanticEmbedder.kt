package com.localmind.chat

import android.graphics.Bitmap
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.EmbeddingEngine
import com.google.ai.edge.litertlm.EmbeddingEngineConfig
import com.google.ai.edge.litertlm.EmbeddingOptions
import com.google.ai.edge.litertlm.InputData
import com.google.ai.edge.litertlm.ModelInfo
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** One native encoder per open workspace. Call inference and close on a worker thread. */
internal class SemanticEmbedder(
    private val model: File,
    private val cacheDir: File,
    preferGpu: Boolean,
) : SemanticEncoder, AutoCloseable {
    private var engine: EmbeddingEngine? = null
    private var useGpu = preferGpu
    private var closed = false
    private var limits: Limits? = null

    // The catalog's 740M bundle includes vision. Check the actual tower when opening imported files.
    @Volatile override var supportsImages = true
        private set

    private data class Limits(val maxTokens: Int, val visionTokens: Int?)
    private val options = EmbeddingOptions(normalize = true, insertSpecialTokens = true)
    private val gemmaPrefixes by lazy { isEmbeddingGemma2(model) }

    override suspend fun embedQuery(text: String): FloatArray {
        val content = text.trim()
        return embed(InputData.Text(if (gemmaPrefixes) "task: search result | query: $content" else content))
    }

    override suspend fun embedDocument(text: String): FloatArray {
        val content = text.trim()
        return embed(InputData.Text(if (gemmaPrefixes) "title: none | text: $content" else content))
    }

    override suspend fun embedImage(bitmap: Bitmap): FloatArray {
        currentCoroutineContext().ensureActive()
        val bytes = ByteArrayOutputStream().use { buffer ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, buffer)) { "Не удалось подготовить изображение." }
            buffer.toByteArray()
        }
        return embed(InputData.Image(bytes))
    }

    private fun readLimits(): Limits {
        require(model.isFile) { "Файл модели недоступен. Выберите его заново." }
        val metadata = try {
            ModelInfo.from(model.absolutePath)
        } catch (error: Exception) {
            throw IllegalArgumentException("Не удалось прочитать модель. Выберите исправный файл .litertlm.", error)
        }
        return metadata.use { info ->
            require(info is ModelInfo.Embedding) { "Для поиска нужен файл эмбеддинг-модели." }
            val signatures = info.signatureSelection() ?: intArrayOf()
            val maxTokens = signatures.filter { it in 1..2048 }.maxOrNull()
                ?: signatures.filter { it > 0 }.minOrNull()
                ?: info.maxContextTokens().takeIf { it > 0 }?.coerceAtMost(2048) ?: 2048
            supportsImages = info.inputModalities().vision
            val visionTokens = if (supportsImages) {
                info.visionSignatureSelection()?.filter { it > 0 }?.minOrNull()
                    ?: info.maxVisionTokenBudget().takeIf { it > 0 }
            } else null
            Limits(maxTokens, visionTokens)
        }
    }

    /** Reads only bundle metadata, so the picker can hide image inputs for text encoders. */
    @Synchronized fun inspect(): Boolean {
        check(!closed) { "Поиск уже закрыт." }
        if (limits == null) limits = nativeCall { readLimits() }
        return supportsImages
    }

    private suspend fun embed(input: InputData): FloatArray {
        val context = currentCoroutineContext()
        context.ensureActive()
        return synchronized(this) {
            context.ensureActive()
            inspect()
            val config = checkNotNull(limits)
            require(input !is InputData.Image || supportsImages) { "Эта модель принимает только текст." }
            nativeCall {
                if (useGpu) {
                    try {
                        return@nativeCall compute(input, config)
                    } catch (failure: Exception) {
                        Log.w("SemanticEmbedder", "GPU embedding failed; retrying on CPU", failure)
                    } catch (failure: LinkageError) {
                        Log.w("SemanticEmbedder", "GPU runtime unavailable; retrying on CPU", failure)
                    }
                    releaseEngine()
                    useGpu = false
                    context.ensureActive()
                }
                compute(input, config)
            }
        }
    }

    private inline fun <T> nativeCall(block: () -> T): T = try {
        block()
    } catch (error: LinkageError) {
        throw IllegalStateException("Движок эмбеддингов недоступен на этом устройстве.", error)
    } catch (error: OutOfMemoryError) {
        throw IllegalStateException("Недостаточно памяти для эмбеддинг-модели.", error)
    }

    private fun compute(input: InputData, config: Limits): FloatArray {
        val active = engine ?: run {
            val backend = if (useGpu) Backend.GPU() else Backend.CPU()
            val cache = File(cacheDir, "${model.nameWithoutExtension}-${if (useGpu) "gpu" else "cpu"}-${config.maxTokens}-${config.visionTokens}")
            check(cache.isDirectory || cache.mkdirs()) { "Не удалось создать кэш модели." }
            EmbeddingEngine(EmbeddingEngineConfig(
                modelPath = model.absolutePath,
                backend = backend,
                visionBackend = if (supportsImages) Backend.CPU() else null,
                cacheDir = cache.absolutePath,
                maxInputLength = config.maxTokens,
                visionTokensPerImage = config.visionTokens,
            )).also {
                it.initialize()
                engine = it
            }
        }
        return active.computeEmbedding(listOf(input), options).embedding
    }

    private fun releaseEngine() {
        val active = engine
        engine = null
        active?.close()
    }

    @Synchronized override fun close() {
        if (closed) return
        closed = true
        releaseEngine()
    }
}
