package vn.ontap.qa;

import dev.langchain4j.model.embedding.EmbeddingModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import vn.ontap.common.AppClock;
import vn.ontap.ingest.QuotaGate;

import java.util.Optional;

/**
 * Embedding cho câu hỏi (hỏi đáp) và khẳng định (rà soát) khi giáo trình có thể chưa đủ vector (US-25 R-25-2, R-25-3):
 * <ul>
 *   <li>độ phủ 0 % → không gọi (không có vector nào để so);</li>
 *   <li>độ phủ &lt; 100 % và cổng hạn mức ngày đang đóng → không gọi;</li>
 *   <li>độ phủ &lt; 100 % và lời gọi lỗi (429, 5xx, timeout, hết hạn mức) → rỗng, người gọi chỉ dùng nhánh từ khóa;</li>
 *   <li>độ phủ 100 % → gọi và ném lỗi như cũ (S-25-7).</li>
 * </ul>
 */
@Component
public class QueryEmbedder {
    private static final Logger log = LoggerFactory.getLogger(QueryEmbedder.class);

    private final EmbeddingModel model;
    private final QuotaGate gate;
    private final AppClock clock;

    public QueryEmbedder(EmbeddingModel model, QuotaGate gate, AppClock clock) {
        this.model = model;
        this.gate = gate;
        this.clock = clock;
    }

    public Optional<float[]> embed(String text, int coveragePercent) {
        if (coveragePercent <= 0) return Optional.empty();
        if (coveragePercent < 100 && gate.blockedUntil(clock.now()).isPresent()) return Optional.empty();
        try {
            return Optional.of(model.embed(text).content().vector());
        } catch (RuntimeException e) {
            if (coveragePercent >= 100) throw e;
            log.info("embedding truy vấn lỗi khi chỉ mục {}% ({}), dùng riêng từ khóa", coveragePercent, e.toString());
            return Optional.empty();
        }
    }
}
