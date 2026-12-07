package vn.ontap.ingest;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.ontap.support.IntegrationTest;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;

import static org.assertj.core.api.Assertions.assertThat;

/** S-24-5, S-24-6: hàng đợi đoạn trong Postgres, nhận bằng FOR UPDATE SKIP LOCKED + hạn giữ (lease). */
class EmbeddingQueueTest extends IntegrationTest {

    @Autowired EmbeddingQueue queue;

    long documentWithPendingChunks(int n) {
        long course = jdbc.queryForObject("insert into course(name) values (?) returning id", Long.class, "Môn hàng đợi " + tag());
        long doc = jdbc.queryForObject("""
                insert into document(course_id, role, filename, size_bytes, status) values (?, 'SECONDARY', 'q.pdf', 1, 'PROCESSING')
                returning id""", Long.class, course);
        long sec = jdbc.queryForObject("""
                insert into section(document_id, ord, title, level, pdf_page, printed_page) values (?, 0, 'S', 1, 1, 1)
                returning id""", Long.class, doc);
        jdbc.update("""
                insert into chunk(document_id, section_id, ord, text, page, pdf_page, token_count, tsv)
                select ?, ?, g, 'text ' || g, 1, 1, 2, to_tsvector('english', 'text') from generate_series(0, ? - 1) g""",
                doc, sec, n);
        return doc;
    }

    @Test
    @DisplayName("S-24-5: hai luồng cùng claim(doc, 100) trên 200 đoạn PENDING → mỗi luồng 100, không giao nhau, đủ 200; lease ≈ now + 10 phút")
    void twoWorkersNeverShareChunks() throws Exception {
        long doc = documentWithPendingChunks(200);
        CountDownLatch go = new CountDownLatch(1);
        CompletableFuture<List<EmbeddingQueue.Claimed>> a = CompletableFuture.supplyAsync(() -> { awaitQuietly(go); return queue.claim(doc, 100); });
        CompletableFuture<List<EmbeddingQueue.Claimed>> b = CompletableFuture.supplyAsync(() -> { awaitQuietly(go); return queue.claim(doc, 100); });
        go.countDown();
        List<EmbeddingQueue.Claimed> ra = a.get();
        List<EmbeddingQueue.Claimed> rb = b.get();
        assertThat(ra).hasSize(100);
        assertThat(rb).hasSize(100);
        Set<Long> ids = new HashSet<>();
        ra.forEach(c -> ids.add(c.id()));
        rb.forEach(c -> assertThat(ids.add(c.id())).as("đoạn %d bị nhận hai lần", c.id()).isTrue());
        assertThat(ids).hasSize(200);
        Integer okLease = jdbc.queryForObject("""
                select count(*) from chunk where document_id=? and embed_lease_until
                between now() + interval '9 minutes' and now() + interval '11 minutes'""", Integer.class, doc);
        assertThat(okLease).isEqualTo(200);
        assertThat(queue.claim(doc, 100)).isEmpty();
    }

    @Test
    @DisplayName("S-24-6: đoạn có lease hết hạn được nhận lại; lease còn hạn thì không")
    void expiredLeaseIsReclaimed() {
        long doc = documentWithPendingChunks(10);
        jdbc.update("update chunk set embed_lease_until = now() - interval '1 second' where document_id=? and ord < 5", doc);
        jdbc.update("update chunk set embed_lease_until = now() + interval '5 minutes' where document_id=? and ord >= 5", doc);
        List<EmbeddingQueue.Claimed> got = queue.claim(doc, 100);
        assertThat(got).extracting(EmbeddingQueue.Claimed::ord).containsExactly(0, 1, 2, 3, 4);
    }

    private static void awaitQuietly(CountDownLatch l) {
        try { l.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
