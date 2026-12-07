package vn.ontap.qa;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import vn.ontap.align.SearchRepository;
import vn.ontap.common.AppClock;
import vn.ontap.ingest.EmbeddingModels;
import vn.ontap.ingest.QuotaGate;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Embedding cho câu hỏi (hỏi đáp) và khẳng định (rà soát) — US-25 R-25-2, R-25-3, R-25-9:
 * <ul>
 *   <li>embed bằng từng model có vector trong phạm vi tìm (mỗi model 1 lời gọi); 0 % vector → không gọi;</li>
 *   <li>chỉ mục chưa đầy đủ ({@code partial}) và cổng hạn mức của model đóng → bỏ model đó;</li>
 *   <li>chỉ mục chưa đầy đủ và lời gọi lỗi (429, 5xx, timeout, hết hạn mức) → bỏ model đó, người gọi dùng từ khóa;</li>
 *   <li>chỉ mục đầy đủ (READY, 1 model) → gọi và ném lỗi như cũ (S-25-7).</li>
 * </ul>
 */
@Component
public class QueryEmbedder {
    private static final Logger log = LoggerFactory.getLogger(QueryEmbedder.class);

    private final EmbeddingModels models;
    private final SearchRepository search;
    private final QuotaGate gate;
    private final AppClock clock;

    public QueryEmbedder(EmbeddingModels models, SearchRepository search, QuotaGate gate, AppClock clock) {
        this.models = models;
        this.search = search;
        this.gate = gate;
        this.clock = clock;
    }

    /** @return tên model → vector truy vấn, chỉ cho model embed được */
    public Map<String, float[]> embed(String text, boolean partial, List<Long> scopeDocuments) {
        Map<String, float[]> out = new LinkedHashMap<>();
        for (String name : search.modelsIn(scopeDocuments)) {
            var model = models.byName(name).orElse(null);
            if (model == null) continue;
            if (partial && gate.blockedUntil(model.gateKey(), clock.now()).isPresent()) continue;
            try {
                out.put(name, model.model().embed(text).content().vector());
            } catch (RuntimeException e) {
                if (!partial) throw e;
                log.info("embedding truy vấn bằng {} lỗi khi chỉ mục chưa đầy đủ ({}), bỏ nhánh vector này", name, e.toString());
            }
        }
        return out;
    }
}
