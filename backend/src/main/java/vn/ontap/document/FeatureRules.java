package vn.ontap.document;

import vn.ontap.common.Messages;

import java.util.List;

/**
 * Tính năng nào dùng được với một tài liệu chưa có chỉ mục đầy đủ (R-24-10, S-24-30). Luật của US-24: chỉ mục lục mở
 * khi đã có đoạn; mọi tính năng mở khi READY. US-25 sẽ nới cho QA/ALIGN/DISCREPANCY/STUDY_PATH.
 */
public final class FeatureRules {

    public record Feature(String key, String label, boolean available, String reason) {}

    private record Def(String key, String label) {}

    private static final List<Def> FEATURES = List.of(
            new Def("TOC", "Mục lục và trang của từng tiểu mục"),
            new Def("QA", "Hỏi đáp có trích dẫn"),
            new Def("ALIGN", "Đối chiếu slide ↔ sách"),
            new Def("DISCREPANCY", "Rà soát chỗ slide lệch sách"),
            new Def("STUDY_PATH", "Lộ trình ôn"));

    private FeatureRules() {}

    public static List<Feature> evaluate(String documentStatus, int totalChunks) {
        boolean ready = "READY".equals(documentStatus);
        return FEATURES.stream().map(d -> {
            if (ready) return new Feature(d.key(), d.label(), true, null);
            if (d.key().equals("TOC")) {
                return totalChunks > 0 ? new Feature(d.key(), d.label(), true, null)
                        : new Feature(d.key(), d.label(), false, Messages.FEATURE_NO_CHUNKS);
            }
            return new Feature(d.key(), d.label(), false, Messages.FEATURE_NEEDS_FULL_INDEX);
        }).toList();
    }
}
