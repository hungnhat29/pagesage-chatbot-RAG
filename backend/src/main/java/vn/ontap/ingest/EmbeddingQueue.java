package vn.ontap.ingest;

import org.springframework.stereotype.Repository;

import java.util.List;

/** STUB (US-24 đỏ). */
@Repository
public class EmbeddingQueue {
    public record Claimed(long id, int ord, String text, int wordCount) {}

    public List<Claimed> claim(long documentId, int limit) { throw new UnsupportedOperationException(); }
}
