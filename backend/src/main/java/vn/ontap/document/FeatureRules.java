package vn.ontap.document;

import vn.ontap.common.Messages;

import java.util.List;

/**
 * Tính năng nào dùng được với một tài liệu chưa có chỉ mục đầy đủ (R-24-10, S-24-30; US-25 R-25-1):
 * <ul>
 *   <li>READY → mọi tính năng;</li>
 *   <li>PARTIAL (đã lưu đoạn) → mọi tính năng; 4 tính năng ngoài mục lục có ghi chú độ phủ;</li>
 *   <li>trạng thái khác (PROCESSING, FAILED của dữ liệu cũ) → luật US-24: chỉ mục lục, khi đã có đoạn.</li>
 * </ul>
 */
public final class FeatureRules {

    public record Feature(String key, String label, boolean available, String reason, String note) {}

    private record Def(String key, String label) {}

    private static final List<Def> FEATURES = List.of(
            new Def("TOC", "Mục lục và trang của từng tiểu mục"),
            new Def("QA", "Hỏi đáp có trích dẫn"),
            new Def("ALIGN", "Đối chiếu slide ↔ sách"),
            new Def("DISCREPANCY", "Rà soát chỗ slide lệch sách"),
            new Def("STUDY_PATH", "Lộ trình ôn"));

    private FeatureRules() {}

    /** Tài liệu dùng được cho hỏi đáp, đối chiếu, rà soát (R-25-1). */
    public static boolean isUsable(String documentStatus) {
        return "READY".equals(documentStatus) || "PARTIAL".equals(documentStatus);
    }

    /**
     * @param totalChunks mọi đoạn đã lưu (kể cả SKIPPED)
     * @param indexPercent độ phủ vector theo định nghĩa US-25
     */
    public static List<Feature> evaluate(String documentStatus, int totalChunks, int indexPercent) {
        return FEATURES.stream().map(d -> {
            if ("READY".equals(documentStatus)) return new Feature(d.key(), d.label(), true, null, null);
            boolean toc = d.key().equals("TOC");
            if ("PARTIAL".equals(documentStatus)) {
                return new Feature(d.key(), d.label(), true, null,
                        toc ? null : String.format(Messages.FEATURE_PARTIAL_NOTE, indexPercent));
            }
            if (toc) {
                return totalChunks > 0 ? new Feature(d.key(), d.label(), true, null, null)
                        : new Feature(d.key(), d.label(), false, Messages.FEATURE_NO_CHUNKS, null);
            }
            return new Feature(d.key(), d.label(), false, Messages.FEATURE_NEEDS_FULL_INDEX, null);
        }).toList();
    }

    /** Độ phủ x % = floor(100 · DONE / đủ điều kiện); không có đoạn đủ điều kiện → 100. */
    public static int indexPercent(int done, int eligible) {
        return eligible <= 0 ? 100 : (int) (100L * done / eligible);
    }
}
