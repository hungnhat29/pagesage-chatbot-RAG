package vn.ontap.common;

/** Thông điệp tiếng Việt cố định — trích nguyên văn từ specs/US-01, US-11 (và DESIGN.md mục Voice & Content). */
public final class Messages {
    private Messages() {}

    public static final String COURSE_NAME_REQUIRED = "Tên môn học không được để trống.";
    public static final String COURSE_NAME_TOO_LONG = "Tên môn học tối đa 200 ký tự.";
    public static final String COURSE_NOT_FOUND = "Không tìm thấy môn học.";

    public static final String INVALID_FORMAT = "Tệp không phải PDF. Hãy chọn giáo trình định dạng .pdf.";
    public static final String FILE_TOO_LARGE = "Tệp lớn hơn 100 MB. Hãy tách giáo trình hoặc nén lại.";
    public static final String FILE_REQUIRED = "Bạn hãy chọn một tệp PDF.";
    public static final String INVALID_ROLE = "Vai trò tài liệu phải là MAIN hoặc SECONDARY.";
    public static final String MAIN_EXISTS = "Môn này đã có giáo trình CHÍNH. Bạn có muốn thay thế không?";
    public static final String DOCUMENT_NOT_FOUND = "Không tìm thấy tài liệu.";

    public static final String JOB_NOT_FOUND = "Không tìm thấy tác vụ xử lý.";
    public static final String JOB_NOT_FAILED = "Chỉ chạy lại được tác vụ đang lỗi.";
    public static final String PDF_UNREADABLE =
            "Không đọc được tệp PDF (tệp hỏng hoặc có mật khẩu). Hãy kiểm tra tệp rồi bấm Chạy lại.";
    public static final String NO_BOOKMARK_WARNING =
            "Giáo trình không có mục lục (bookmark). Hệ thống chia theo trang, mỗi phần 10 trang.";
    public static final String RESTARTED = "Máy chủ khởi động lại khi đang xử lý. Hãy bấm Chạy lại.";
    public static final String EMBEDDING_QUOTA = "Hết hạn mức Gemini khi tạo chỉ mục. Bạn chờ một lúc rồi bấm Chạy lại.";
    public static final String INGEST_FAILED = "Có lỗi khi xử lý giáo trình. Bạn bấm Chạy lại; nếu vẫn lỗi, báo nhóm phát triển.";
    // US-24: nạp bền, chạy tiếp được
    public static final String JOB_NOT_RESUMABLE = "Không có phần nào cần chạy tiếp.";
    public static final String EMBEDDING_AUTH = "Gemini từ chối khóa API (401/403). Hãy kiểm tra GEMINI_API_KEY rồi bấm Chạy lại.";
    public static final String STAGE_INDEXED = "Đã tạo chỉ mục %d/%d đoạn";
    public static final String STAGE_WAIT_RATE_LIMIT = "Chờ hạn mức Gemini (429) — thử lại sau %d giây";
    public static final String STAGE_WAIT_OVERLOADED = "Gemini đang quá tải (503) — thử lại sau %d giây";
    public static final String STAGE_PAUSED_DAILY = "Hết hạn mức ngày của Gemini — tự chạy tiếp lúc %s (giờ Việt Nam)";
    public static final String STAGE_PAUSED_OVERLOADED = "Gemini quá tải kéo dài — tự chạy tiếp lúc %s (giờ Việt Nam)";
    public static final String STAGE_REUSED = "Dùng lại chỉ mục có sẵn";
    public static final String STAGE_DONE = "Xong";
    public static final String STAGE_DONE_WITH_FAILED = "Xong — %d đoạn chưa tạo được chỉ mục";
    public static final String SLIDE_DAILY_QUOTA = "Hết hạn mức ngày của Gemini. Bạn bấm Chạy lại sau %s (giờ Việt Nam).";
    public static final String EMPTY_VECTOR = "vector rỗng";
    public static final String FEATURE_NEEDS_FULL_INDEX = "Cần chỉ mục đầy đủ — tự mở khi tạo chỉ mục xong.";
    public static final String FEATURE_NO_CHUNKS = "Chưa đọc được nội dung giáo trình.";
    // US-25
    public static final String FEATURE_PARTIAL_NOTE = "Kết quả có thể chưa đầy đủ khi chỉ mục chưa xong (%d%%).";
    public static final String INDEX_NOTE = "Đang hoàn tất chỉ mục (%d%%) — kết quả có thể chưa đầy đủ";
    public static final String FALLBACK_NOTE = "Một phần chỉ mục đang dùng model dự phòng — kết quả có thể chưa đầy đủ";
    public static final String NOT_SKIPPABLE = "Mục này không thuộc phần đầu/cuối sách.";
    public static final String STAGE_DONE_FALLBACK =
            "Xong — %d đoạn dùng model dự phòng, sẽ làm lại bằng model chính lúc %s (giờ Việt Nam)";
    public static final String STAGE_REEMBED = "Làm lại chỉ mục bằng model chính";
    public static final String INVALID_HISTORY = "Lịch sử hỏi đáp không hợp lệ.";
    public static final String SECTION_NOT_IN_COURSE = "Mục này không thuộc giáo trình của môn.";

    public static final String EMPTY_QUESTION = "Bạn hãy nhập câu hỏi.";
    public static final String QUESTION_TOO_LONG = "Câu hỏi dài quá 1000 ký tự. Bạn rút gọn giúp mình nhé.";
    public static final String NO_DOCUMENT =
            "Môn này chưa có giáo trình đã xử lý xong. Hãy tải giáo trình trước khi hỏi.";
    public static final String NOT_FOUND_IN_DOCS =
            "Mình không thấy nội dung này trong tài liệu của môn. Bạn thử hỏi cách khác hoặc kiểm tra lại giáo trình.";
    public static final String QUOTA_EXCEEDED = "Hôm nay đã dùng hết lượt hỏi. Bạn quay lại sau nhé.";
    public static final String AI_NOT_CONFIGURED = "Chưa cấu hình khóa Gemini trên máy chủ.";
    public static final String AI_ERROR = "Có lỗi khi tạo câu trả lời. Bạn thử lại sau ít phút.";
    public static final String CHUNK_NOT_FOUND = "Không tìm thấy đoạn trích.";
    // US-02: slide nguồn PHỤ + danh sách đọc
    public static final String INVALID_SLIDE_FORMAT = "Tệp không phải slide hỗ trợ. Hãy chọn tệp .ppt, .pptx hoặc .pdf.";
    public static final String SLIDE_UNREADABLE = "Không đọc được tệp slide (tệp có thể bị hỏng). Hãy xuất lại tệp rồi tải lên.";
    public static final String SLIDE_ENCRYPTED = "Tệp slide có mật khẩu. Hãy gỡ mật khẩu rồi tải lại.";
    public static final String SLIDE_EMPTY = "Tệp slide không có trang nào.";
    public static final String NOT_SECONDARY = "Tài liệu này không phải slide.";
    // US-08: rà soát lệch
    public static final String DISCREPANCY_NO_DOCUMENT = "Môn chưa có giáo trình CHÍNH đã xử lý xong để rà soát.";
    public static final String DISCREPANCY_RUNNING = "Đang rà soát bộ slide này, bạn chờ chút nhé.";
    public static final String DISCREPANCY_QUOTA = "Hết hạn mức Gemini. Phần đã rà được giữ lại — bạn bấm Rà soát lại sau để làm tiếp.";
    public static final String DISCREPANCY_FAILED = "Có lỗi khi rà soát. Bạn bấm Rà soát lại.";
    public static final String INVALID_STATUS = "Trạng thái không hợp lệ.";
    public static final String CLAIM_NOT_FOUND = "Không tìm thấy khẳng định.";
    // US-14
    public static final String DECK_REQUIRED = "Chọn một bộ slide.";
    public static final String SECTION_NOT_FOUND = "Không tìm thấy mục trong giáo trình của môn.";
    public static final String INVALID_DONE = "Thiếu trạng thái đã ôn.";
    // US-06: đối chiếu slide → mục sách
    public static final String ALIGN_NO_DOCUMENT = "Môn chưa có giáo trình CHÍNH đã xử lý xong để đối chiếu.";
    public static final String SLIDES_NOT_READY = "Bộ slide chưa xử lý xong.";
    public static final String ALIGN_RUNNING = "Đang đối chiếu bộ slide này, bạn chờ chút nhé.";
    public static final String INVALID_LABEL = "Nhãn lọc không hợp lệ.";
    public static final String INVALID_MODE = "Chế độ đối chiếu không hợp lệ.";
    public static final String ALIGN_FAILED = "Có lỗi khi đối chiếu. Bạn bấm Chạy lại.";
    public static final String READING_LIST_INVALID = "Danh sách đọc chưa đúng định dạng. Ví dụ: 6.1; 3.1–3.4";
}
