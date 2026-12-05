package com.example.sdide.engine

data class SdLibraryPackage(
  val name: String,
  val category: String,
  val source: String,
  val description: String,
)

object SdLibraryWorkspace {
  val packages: List<SdLibraryPackage> = listOf(
    SdLibraryPackage("ioprt", "Chuẩn I/O", """
imp*ioprt.ed
\ Standard input/output library \\
iid: sta(fn) => rtn:
sta println(str text) -> int{
    iid: sta(pri) => "/s{text}" ed
    iid: ref* 0 ed
}
fn ed
""".trimIndent(), "In ra console và đọc dữ liệu chuẩn."),
    SdLibraryPackage("math", "Chuẩn toán học", """
imp*math.ed
\ math.abs, pow, sqrt, floor, ceil, round, sin, cos, tan, log, exp, max, min \\
""".trimIndent(), "Các phép toán, lượng giác, logarit và thống kê cơ bản."),
    SdLibraryPackage("str", "Chuẩn chuỗi", """
imp*str.ed
\ str.len, upper, lower, concat, contains, startsWith, endsWith, substring, replace, trim, indexOf \\
""".trimIndent(), "Mở rộng thao tác chuỗi và tìm kiếm."),
    SdLibraryPackage("mem", "Bộ nhớ", """
imp*mem.ed
\ sta.alloc, sta.free, mem.collect, mem.memset, mem.copy \\
""".trimIndent(), "Heap mô phỏng, sao chép và điền vùng nhớ."),
    SdLibraryPackage("file", "Tệp", """
imp*file.ed
\ file.write, read, append, exists, delete \\
""".trimIndent(), "Đọc ghi dữ liệu trong workspace."),
    SdLibraryPackage("sys", "Hệ thống", """
imp*sys.ed
\ sys.time, sleep, random, platform \\
""".trimIndent(), "Thời gian, ngủ, ngẫu nhiên và nền tảng."),
    SdLibraryPackage("array", "Mảng", """
\ array.len, reverse, sort, find \\
""".trimIndent(), "Thao tác mảng chạy trong runtime."),
    SdLibraryPackage("json", "Dữ liệu", """
\ json.parse, stringify \\
""".trimIndent(), "Chuẩn hóa dữ liệu JSON ở mức chuỗi."),
    SdLibraryPackage("draw", "Đồ họa", """
imp*draw.ed
\ draw.rect \\
""".trimIndent(), "Tạo lệnh hình chữ nhật và xem trong workbench."),
  )

  fun find(name: String): SdLibraryPackage? =
    packages.firstOrNull { it.name.equals(name, ignoreCase = true) }

  fun search(query: String): List<SdLibraryPackage> {
    val q = query.trim()
    if (q.isBlank()) return packages
    return packages.filter {
      it.name.contains(q, ignoreCase = true) ||
        it.category.contains(q, ignoreCase = true) ||
        it.description.contains(q, ignoreCase = true)
    }
  }
}
