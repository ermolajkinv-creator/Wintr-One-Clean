package com.localmind.chat

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FilterOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/** Flat text projects in a dedicated directory under the app's private filesDir. */
internal class TerraProjects(val root: File) {
    companion object {
        const val MAX_FILE_BYTES = 128 * 1024
        const val MAX_PROJECT_BYTES = 2 * 1024 * 1024
        private const val MAX_FILES = 128
        private const val STAGING = ".terra-"
        private val validName = Regex("""[\p{L}\p{M}\p{N}_. +()\-]+""")
        // Multiple activities can edit the same private directory in this process.
        private val lock = Any()
    }

    private fun checked(name: String): String {
        require(name.length in 1..96 && name == name.trim() && !name.endsWith('.') &&
            !name.startsWith(STAGING) && validName.matches(name) && name.toByteArray().size <= 240) {
            "Проверьте имя. Используйте буквы, цифры, пробелы, точки, скобки и знаки +, - или _."
        }
        return name
    }

    private inline fun <T> access(block: () -> T): T = synchronized(lock) {
        try {
            if (!Files.exists(root.toPath(), NOFOLLOW_LINKS)) Files.createDirectories(root.toPath())
            require(Files.isDirectory(root.toPath(), NOFOLLOW_LINKS)) { "Папка проектов недоступна." }
            block()
        } catch (e: ZipException) {
            throw IllegalArgumentException("Проверьте ZIP. Нужен целый архив без пароля.", e)
        } catch (e: IOException) {
            throw IllegalStateException("Ошибка чтения или записи. Проверьте файл и свободное место.", e)
        } catch (e: SecurityException) {
            throw IllegalStateException("Нет доступа к файлу. Выберите его заново.", e)
        }
    }

    private fun directory(project: String) = File(root, checked(project)).also {
        require(Files.isDirectory(it.toPath(), NOFOLLOW_LINKS)) { "Проект недоступен." }
    }

    private fun existing(dir: File, name: String) = File(dir, checked(name)).also {
        require(Files.isRegularFile(it.toPath(), NOFOLLOW_LINKS)) { "Файл недоступен." }
    }

    private fun unused(dir: File, name: String) = File(dir, checked(name)).also {
        require(Files.notExists(it.toPath(), NOFOLLOW_LINKS)) { "Имя «$name» уже занято." }
    }

    private fun children(dir: File) = dir.list()?.sortedWith(String.CASE_INSENSITIVE_ORDER)
        ?: error("Не удалось открыть папку.")

    private fun entries(dir: File) = children(dir).map { existing(dir, it) }

    fun projects(): List<String> = access {
        children(root).filter { !it.startsWith(STAGING) && Files.isDirectory(File(root, it).toPath(), NOFOLLOW_LINKS) }
    }

    fun files(project: String): List<String> = access { entries(directory(project)).map { it.name } }

    private fun encode(text: String): ByteArray {
        require(text.length <= MAX_FILE_BYTES) { "Размер файла ограничен 128 КБ." }
        val bytes = text.toByteArray()
        require(bytes.size <= MAX_FILE_BYTES) { "Размер файла ограничен 128 КБ." }
        require('\u0000' !in text && bytes.toString(Charsets.UTF_8) == text) { "Нужен текст в UTF-8." }
        return bytes
    }

    private fun decode(bytes: ByteArray): String {
        val text = bytes.toString(Charsets.UTF_8)
        require('\u0000' !in text && text.toByteArray().contentEquals(bytes)) { "Нужен текст в UTF-8." }
        return text
    }

    private fun checkSize(files: Int, bytes: Long) {
        require(files <= MAX_FILES && bytes <= MAX_PROJECT_BYTES) { "В проекте допустимо до 128 файлов и 2 МБ текста." }
    }

    private fun copy(input: InputStream, output: OutputStream, limit: Int) {
        val buffer = ByteArray(8192)
        var size = 0
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            size += n
            require(size <= limit) {
                if (limit == MAX_FILE_BYTES) "Размер файла ограничен 128 КБ." else "ZIP должен быть меньше 4 МБ."
            }
            output.write(buffer, 0, n)
        }
    }

    private fun bytes(input: InputStream) = ByteArrayOutputStream().also {
        copy(input, it, MAX_FILE_BYTES)
    }.toByteArray()

    private fun load(file: File) = Files.newInputStream(file.toPath(), NOFOLLOW_LINKS).use { bytes(it) }

    fun read(project: String, name: String): String = access { decode(load(existing(directory(project), name))) }

    fun createProject(project: String, starter: Map<String, String> = emptyMap()) = access {
        val dest = unused(root, project)
        val stage = Files.createTempDirectory(root.toPath(), STAGING).toFile()
        try {
            var total = 0L
            for ((name, text) in starter) {
                val data = encode(text)
                total += data.size
                checkSize(starter.size, total)
                unused(stage, name).writeBytes(data)
            }
            Files.move(stage.toPath(), dest.toPath(), ATOMIC_MOVE)
        } finally {
            // Only our validated files can exist here. Never recurse into an unexpected link.
            stage.listFiles()?.forEach { it.delete() }
            stage.delete()
        }
        Unit
    }

    fun renameProject(project: String, newName: String) = access {
        val source = directory(project)
        if (project != newName) Files.move(source.toPath(), unused(root, newName).toPath(), ATOMIC_MOVE)
        Unit
    }

    fun deleteProject(project: String) = access {
        val dir = directory(project)
        val files = entries(dir)
        files.forEach { Files.delete(it.toPath()) }
        Files.delete(dir.toPath())
    }

    fun save(project: String, name: String, text: String) = write(project, name, text, replace = true)

    fun createFile(project: String, name: String, text: String = "") = write(project, name, text, replace = false)

    private fun write(project: String, name: String, text: String, replace: Boolean) = access {
        val dir = directory(project)
        val dest = if (replace) File(dir, checked(name)) else unused(dir, name)
        val data = encode(text)
        val others = entries(dir).filter { it.name != name }
        checkSize(others.size + 1, data.size + others.sumOf { it.length() })
        // A failed save must leave the previous text intact.
        val stage = Files.createTempFile(root.toPath(), STAGING, null)
        try {
            stage.toFile().writeBytes(data)
            Files.move(stage, dest.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(stage)
        }
        Unit
    }

    fun renameFile(project: String, name: String, newName: String) = access {
        val dir = directory(project)
        val file = existing(dir, name)
        if (name != newName) Files.move(file.toPath(), unused(dir, newName).toPath(), ATOMIC_MOVE)
        Unit
    }

    fun deleteFile(project: String, name: String) = access {
        Files.delete(existing(directory(project), name).toPath())
    }

    /** Caller owns the stream. Never unpack archive paths or attributes onto disk. */
    fun importZip(project: String, input: InputStream) = access {
        unused(root, project)
        val archive = Files.createTempFile(root.toPath(), STAGING, ".zip")
        try {
            Files.newOutputStream(archive).use { copy(input, it, 4 * 1024 * 1024) }
            val texts = linkedMapOf<String, String>()
            ZipFile(archive.toFile()).use { zip ->
                require(zip.size() <= MAX_FILES + 1) { "В архиве слишком много файлов." }
                var prefix: String? = null
                var total = 0L
                val iterator = zip.entries()
                while (iterator.hasMoreElements()) {
                    val entry = iterator.nextElement()
                    val path = entry.name
                    val folder = if ('/' in path) checked(path.substringBefore('/')) + "/" else ""
                    require(prefix == null || prefix == folder) { "Сложите все файлы в одну папку." }
                    prefix = folder
                    val name = path.removePrefix(folder)
                    if (entry.isDirectory && name.isEmpty() && entry.size == 0L) continue
                    checked(name)
                    require(name !in texts) { "Имя «$name» повторяется в архиве." }
                    val data = zip.getInputStream(entry).use { bytes(it) }
                    require(entry.size == data.size.toLong() && entry.crc == CRC32().apply { update(data) }.value) {
                        "Повреждён файл «$name»."
                    }
                    total += data.size
                    checkSize(texts.size + 1, total)
                    texts[name] = decode(data)
                }
            }
            createProject(project, texts)
        } finally {
            Files.deleteIfExists(archive)
        }
    }

    /** Finish the ZIP without closing the caller's document stream. */
    fun exportZip(project: String, output: OutputStream) = access {
        val files = entries(directory(project))
        checkSize(files.size, files.sumOf { it.length() })
        ZipOutputStream(object : FilterOutputStream(output) {
            override fun write(b: ByteArray, off: Int, len: Int) = out.write(b, off, len)
            override fun close() = flush()
        }).use { zip ->
            for (file in files) {
                val data = load(file)
                decode(data)
                zip.putNextEntry(ZipEntry(file.name))
                zip.write(data)
                zip.closeEntry()
            }
        }
    }
}
