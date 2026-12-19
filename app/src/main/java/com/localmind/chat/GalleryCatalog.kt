package com.localmind.chat

/** File identity and budgets refer to the mobile conversion, which may have a shorter window than the base model. */
internal data class GalleryModel(
    val name: String,
    val fileName: String,
    val downloadUrl: String?,
    val contextTokens: Int?,
    val defaultTokens: Int?,
    val localText: Boolean,
    val sizeBytes: Long? = null,
    val gated: Boolean = false,
    val handoffName: String? = name,
)

internal data class GalleryTask(
    val id: String,
    val title: String,
    val description: String,
    val models: List<GalleryModel>,
    val browserUrl: String? = null,
    val deviceDependent: Boolean = false,
)

/**
 * The public Android 1.0.24 allowlist supplies file revisions, byte sizes and default engine windows:
 * https://github.com/google-ai-edge/gallery/blob/515ae86ad49c2a77b5aa2dccceaed127bd475317/model_allowlists/1_0_24.json
 * Task IDs / model names are the Gallery navigation keys (including llm_medgemma_studio in the distributed APK).
 * Keep one file identity across tasks. Actual availability also depends on the Gallery build, chipset and installed files.
 */
internal object GalleryCatalog {
    private fun hf(repository: String, revision: String, file: String) =
        "https://huggingface.co/$repository/resolve/$revision/$file"

    private val gemma4E2 = GalleryModel(
        "Gemma-4-E2B-it", "gemma-4-E2B-it.litertlm",
        hf("litert-community/gemma-4-E2B-it-litert-lm", "6e5c4f1e395deb959c494953478fa5cec4b8008f", "gemma-4-E2B-it.litertlm"),
        contextTokens = 32000, defaultTokens = 4000, localText = true, sizeBytes = 2_588_147_712L,
    )
    private val gemma4E4 = GalleryModel(
        "Gemma-4-E4B-it", "gemma-4-E4B-it.litertlm",
        hf("litert-community/gemma-4-E4B-it-litert-lm", "28299f30ee4d43294517a4ac93abd6163412f07f", "gemma-4-E4B-it.litertlm"),
        contextTokens = 32000, defaultTokens = 4000, localText = true, sizeBytes = 3_659_530_240L,
    )
    // Supported input sizes for the embedding conversion: https://huggingface.co/litert-community/embeddinggemma-2-740m-litert-lm
    val embedding = GalleryModel(
        "EmbeddingGemma-2", "embeddinggemma-2-740m.litertlm",
        hf("litert-community/embeddinggemma-2-740m-litert-lm", "86b903a293f96d042bb92e1b7af333d94114458f", "embeddinggemma-2-740m.litertlm"),
        contextTokens = 8192, defaultTokens = null, localText = false, sizeBytes = 484_622_336L,
    )
    private val gemma3nE2 = GalleryModel(
        "Gemma-3n-E2B-it", "gemma-3n-E2B-it-int4.litertlm",
        hf("google/gemma-3n-E2B-it-litert-lm", "ba9ca88da013b537b6ed38108be609b8db1c3a16", "gemma-3n-E2B-it-int4.litertlm"),
        contextTokens = 4096, defaultTokens = 4096, localText = true, sizeBytes = 3_655_827_456L,
        gated = true,
    )
    private val gemma3nE4 = GalleryModel(
        "Gemma-3n-E4B-it", "gemma-3n-E4B-it-int4.litertlm",
        hf("google/gemma-3n-E4B-it-litert-lm", "297ed75955702dec3503e00c2c2ecbbf475300bc", "gemma-3n-E4B-it-int4.litertlm"),
        contextTokens = 4096, defaultTokens = 4096, localText = true, sizeBytes = 4_919_541_760L,
        gated = true,
    )
    private val gemma3 = GalleryModel(
        "Gemma3-1B-IT", "gemma3-1b-it-int4.litertlm",
        hf("litert-community/Gemma3-1B-IT", "42d538a932e8d5b12e6b3b455f5572560bd60b2c", "gemma3-1b-it-int4.litertlm"),
        contextTokens = null, defaultTokens = 1024, localText = true, sizeBytes = 584_417_280L,
        gated = true,
    )
    private val garden = GalleryModel(
        "TinyGarden-270M", "tiny_garden_q8_ekv1024.litertlm",
        hf("litert-community/functiongemma-270m-ft-tiny-garden", "c205853ff82da86141a1105faa2344a8b176dfe7", "tiny_garden_q8_ekv1024.litertlm"),
        contextTokens = null, defaultTokens = 1024, localText = true, sizeBytes = 288_964_608L,
        gated = true,
    )
    private val actions = GalleryModel(
        "MobileActions-270M", "mobile_actions_q8_ekv1024.litertlm",
        hf("litert-community/functiongemma-270m-ft-mobile-actions", "38942192c9b723af836d489074823ff33d4a3e7a", "mobile_actions_q8_ekv1024.litertlm"),
        contextTokens = null, defaultTokens = 1024, localText = true, sizeBytes = 288_964_608L,
        gated = true,
    )
    private val segmenter = GalleryModel(
        "Magic touch", "interactive_segmentation.task",
        "https://storage.googleapis.com/mediapipe-models/interactive_segmenter_v2/magic_touch/int8/latest/interactive_segmentation.task",
        contextTokens = null, defaultTokens = null, localText = false, sizeBytes = 30_525_312L,
    )
    // Gallery resolves its NPU file per chipset. The released SM8850 card is present in the official HF tree.
    // Other NPU variants are selected by Gallery when the task opens on the device.
    private val embeddingNpu = GalleryModel(
        "EmbeddingGemma-2 NPU", "embeddinggemma-2-740m_Qualcomm_SM8850.litertlm",
        hf("litert-community/embeddinggemma-2-740m-litert-lm", "8e39b14c46793eb93dbcda2aa21c6c7bf9779689",
            "embeddinggemma-2-740m_Qualcomm_SM8850.litertlm"),
        contextTokens = null, defaultTokens = null, localText = false, sizeBytes = 559_448_064L,
        handoffName = null,
    )
    // Published LiteRT limit, distinct from the 128K base architecture / recommended 8K setting:
    // https://developers.google.com/edge/litert-lm/models/medgemma-2
    private val medGemma = GalleryModel(
        "MedGemma-2-E4B", "medgemma-2-e4b-it.litertlm",
        hf("litert-community/medgemma-2-e4b-it-litert-lm", "077ef7b1dcf9f25bc846966d45fbe7f9264a3ddc",
            "medgemma-2-e4b-it.litertlm"),
        contextTokens = 32768, defaultTokens = null, localText = true, sizeBytes = 4_692_606_976L,
        gated = true,
    )

    private val chat = listOf(gemma4E2, gemma4E4, gemma3nE2, gemma3nE4, gemma3)
    private val visionAudio = listOf(gemma4E2, gemma4E4, gemma3nE2, gemma3nE4)
    private val agent = listOf(gemma4E2, gemma4E4)
    private val retrieval = listOf(embedding)

    val tasks: List<GalleryTask> = listOf(
        GalleryTask("llm_chat", "AI Chat", "Чат с локальной моделью", chat),
        GalleryTask("llm_agent_chat", "Agent Skills", "Инструменты и навыки Gallery", agent),
        GalleryTask("smart_album", "Мгновенный поиск медиаобъектов", "Поиск фотографий по описанию", retrieval, deviceDependent = true),
        GalleryTask("video_moment_finder", "Video Moment Finder", "Поиск эпизодов в видео", retrieval, deviceDependent = true),
        GalleryTask("llm_ask_image", "Ask Image", "Вопросы по фотографиям", visionAudio),
        GalleryTask("llm_ask_audio", "Audio Scribe", "Расшифровка и перевод аудио", visionAudio),
        GalleryTask("llm_prompt_lab", "Prompt Lab", "Один запрос с настройками генерации", chat, deviceDependent = true),
        GalleryTask("llm_tiny_garden", "Tiny Garden", "Управление виртуальным садом", listOf(garden)),
        GalleryTask("llm_mobile_actions", "Mobile Actions", "Команды для действий на устройстве", listOf(actions)),
        GalleryTask("mp_scrapbook", "Scrapbook", "Вырезание объектов на фотографиях", listOf(segmenter)),
        GalleryTask("llm_xr_language_teacher", "XR Language Teacher", "Изучение языков с камерой", agent),
        GalleryTask("llm_medgemma_studio", "Biosafety Docs Demo", "Справочная демонстрация Google с MedGemma", listOf(medGemma),
            "https://developers.googleblog.com/bringing-health-ai-to-the-edge-with-medgemma-2/"),
        GalleryTask("decision_lab", "Decision Lab", "Классификация с помощью эмбеддингов", listOf(embedding, embeddingNpu), deviceDependent = true),
    )

    val models = tasks.flatMap { it.models }.distinctBy { it.name }

    fun byFileName(name: String): GalleryModel? = models.firstOrNull {
        it.fileName.equals(name.substringAfterLast('/'), ignoreCase = true)
    }
}
