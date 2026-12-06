package com.example.sdide.desktop

import com.example.sdide.data.CurriculumExamples
import com.example.sdide.data.SampleProject
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.util.LinkedHashMap

class DesktopWorkspace private constructor(
  val root: Path,
  val files: LinkedHashMap<String, String>,
  var mainFile: String?,
) {
  val name: String
    get() = root.fileName?.toString() ?: "Sd IDE"

  fun saveFile(relativePath: String, content: String) {
    val file = resolveSafe(relativePath)
    Files.createDirectories(file.parent)
    Files.writeString(
      file,
      content,
      StandardOpenOption.CREATE,
      StandardOpenOption.TRUNCATE_EXISTING,
      StandardOpenOption.WRITE,
    )
    files[normalizeKey(relativePath)] = content
  }

  fun createFile(relativePath: String): String {
    val key = normalizeKey(relativePath)
    require(key.isNotBlank() && isSupportedSource(key)) { "Chọn tên tệp có đuôi .sd, .sdpp, .sdall, .sdm, .sdme hoặc .txt." }
    val file = resolveSafe(key)
    Files.createDirectories(file.parent)
    Files.createFile(file)
    files[key] = ""
    if (mainFile == null && isRunnableSource(key)) selectEntryFile(key)
    return key
  }

  fun selectEntryFile(relativePath: String) {
    val key = normalizeKey(relativePath)
    require(key in files && isRunnableSource(key)) { "Tệp entry phải là tệp Sd/Sd++ hoặc .sdm/.sdme có trong dự án." }
    mainFile = key
    Files.writeString(root.resolve(ENTRY_MARKER), key)
  }

  fun engineFiles(): LinkedHashMap<String, String> {
    val duplicateNames = files.keys
      .groupBy { Path.of(it).fileName.toString() }
      .filterValues { it.size > 1 }
      .keys
    require(duplicateNames.isEmpty()) {
      "Các tệp nhập phải có tên duy nhất trong dự án; trùng: ${duplicateNames.sorted().joinToString()}."
    }
    return files.entries.associateTo(LinkedHashMap()) { (path, content) ->
      Path.of(path).fileName.toString() to content
    }
  }

  fun refresh(): DesktopWorkspace = open(root)

  private fun resolveSafe(relativePath: String): Path {
    val key = normalizeKey(relativePath)
    require(key.isNotBlank()) { "Đường dẫn tệp không được để trống." }
    val resolved = root.resolve(key).normalize()
    require(resolved.startsWith(root) && resolved != root) { "Đường dẫn tệp nằm ngoài dự án." }
    return resolved
  }

  companion object {
    private const val ENTRY_MARKER = ".sdide_entry"
    private const val MAX_SOURCE_BYTES = 8L * 1024 * 1024
    private val sourceExtensions = setOf(".sd", ".sdpp", ".sdall", ".sdm", ".sdme", ".txt")
    private val runnableExtensions = setOf(".sd", ".sdpp", ".sdall", ".sdm", ".sdme")
    private val ignoredDirectories = setOf(".git", ".gradle", ".idea", "build", "target", "out")

    fun open(directory: Path): DesktopWorkspace {
      val root = directory.toAbsolutePath().normalize()
      require(Files.isDirectory(root)) { "Không tìm thấy thư mục dự án: $root" }
      val files = LinkedHashMap<String, String>()
      Files.walk(root).use { paths ->
        paths
          .filter { it != root }
          .filter { path -> root.relativize(path).none { it.toString() in ignoredDirectories } }
          .filter { Files.isRegularFile(it, LinkOption.NOFOLLOW_LINKS) }
          .filter { isSupportedSource(it.fileName.toString()) }
          .sorted()
          .forEach { path ->
            val size = Files.size(path)
            require(size <= MAX_SOURCE_BYTES) {
              "Tệp '${root.relativize(path)}' vượt quá giới hạn desktop 8 MiB."
            }
            val key = normalizeKey(root.relativize(path).toString())
            files[key] = Files.readString(path)
          }
      }
      val storedEntry = root.resolve(ENTRY_MARKER).takeIf { Files.isRegularFile(it) }
        ?.let { Files.readString(it).trim() }
      val main = storedEntry?.takeIf { it in files && isRunnableSource(it) }
        ?: files.keys.firstOrNull(::isRunnableSource)
      return DesktopWorkspace(root, files, main)
    }

    fun openFile(file: Path): DesktopWorkspace {
      val normalizedFile = file.toAbsolutePath().normalize()
      require(Files.isRegularFile(normalizedFile)) { "Không tìm thấy tệp: $normalizedFile" }
      require(isSupportedSource(normalizedFile.fileName.toString())) { "Định dạng tệp chưa được hỗ trợ." }
      val workspace = open(normalizedFile.parent)
      val selected = normalizeKey(normalizedFile.parent.relativize(normalizedFile).toString())
      if (isRunnableSource(selected)) workspace.mainFile = selected
      return workspace
    }

    fun create(directory: Path, sample: SampleProject = CurriculumExamples.samples.first()): DesktopWorkspace {
      val root = directory.toAbsolutePath().normalize()
      Files.createDirectories(root)
      require(Files.isDirectory(root)) { "Không thể tạo thư mục dự án: $root" }
      val workspace = DesktopWorkspace(root, LinkedHashMap(), null)
      sample.files.forEach { (name, content) -> workspace.saveFile(name, content) }
      workspace.selectEntryFile(sample.entryFile)
      return workspace
    }

    private fun isSupportedSource(name: String): Boolean =
      sourceExtensions.any { name.endsWith(it, ignoreCase = true) }

    private fun isRunnableSource(name: String): Boolean =
      runnableExtensions.any { name.endsWith(it, ignoreCase = true) }

    private fun normalizeKey(path: String): String =
      path.replace('\\', '/').trimStart('/').also {
        require(it.split('/').none { part -> part == ".." || part.isBlank() }) {
          "Đường dẫn tệp không hợp lệ."
        }
      }
  }
}
