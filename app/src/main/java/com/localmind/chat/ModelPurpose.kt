package com.localmind.chat

import com.google.ai.edge.litertlm.BackendType
import com.google.ai.edge.litertlm.Modality
import com.google.ai.edge.litertlm.ModelInfo
import java.io.EOFException
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal enum class ModelPurpose { CHAT, SEMANTIC, OTHER }

internal fun modelPurposeByName(name: String): ModelPurpose {
    if (name.equals(GalleryCatalog.embedding.fileName, ignoreCase = true)) return ModelPurpose.SEMANTIC
    if (name.contains("embedding", ignoreCase = true) || name.contains("embed-text", ignoreCase = true) ||
        GalleryCatalog.byFileName(name)?.localText == false) return ModelPurpose.OTHER
    return ModelPurpose.CHAT
}

// The published generic 740M bundle and Qualcomm-only variant carry different container UUIDs.
private const val GEMMA2_UUID = "6d5a956b-66b2-4b3f-a76c-c02d44bc73b2"
private const val GEMMA2_NPU_UUID = "fd455ec1-5ae9-4a25-98ae-b70cc3e124b7"
private val uuidPattern = Regex("(?i)[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}")

internal fun isEmbeddingGemma2(file: File): Boolean = liteBundleHeader(file)?.contains(GEMMA2_UUID) == true

internal fun semanticSpaceKey(file: File, fallbackId: String): String {
    val header = liteBundleHeader(file)
    val uuids = header?.let { uuidPattern.findAll(it).map { m -> m.value.lowercase(java.util.Locale.ROOT) }.distinct().toList() }
    return "retrieval-v1:" + (uuids?.singleOrNull() ?: "import:$fallbackId")
}

internal fun modelPurpose(file: File, name: String, format: String): ModelPurpose {
    val named = modelPurposeByName(name)
    if (format != "litertlm") return named
    val metadata = liteBundleHeader(file) ?: return named
    if (GEMMA2_UUID in metadata) return ModelPurpose.SEMANTIC
    if (GEMMA2_NPU_UUID in metadata) return ModelPurpose.OTHER
    // Older LLM bundles may lack typed model info but still have runnable prefill/decode sections.
    if ("tf_lite_prefill_decode" in metadata) return if (named == ModelPurpose.CHAT) named else ModelPurpose.OTHER
    val fallback = if ("tf_lite_text_encoder" in metadata) ModelPurpose.OTHER else named
    return try {
        ModelInfo.from(file.absolutePath).use { info ->
            if (info !is ModelInfo.Embedding) return@use fallback
            val backends = info.supportedBackends(Modality.TEXT)
            if (backends.isEmpty() || BackendType.CPU in backends || BackendType.GPU in backends)
                ModelPurpose.SEMANTIC else ModelPurpose.OTHER
        }
    } catch (_: Exception) {
        fallback
    } catch (_: LinkageError) {
        fallback
    }
}

// Inspect the bounded container header only. It precedes the model weights and tokenizer.
private fun liteBundleHeader(file: File): String? = try {
    RandomAccessFile(file, "r").use { input ->
        if (input.length() < 32) return null
        val prefix = ByteArray(32).also { input.readFully(it) }
        if (String(prefix, 0, 8, Charsets.US_ASCII) != "LITERTLM") return null
        val end = ByteBuffer.wrap(prefix).order(ByteOrder.LITTLE_ENDIAN).getLong(24)
        if (end !in 33L..minOf(input.length(), 131072L)) return null
        String(ByteArray(end.toInt() - 32).also { input.readFully(it) }, Charsets.ISO_8859_1)
    }
} catch (_: EOFException) {
    null
}
