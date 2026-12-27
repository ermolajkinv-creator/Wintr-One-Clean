package com.localmind.chat

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import java.io.File
import java.util.concurrent.CancellationException

/** Create, use and close the engine on the same inference worker. */
internal object TerraCodeGpu {
    internal fun config(file: File, cacheDir: File, maxTokens: Int?) = EngineConfig(
        modelPath = file.path,
        backend = Backend.GPU(),
        maxNumTokens = maxTokens,
        cacheDir = cacheDir.path
    )

    fun load(file: File, cacheDir: File, maxTokens: Int? = null): Engine {
        require(file.isFile && file.canRead()) { "Файл модели недоступен. Выберите его заново." }
        var runtime: Engine? = null
        try {
            runtime = Engine(config(file, cacheDir, maxTokens))
            runtime.initialize()
            return runtime
        } catch (failure: Throwable) {
            if (runtime != null) {
                try {
                    if (runtime.isInitialized()) runtime.close()
                } catch (cleanup: Throwable) {
                    failure.addSuppressed(cleanup)
                }
            }
            if (failure is CancellationException || (failure !is Exception && failure !is LinkageError)) throw failure
            throw IllegalStateException(
                "Не удалось запустить модель на GPU. Проверьте поддержку GPU и попробуйте меньшую модель .litertlm.",
                failure
            )
        }
    }
}
