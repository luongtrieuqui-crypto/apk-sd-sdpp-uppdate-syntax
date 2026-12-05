package com.example.sdide.engine

data class SdLibraryFunction(
  val library: String,
  val signature: String,
  val description: String,
  val example: String,
)

object SdLibraryCatalog {
  val entries: List<SdLibraryFunction> = listOf(
    SdLibraryFunction("ioprt", "pri(text)", "In chuỗi hoặc giá trị ra console.", "iid: sta(pri) => \"Xin chao\" ed"),
    SdLibraryFunction("ioprt", "ipt(variable)", "Đọc một giá trị từ Stdin.", "iid: sta(ipt) => edt: sta(x) ed"),
    SdLibraryFunction("math", "math.abs(x)", "Trị tuyệt đối.", "float y = math.abs(-5)"),
    SdLibraryFunction("math", "math.pow(a, b)", "Lũy thừa.", "float y = math.pow(2, 8)"),
    SdLibraryFunction("math", "math.sqrt(x)", "Căn bậc hai.", "float y = math.sqrt(81)"),
    SdLibraryFunction("math", "math.floor(x)", "Làm tròn xuống.", "int y = math.floor(3.8)"),
    SdLibraryFunction("math", "math.ceil(x)", "Làm tròn lên.", "int y = math.ceil(3.1)"),
    SdLibraryFunction("math", "math.round(x)", "Làm tròn gần nhất.", "int y = math.round(3.6)"),
    SdLibraryFunction("math", "math.sin(x)", "Sin theo radian.", "float y = math.sin(x)"),
    SdLibraryFunction("math", "math.cos(x)", "Cos theo radian.", "float y = math.cos(x)"),
    SdLibraryFunction("math", "math.tan(x)", "Tan theo radian.", "float y = math.tan(x)"),
    SdLibraryFunction("math", "math.log(x)", "Logarit tự nhiên.", "float y = math.log(x)"),
    SdLibraryFunction("math", "math.exp(x)", "Hàm mũ e^x.", "float y = math.exp(x)"),
    SdLibraryFunction("math", "math.max(a, b)", "Giá trị lớn hơn.", "int y = math.max(a, b)"),
    SdLibraryFunction("math", "math.min(a, b)", "Giá trị nhỏ hơn.", "int y = math.min(a, b)"),
    SdLibraryFunction("str", "str.len(s)", "Độ dài chuỗi UTF-16 theo runtime.", "int n = str.len(s)"),
    SdLibraryFunction("str", "str.upper(s)", "Chuyển chữ hoa.", "str s = str.upper(\"sd\")"),
    SdLibraryFunction("str", "str.lower(s)", "Chuyển chữ thường.", "str s = str.lower(\"SD\")"),
    SdLibraryFunction("str", "str.concat(a, b)", "Nối hai chuỗi.", "str s = str.concat(\"Sd\", \" IDE\")"),
    SdLibraryFunction("str", "str.contains(s, sub)", "Kiểm tra chuỗi con.", "bool ok = str.contains(s, \"Sd\")"),
    SdLibraryFunction("str", "str.startsWith(s, sub)", "Kiểm tra tiền tố.", "bool ok = str.startsWith(s, \"http\")"),
    SdLibraryFunction("str", "str.endsWith(s, sub)", "Kiểm tra hậu tố.", "bool ok = str.endsWith(s, \".sd\")"),
    SdLibraryFunction("str", "str.substring(s, begin, end)", "Cắt chuỗi theo chỉ số.", "str s = str.substring(text, 0, 5)"),
    SdLibraryFunction("str", "str.replace(s, old, new)", "Thay chuỗi con.", "str s = str.replace(text, \"old\", \"new\")"),
    SdLibraryFunction("str", "str.trim(s)", "Xóa khoảng trắng hai đầu.", "str s = str.trim(text)"),
    SdLibraryFunction("str", "str.indexOf(s, sub)", "Vị trí chuỗi con hoặc -1.", "int p = str.indexOf(text, \"Sd\")"),
    SdLibraryFunction("mem", "sta.alloc(n)", "Cấp phát n ô Heap mô phỏng.", "iptedt.ptr<int> p = sta.alloc(4) $"),
    SdLibraryFunction("mem", "sta.free(p)", "Giải phóng Heap.", "sta.free(p)"),
    SdLibraryFunction("mem", "mem.collect()", "Quét các biến và thanh ghi còn sống, thu hồi vùng Heap không còn được tham chiếu; trả về số ô đã thu hồi.", "int reclaimed = mem.collect()"),
    SdLibraryFunction("mem", "mem.memset(array, value, count)", "Điền giá trị cho mảng.", "mem.memset(a, 0, 10)"),
    SdLibraryFunction("mem", "mem.copy(dest, src, count)", "Sao chép các phần tử mảng.", "mem.copy(a, b, 10)"),
    SdLibraryFunction("file", "file.write(name, content)", "Ghi tệp trong workspace.", "file.write(\"log.txt\", \"ok\")"),
    SdLibraryFunction("file", "file.read(name)", "Đọc tệp trong workspace.", "str s = file.read(\"log.txt\")"),
    SdLibraryFunction("file", "file.append(name, content)", "Thêm nội dung vào tệp.", "file.append(\"log.txt\", \"\\nline\")"),
    SdLibraryFunction("file", "file.exists(name)", "Kiểm tra tệp tồn tại.", "bool ok = file.exists(\"data.txt\")"),
    SdLibraryFunction("file", "file.delete(name)", "Xóa tệp workspace.", "bool ok = file.delete(\"tmp.txt\")"),
    SdLibraryFunction("sys", "sys.time()", "Thời gian Unix theo giây.", "int t = sys.time()"),
    SdLibraryFunction("sys", "sys.sleep(ms)", "Dừng tối đa 5000ms.", "sys.sleep(100)"),
    SdLibraryFunction("sys", "sys.random(max)", "Số ngẫu nhiên trong [0, max).", "int r = sys.random(100)"),
    SdLibraryFunction("sys", "sys.platform()", "Tên nền tảng đang chạy.", "str p = sys.platform()"),
    SdLibraryFunction("draw", "draw.rect(x, y, w, h)", "Vẽ hình chữ nhật.", "draw.rect(10, 10, 80, 40)"),
    SdLibraryFunction("array", "array.len(a)", "Số phần tử mảng.", "int n = array.len(a)"),
    SdLibraryFunction("array", "array.reverse(a)", "Đảo ngược mảng.", "array.reverse(a)"),
    SdLibraryFunction("array", "array.sort(a)", "Sắp xếp mảng số hoặc chuỗi.", "array.sort(a)"),
    SdLibraryFunction("array", "array.find(a, value)", "Vị trí phần tử hoặc -1.", "int p = array.find(a, 42)"),
    SdLibraryFunction("json", "json.parse(text)", "Đọc JSON thành chuỗi đã chuẩn hóa.", "str j = json.parse(text)"),
    SdLibraryFunction("json", "json.stringify(text)", "Chuẩn hóa và escape JSON.", "str j = json.stringify(text)"),
  )

  fun forLibrary(name: String): List<SdLibraryFunction> =
    entries.filter { it.library.equals(name, ignoreCase = true) }

  fun search(query: String): List<SdLibraryFunction> {
    val q = query.trim()
    if (q.isBlank()) return entries
    return entries.filter {
      it.library.contains(q, ignoreCase = true) ||
        it.signature.contains(q, ignoreCase = true) ||
        it.description.contains(q, ignoreCase = true)
    }
  }
}
