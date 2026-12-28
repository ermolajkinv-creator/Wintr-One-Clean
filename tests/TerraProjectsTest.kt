package com.localmind.chat

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Compile with TerraProjects.kt and run on the JVM. No Android framework required. */
fun main() {
    val temp = Files.createTempDirectory("terra-test-").toFile()
    val root = File(temp, "projects")
    val store = TerraProjects(root)
    val demo = "Мой проект (М+1)"
    val page = "тест.html"
    val greeting = "<h1>Привет! 🌎</h1>\n"
    var refused = 0

    fun fails(run: () -> Unit) {
        val error = runCatching(run).exceptionOrNull()
        check(error is Exception && !error.message.isNullOrBlank()) { "Expected rejection, got $error" }
        refused++
    }

    fun zip(vararg files: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { writer ->
            for ((path, bytes) in files) {
                writer.putNextEntry(ZipEntry(path))
                writer.write(bytes)
                writer.closeEntry()
            }
        }
        return out.toByteArray()
    }

    fun badZip(raw: ByteArray) {
        fails { store.importZip("ошибка", raw.inputStream()) }
        check("ошибка" !in store.projects())
    }

    try {
        check(store.projects().isEmpty())
        store.createProject(demo, mapOf(page to greeting))
        store.createProject("Empty")
        check(store.projects().toSet() == setOf(demo, "Empty"))
        fails { store.createProject(demo) }
        fails { store.createProject("Bad", mapOf("ok" to "before failure", "../bad" to "")) }
        check("Bad" !in store.projects())
        check(store.read(demo, page) == greeting)
        store.createFile(demo, "test.css")
        store.createFile("Empty", page, "another")
        fails { store.createFile(demo, page, "replace") }
        fails { store.renameFile(demo, "test.css", page) }
        fails { store.renameProject(demo, "Empty") }
        store.renameFile(demo, "test.css", "main.css")
        store.save(demo, "main.css", "body { color: red }")
        store.save(demo, "script.js", "")
        store.deleteFile(demo, "script.js")
        check(store.files(demo) == listOf("main.css", page))
        check(store.read("Empty", page) == "another")
        check(store.read(demo, page) == greeting)

        val badNames = listOf("", " ", ".", "..", ".terra-stage", "x/y", "x\\y", "x.", "x\r", "/tmp", "a\u0000", "a\u202Ejs", "a".repeat(97))
        for (bad in badNames) {
            fails { store.save(demo, bad, "") }
            fails { store.createProject(bad) }
        }
        for (bad in listOf("а".repeat(65537), "text\u0000text", "\uD800")) fails { store.save(demo, page, bad) }
        check(store.read(demo, page) == greeting)

        val block = "я".repeat(65536)
        store.createProject("Full", (0..15).associate { it.toString() to block })
        store.save("Full", "0", block)
        fails { store.createFile("Full", "16", "x") }
        store.save("Full", "1", "")
        store.save("Full", "16", block)
        check(store.read("Full", "16") == block)
        store.deleteProject("Full")
        fails { store.createProject("Too many", (0..128).associate { it.toString() to "" }) }

        val out = object : ByteArrayOutputStream() { override fun close() = error("stream closed") }
        store.exportZip(demo, out)
        val input = object : ByteArrayInputStream(out.toByteArray()) { override fun close() = error("stream closed") }
        store.importZip("Copy", input)
        fails { store.importZip("Copy", out.toByteArray().inputStream()) }
        store.renameProject("Copy", "Копия")
        check(store.files("Копия") == store.files(demo))
        for (name in store.files(demo)) check(store.read("Копия", name) == store.read(demo, name))
        val data = greeting.toByteArray()
        store.importZip("Wrapped", zip("folder/" to byteArrayOf(), "folder/$page" to data).inputStream())
        check(store.read("Wrapped", page) == greeting)

        for (path in listOf("../x", "/x", "./x", "x/../y", "x\\y", "x//file", "a/b/c")) badZip(zip(path to data))
        badZip(zip("ok" to data, "bad/x" to data))
        badZip(zip("folder/" to byteArrayOf(), "other/y" to data))
        badZip(zip("bad" to byteArrayOf(0xC0.toByte())))
        badZip(zip("bad" to byteArrayOf(0, 0, 1)))
        badZip(zip("big" to ByteArray(TerraProjects.MAX_FILE_BYTES + 1)))
        badZip(zip(*(1..17).map { "$it" to block.toByteArray() }.toTypedArray()))
        badZip(out.toByteArray().copyOf(out.size() - 3))
        badZip(ByteArray(4 * 1024 * 1024 + 1))
        badZip("not a zip".toByteArray())

        val outside = File(temp, "outside").apply { mkdir() }
        val secret = File(outside, "private").apply { writeText("unchanged") }
        val link = File(root, "indirect").toPath()
        val linkFile = File(File(root, demo), "private").toPath()
        Files.createSymbolicLink(link, outside.toPath())
        Files.createSymbolicLink(linkFile, secret.toPath())
        try {
            fails { store.read("indirect", "private") }
            fails { store.createProject("indirect") }
            fails { store.read(demo, "private") }
            fails { store.save(demo, "private", "must fail") }
            fails { store.exportZip(demo, ByteArrayOutputStream()) }
            fails { store.deleteProject(demo) }
            fails { TerraProjects(link.toFile()).createProject("x") }
            check(secret.readText() == "unchanged")
        } finally {
            Files.delete(linkFile)
            Files.delete(link)
        }
        store.deleteProject(demo)
        check(root.list().orEmpty().toSet() == setOf("Копия", "Wrapped", "Empty"))
        println("PASS: file/project CRUD, exact UTF-8 limits, ZIP round trip and $refused rejected inputs")
    } finally {
        temp.deleteRecursively()
    }
}
