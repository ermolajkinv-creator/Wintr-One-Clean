package com.localmind.chat

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.InputStream
import java.net.URI
import javax.net.ssl.HttpsURLConnection

internal class HuggingFaceModel private constructor(private val uri: URI, val name: String) {
    suspend fun download(destination: File, progress: suspend (Long, Long) -> Unit) {
        var url = uri.toURL()
        repeat(6) {
            val connection = url.openConnection() as HttpsURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 15_000
                connection.readTimeout = 30_000
                connection.setRequestProperty("Accept-Encoding", "identity")
                when (val code = connection.responseCode) {
                    301, 302, 303, 307, 308 -> {
                        val location = checkNotNull(connection.getHeaderField("Location"))
                        url = URI(url.toString()).resolve(location).toURL()
                        check(url.protocol == "https" && url.userInfo == null) {
                            "Hugging Face перенаправил на неподдерживаемый адрес"
                        }
                    }
                    200 -> {
                        val expected = connection.contentLengthLong
                        check(expected <= destination.parentFile!!.usableSpace) {
                            "Недостаточно места для скачивания модели"
                        }
                        val context = currentCoroutineContext()
                        var lastUpdate: Long? = null
                        val size = connection.inputStream.use { input ->
                            copyLocalModel(input, destination, name) { received ->
                                context.ensureActive()
                                val now = System.nanoTime() / 1_000_000
                                if (lastUpdate?.let { now - it >= 400 } != false) {
                                    progress(received, expected)
                                    lastUpdate = now
                                }
                            }
                        }
                        check(expected < 0 || expected == size) { "Модель скачана не полностью" }
                        return
                    }
                    401, 403 -> error("Hugging Face требует доступ к этому файлу. Выберите общедоступную модель")
                    404 -> error("Файл на Hugging Face не найден")
                    else -> error("Hugging Face вернул HTTP $code")
                }
            } finally {
                connection.disconnect()
            }
        }
        error("Слишком много перенаправлений Hugging Face")
    }

    companion object {
        fun parse(link: String): HuggingFaceModel? {
            val source = runCatching { URI(link.trim()) }.getOrNull() ?: return null
            if (source.scheme != "https" || source.host != "huggingface.co" ||
                source.userInfo != null || source.port != -1
            ) return null
            val path = source.rawPath.split('/')
            val action = when {
                path.size >= 6 && path[3] in listOf("blob", "resolve") -> 3
                path.size >= 5 && path[2] in listOf("blob", "resolve") -> 2
                else -> return null
            }
            if (path.drop(1).any { it.isEmpty() }) return null
            val name = source.path.substringAfterLast('/')
            if (!name.endsWith(".litertlm", true) && !name.endsWith(".gguf", true)) return null
            val resolvePath = path.toMutableList().apply { this[action] = "resolve" }.joinToString("/")
            return HuggingFaceModel(URI("https://huggingface.co$resolvePath"), name)
        }
    }
}

internal inline fun copyLocalModel(
    input: InputStream,
    destination: File,
    name: String,
    onBytesCopied: (Long) -> Unit = {}
): Long {
    val stream = DataInputStream(input)
    val signature = "LITERTLM".toByteArray(Charsets.US_ASCII)
    val header = ByteArray(signature.size)
    try {
        stream.readFully(header)
    } catch (_: EOFException) {
        throw IllegalArgumentException("Файл модели неполный")
    }
    val valid = if (name.endsWith(".gguf", true)) {
        header.sliceArray(0..3).contentEquals("GGUF".toByteArray()) && header[4].toInt() in 2..3 && header.drop(5).all { it.toInt() == 0 }
    } else header.contentEquals(signature)
    require(valid) { "Формат файла не совпадает с расширением модели" }

    var copied = header.size.toLong()
    destination.outputStream().use { output ->
        output.write(header)
        val buffer = ByteArray(128 * 1024)
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            output.write(buffer, 0, count)
            copied += count
            onBytesCopied(copied)
        }
    }
    require(copied > header.size) { "Файл модели неполный" }
    return copied
}
