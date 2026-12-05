package com.example.sdide.data

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.LinkedHashMap
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ImportedProject(
  val files: LinkedHashMap<String, String>,
  val entryFile: String,
)

object SdProjectArchive {
  const val ENTRY_FILE = ".sdide_entry"
  private const val MAX_ENTRIES = 128
  private const val MAX_FILE_BYTES = 1_048_576
  private const val MAX_TOTAL_BYTES = 4_194_304
  private const val MAX_ENTRY_FILE_BYTES = 256

  fun write(files: Map<String, String>, entryFile: String, output: OutputStream) {
    val codeFiles = files.filterKeys(::isSupportedCodeFile)
    require(codeFiles.isNotEmpty()) { "Dự án không có tệp mã nguồn để xuất." }
    require(codeFiles.size < MAX_ENTRIES) { "Dự án có quá nhiều tệp để xuất." }
    require(entryFile in codeFiles) { "Không tìm thấy tệp chạy chính '$entryFile' trong dự án." }

    ZipOutputStream(output).use { zip ->
      var totalBytes = 0
      codeFiles.toSortedMap().forEach { (name, content) ->
        require(isSafeFileName(name)) { "Tên tệp không hợp lệ: '$name'." }
        val data = content.toByteArray(StandardCharsets.UTF_8)
        require(data.size <= MAX_FILE_BYTES) { "Tệp '$name' vượt quá giới hạn 1 MiB." }
        totalBytes += data.size
        require(totalBytes <= MAX_TOTAL_BYTES) { "Dự án vượt quá giới hạn tổng 4 MiB." }
        zip.putNextEntry(ZipEntry(name).apply { time = 0L })
        zip.write(data)
        zip.closeEntry()
      }
      zip.putNextEntry(ZipEntry(ENTRY_FILE).apply { time = 0L })
      zip.write(entryFile.toByteArray(StandardCharsets.UTF_8))
      zip.closeEntry()
    }
  }

  fun read(input: InputStream): ImportedProject {
    val files = LinkedHashMap<String, String>()
    var entryFile: String? = null
    var entryCount = 0
    var totalBytes = 0

    ZipInputStream(input).use { zip ->
      while (true) {
        val entry = zip.nextEntry ?: break
        entryCount++
        require(entryCount <= MAX_ENTRIES) { "Dự án ZIP có quá nhiều mục." }
        require(!entry.isDirectory) { "Dự án ZIP phải chứa tệp mã ở thư mục gốc." }
        val name = entry.name
        require('/' !in name && '\\' !in name && (name == ENTRY_FILE || isSafeFileName(name))) {
          "Đường dẫn trong ZIP không hợp lệ: '$name'."
        }

        when {
          name == ENTRY_FILE -> {
            require(entryFile == null) { "Dự án ZIP có nhiều tệp khai báo entry." }
            val data = readBounded(zip, MAX_ENTRY_FILE_BYTES)
            totalBytes += data.size
            entryFile = String(data, StandardCharsets.UTF_8).trim()
          }
          isSupportedCodeFile(name) -> {
            require(name !in files) { "Tệp '$name' xuất hiện nhiều lần trong ZIP." }
            require(files.size < MAX_ENTRIES - 1) { "Dự án ZIP có quá nhiều tệp mã nguồn." }
            val data = readBounded(zip, MAX_FILE_BYTES)
            totalBytes += data.size
            require(totalBytes <= MAX_TOTAL_BYTES) { "Dự án ZIP vượt quá giới hạn tổng 4 MiB." }
            files[name] = String(data, StandardCharsets.UTF_8)
          }
          else -> throw IllegalArgumentException("Định dạng dự án không hỗ trợ mục '$name'.")
        }
        zip.closeEntry()
      }
    }

    require(files.keys.any(::isRunnableSourceFile)) {
      "Dự án ZIP cần có ít nhất một tệp .sd, .sdpp, .sdall, .sdm hoặc .sdme."
    }
    val selectedEntry = entryFile?.takeIf { it in files && isRunnableSourceFile(it) }
      ?: files.keys.first(::isRunnableSourceFile)
    return ImportedProject(files, selectedEntry)
  }

  fun isSupportedCodeFile(name: String): Boolean =
    name.endsWith(".sd", ignoreCase = true) ||
      name.endsWith(".sdpp", ignoreCase = true) ||
      name.endsWith(".sdall", ignoreCase = true) ||
    name.endsWith(".sdm", ignoreCase = true) ||
    name.endsWith(".sdme", ignoreCase = true) ||
      name.endsWith(".txt", ignoreCase = true)

  private fun isRunnableSourceFile(name: String): Boolean =
    name.endsWith(".sd", ignoreCase = true) ||
      name.endsWith(".sdpp", ignoreCase = true) ||
    name.endsWith(".sdall", ignoreCase = true) ||
    name.endsWith(".sdm", ignoreCase = true) ||
    name.endsWith(".sdme", ignoreCase = true)

  private fun isSafeFileName(name: String): Boolean =
    name.isNotBlank() &&
      name != "." &&
      name != ".." &&
      name != ENTRY_FILE &&
      name.none { it.isISOControl() }

  private fun readBounded(input: InputStream, limit: Int): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var count = 0
    while (true) {
      val read = input.read(buffer)
      if (read < 0) break
      count += read
      require(count <= limit) { "Một tệp trong dự án ZIP vượt quá giới hạn cho phép." }
      output.write(buffer, 0, read)
    }
    return output.toByteArray()
  }
}
