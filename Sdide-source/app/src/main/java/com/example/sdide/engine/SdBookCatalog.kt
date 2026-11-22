package com.example.sdide.engine

data class SdBookChapter(
  val number: Int,
  val title: String,
  val focus: String,
  val phase: String,
)

object SdBookCatalog {
  val chapters: List<SdBookChapter> = listOf(
    SdBookChapter(1, "Làm quen với Sd", "Khung chương trình, câu lệnh và ghi chú", "Sd căn bản"),
    SdBookChapter(2, "Biến, kiểu dữ liệu và toán tử", "int, float, str, bool và phạm vi", "Sd căn bản"),
    SdBookChapter(3, "Nhập, xuất và định dạng", "pri, ipt và /d /s /f /b", "Sd căn bản"),
    SdBookChapter(4, "Rẽ nhánh bolean", "if/else, điều kiện lồng và bool", "Sd căn bản"),
    SdBookChapter(5, "Vòng lặp", "for, while, brk, nxt", "Sd căn bản"),
    SdBookChapter(6, "Mảng và chuỗi", "Mảng, index, chuỗi và định dạng", "Sd căn bản"),
    SdBookChapter(7, "Hàm và thủ tục", "fn, void, tham số và return", "Sd căn bản"),
    SdBookChapter(8, "Struct", "Cấu trúc dữ liệu và mảng struct", "Sd căn bản"),
    SdBookChapter(9, "Điểm lỗi và gỡ lỗi", "Breakpoints, snapshot, call stack", "Sd căn bản"),
    SdBookChapter(10, "Sd++ và ssta", "Bộ cờ, khung bảo mật và .sdpp", "Sd++ nâng cao"),
    SdBookChapter(11, "Global và define", "Biến toàn cục, rename và define", "Sd++ nâng cao"),
    SdBookChapter(12, "Con trỏ và Heap", "Địa chỉ, deref, alloc/free", "Sd++ nâng cao"),
    SdBookChapter(13, "ids sb và Reback", "Luồng chọn lọc, transf, break, reback", "Sd++ nâng cao"),
    SdBookChapter(14, "defk và Mirror", "Cờ tùy biến, :&, *m và AaC", "Sd++ nâng cao"),
    SdBookChapter(15, "Thư viện chuẩn", "Math, str, mem, file, sys, draw", "Sd++ nâng cao"),
    SdBookChapter(16, "Trình biên dịch", "Lexer, parser, semantic, backend", "Sd++ nâng cao"),
    SdBookChapter(17, "Dự án tổng hợp", "Sổ điểm và giám sát hệ thống", "Sd++ nâng cao"),
    SdBookChapter(18, "Ứng dụng thực hành", "Hóa đơn, sort, prime, monitor, Heap", "Sd++ nâng cao"),
    SdBookChapter(19, "Đặc tả chặt", "6 pha, kiểu dữ liệu, giới hạn và mã lỗi", "Sd++ nâng cao"),
    SdBookChapter(20, "Biên dịch ra mã chạy", "C99 và xuất source backend", "Sd++ nâng cao"),
    SdBookChapter(21, "Thanh ghi và AaC", "0Ax–0Dx, nx{}, impt*AaC", "Phần III hệ thống"),
    SdBookChapter(22, "Luồng mã phẳng", "Cú pháp phẳng và định dạng chuỗi", "Phần III hệ thống"),
    SdBookChapter(23, "Dây chuyền .sdall", "start/on/pause/off/stop và ngăn", "Phần III hệ thống"),
  )
}
