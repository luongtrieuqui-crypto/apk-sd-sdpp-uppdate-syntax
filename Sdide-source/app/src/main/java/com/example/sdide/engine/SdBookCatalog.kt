package com.example.sdide.engine

data class SdBookChapter(
  val number: Int,
  val title: String,
  val focus: String,
  val phase: String,
  val implementationStatus: String = "",
)

data class SdBookDefinition(
  val term: String,
  val definition: String,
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
    SdBookChapter(20, "Biên dịch ra mã chạy", "Xuất mã C99; Rust core đang di trú từng phần, chưa phải compiler đầy đủ", "Sd++ nâng cao"),
    SdBookChapter(21, "Thanh ghi và AaC", "0Ax–0Dx, tên tự đặt name_xN/0Namex, nx{}, impt*AaC", "Phần III hệ thống"),
    SdBookChapter(22, "Luồng mã phẳng", "Cú pháp phẳng và định dạng chuỗi", "Phần III hệ thống"),
    SdBookChapter(23, "Dây chuyền .sdall", "start/on/pause/off/stop và ngăn", "Phần III hệ thống"),
    SdBookChapter(
      24,
      "Máy SdM: bit, thanh ghi và bộ nhớ",
      "ISA 32-bit, r0–r7, PC, 65536 ô nhớ và chu trình lấy–giải mã–thực thi",
      "Phần IV • SdM",
      "Mô phỏng trong SdM Studio",
    ),
    SdBookChapter(
      25,
      "Số học, logic và dịch bit",
      "Bù hai 32-bit, phép toán ALU, dịch bit và số học quay vòng",
      "Phần IV • SdM",
      "Mô phỏng trong SdM Studio",
    ),
    SdBookChapter(
      26,
      "Bộ nhớ và con trỏ",
      "ld/st, địa chỉ, ref*, nhãn dữ liệu dd và mảng trong bộ nhớ",
      "Phần IV • SdM",
      "Mô phỏng trong SdM Studio",
    ),
    SdBookChapter(
      27,
      "Nhãn, lệnh nhảy và vòng lặp",
      "jm/jz/jn/jl, điều khiển PC và xây vòng lặp bằng nhánh",
      "Phần IV • SdM",
      "Mô phỏng trong SdM Studio",
    ),
    SdBookChapter(
      28,
      "Hàm và ngăn xếp",
      "cl/rt, lr, sp, ps/pp, quy ước gọi hàm và đệ quy",
      "Phần IV • SdM",
      "Mô phỏng trong SdM Studio",
    ),
    SdBookChapter(
      29,
      "Dạng gọn *m, :& và đường tắt Sd++",
      "Dạng đầy đủ iid:, vùng gương, toán tử gán rút gọn và macro defm",
      "Phần IV • SdM",
      "Mô phỏng trong SdM Studio",
    ),
    SdBookChapter(
      30,
      "Trình biên dịch sdc sinh mã máy",
      "Hai lượt hợp dịch, bảng nhãn, mã hóa opcode và lộ trình tự biên dịch",
      "Phần IV • SdM",
      "Mô phỏng trong SdM Studio; chưa có sdc tự biên dịch",
    ),
    SdBookChapter(
      31,
      "SdM-E: nhánh nhúng tiết kiệm tài nguyên",
      "ISA 16-bit, 4096 ô nhớ, 8 thanh ghi; so sánh định dạng và khung chương trình với SdM Chương 24–30",
      "Phần V • SdM-E",
      "Có assembler và VM SdM-E riêng; chạy tệp .sdme",
    ),
    SdBookChapter(
      32,
      "Lập trình SdM-E",
      "Mã 16-bit, nhảy tương đối, lh để ghép hằng, tự cài phép nhân/chia; liên hệ vòng lặp/hàm Chương 27–28",
      "Phần V • SdM-E",
      "Có hợp dịch, chạy mô phỏng, giới hạn lệnh và đếm chu kỳ mô phỏng",
    ),
    SdBookChapter(
      33,
      "CPU SdM-E bằng Verilog",
      "Đường dữ liệu, bộ điều khiển theo chu kỳ và kiểm chứng RTL",
      "Phần V • Phần cứng",
      "Chỉ tra cứu giáo trình v11",
    ),
    SdBookChapter(
      34,
      "Sd++ v11: vòng lặp repeat",
      "Giới hạn lượt, stp/nxt, điều kiện thoát và rpr.count/rpr.why",
      "Phần VI • Sd++ v11",
      "Chạy trong interpreter; xuất C99 chưa hỗ trợ repeat",
    ),
    SdBookChapter(
      35,
      "Sd++ v11: dọn bộ nhớ nclean",
      "Phạm vi con trỏ, danh sách cấp phát/giải phóng và dọn khi lỗi",
      "Phần VI • Sd++ v11",
      "Chạy trong interpreter; kiểm tra sở hữu và tự dọn vùng nhớ",
    ),
    SdBookChapter(
      36,
      "Sd++ v11: kiểu số và giá trị lỗi",
      "int(n), ép kiểu tường minh, ids.res, ok/errcode và mã ký tự",
      "Phần VI • Sd++ v11",
      "Chạy trong interpreter; C99 có thể báo giới hạn xuất",
    ),
    SdBookChapter(
      37,
      "Sd++ v11: strict và lenient",
      "Quy tắc nào được nới, chuyển lỗi thành cảnh báo và lỗi không thể nới",
      "Phần VI • Sd++ v11",
      "Chạy trong interpreter; ids.mode điều khiển cảnh báo và quy tắc nới",
    ),
    SdBookChapter(
      38,
      "Cú pháp bổ sung Sd++ v11",
      "const, ids.assert, enum, ids.match; module và generic được ghi rõ là chỉ đặc tả",
      "Phần VI • Sd++ v11",
      "Chạy const, assert, enum và match; module/generic chỉ là đặc tả",
    ),
    SdBookChapter(
      39,
      "Sd++ xuống phần cứng",
      "Ánh xạ repeat, nclean, kiểu số và kiểm tra an toàn thành lệnh SdM/SdM-E",
      "Phần VII • Biên dịch",
      "Chỉ tra cứu giáo trình v11",
    ),
    SdBookChapter(
      40,
      "Tự động hóa và đặc tả máy đọc",
      "JSON kết quả, bảng quy tắc, kiểm thử nhiều tầng và fuzzing",
      "Phần VII • Công cụ",
      "Chỉ tra cứu giáo trình v11",
    ),
    SdBookChapter(
      41,
      "Dùng mã C và Java trong Sd/Sd++",
      "%language C|Java hoặc %C/%Java, export có kiểu, gọi C bằng alias, xem mã sinh và hiểu giới hạn runtime",
      "Phần VIII • Tích hợp ngôn ngữ",
      "C được sinh vào C99; Java được xuất riêng; interpreter chưa chạy mã ngoại ngữ",
    ),
  )

  val definitions: List<SdBookDefinition> = listOf(
    SdBookDefinition(
      "Phi tập trung (decentralization)",
      "Quyền điều phối và dữ liệu được phân bố giữa các nút độc lập theo một giao thức chung, không phụ thuộc vào một máy chủ hay chủ thể duy nhất. Ngôn ngữ không tự tạo ra mạng phân tán; chương trình chỉ có tính này khi kiến trúc và giao thức của nó thực sự phân quyền.",
    ),
    SdBookDefinition(
      "Bộ nhớ tự động (automatic memory)",
      "Runtime theo dõi các vùng Heap do SD/SD++ cấp phát, quét biến và thanh ghi còn sống để tìm vùng còn khả năng được tham chiếu, rồi thu hồi vùng không còn đường truy cập. Khi Heap gần đầy, runtime tự thu gom trước khi báo hết bộ nhớ; không quét hay giải phóng bộ nhớ của hệ điều hành hoặc ứng dụng khác.",
    ),
    SdBookDefinition(
      "Triết lý Sd/SD++",
      "Cú pháp và kiểu dữ liệu phải rõ ràng; một chẩn đoán cũng chặn biên dịch. Thực thi có giới hạn tài nguyên, lỗi chỉ đúng vị trí, Heap chỉ được thu hồi khi chứng minh không còn tham chiếu. Ưu tiên mã nguồn mở, khả chuyển, hiệu năng và an toàn; không hứa hẹn tính phân quyền nếu chương trình không thiết kế giao thức phân tán.",
    ),
    SdBookDefinition(
      "SdM",
      "Máy trừu tượng 32-bit trong Phần IV: tám thanh ghi r0–r7, PC, 65536 từ bộ nhớ dùng chung cho lệnh và dữ liệu, cùng một bộ lệnh nhỏ có thể hợp dịch và mô phỏng trong ứng dụng.",
    ),
    SdBookDefinition(
      "SdM-E",
      "Nhánh nhúng 16-bit của SdM, dùng 4096 từ và bỏ nhân/chia phần cứng để đổi lấy mã nhỏ và mạch đơn giản. Ứng dụng có assembler và VM riêng cho tệp .sdme; không dùng ISA 32-bit SdM.",
    ),
    SdBookDefinition(
      "ISA",
      "Tập lệnh và cách mã hóa mà máy hiểu. Trong SdM, mỗi lệnh chiếm một từ 32-bit với các trường opcode, thanh ghi a, thanh ghi b và immediate 16-bit.",
    ),
    SdBookDefinition(
      "PC, SP và LR",
      "PC chỉ ô lệnh kế tiếp; SP (r6) trỏ ngăn xếp tăng xuống từ 61440; LR (r7) giữ địa chỉ quay về của lệnh cl. r0 luôn đọc là 0 và bỏ qua mọi lần ghi.",
    ),
  )
}
