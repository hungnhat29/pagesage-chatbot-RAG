package vn.ontap.qa;

import java.util.List;

/** Kết quả có cấu trúc của mô hình: câu trả lời (có dấu [#id]) + ID đoạn đã dùng. */
public record AnswerWithCitations(String answer, List<Long> chunkIds) {}
