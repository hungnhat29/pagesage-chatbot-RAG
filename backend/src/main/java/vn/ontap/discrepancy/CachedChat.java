package vn.ontap.discrepancy;

import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import vn.ontap.ai.AiErrors;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lượt gọi mô hình chat có cache (US-08 R-08-1): khóa = sha256(loại + phiên bản prompt + hệ thống + đầu vào).
 * Trùng khóa → trả kết quả đã lưu, không gọi mô hình. Mô hình chính lỗi → hỏi lại một lần bằng dự phòng (S-11-6).
 */
@Component
public class CachedChat {
    private static final Logger log = LoggerFactory.getLogger(CachedChat.class);
    private static final Pattern VERSION = Pattern.compile("<!--\\s*prompt:\\s*([\\w-]+ v\\d+)\\s*-->");

    /** Prompt nạp từ classpath kèm phiên bản ở dòng đầu. */
    public record Prompt(String kind, String version, String text) {}

    private final ChatModel primary;
    private final ChatModel fallback;
    private final JdbcTemplate jdbc;
    private final long rateLimitWaitMs;
    private final int rateLimitRetries;

    public CachedChat(ChatModel primary, @Qualifier("fallbackChatModel") ObjectProvider<ChatModel> fallback, JdbcTemplate jdbc,
                      @Value("${app.discrepancy.rate-limit-wait-ms:60000}") long rateLimitWaitMs,
                      @Value("${app.discrepancy.rate-limit-retries:5}") int rateLimitRetries) {
        this.primary = primary;
        this.fallback = fallback.getIfAvailable();
        this.jdbc = jdbc;
        this.rateLimitWaitMs = rateLimitWaitMs;
        this.rateLimitRetries = rateLimitRetries;
    }

    /** Một lượt: chính, lỗi thì dự phòng một lần (S-11-6). */
    private String once(Prompt p, ChatRequest req) {
        try {
            return primary.chat(req).aiMessage().text();
        } catch (RuntimeException primaryError) {
            if (fallback == null) throw primaryError;
            log.warn("{} mô hình chính lỗi ({}), chuyển sang dự phòng", p.kind(), primaryError.toString());
            return fallback.chat(req).aiMessage().text();
        }
    }

    public static Prompt load(String kind) {
        try {
            String text = new ClassPathResource("prompts/" + kind + ".md").getContentAsString(StandardCharsets.UTF_8);
            Matcher m = VERSION.matcher(text);
            if (!m.find()) throw new IllegalStateException("prompt " + kind + " thiếu dòng phiên bản");
            return new Prompt(kind, m.group(1), text);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static String key(Prompt p, String user) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update((p.kind() + "\n" + p.version() + "\n" + p.text() + "\n" + user).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(md.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Phản hồi đã lưu (nếu có) — không gọi mô hình. */
    public java.util.Optional<String> cached(Prompt p, String user) {
        return jdbc.query("select response from llm_cache where key = ?", (rs, i) -> rs.getString(1), key(p, user))
                .stream().findFirst();
    }

    public boolean isCached(Prompt p, String user) {
        Integer n = jdbc.queryForObject("select count(*) from llm_cache where key = ?", Integer.class, key(p, user));
        return n != null && n > 0;
    }

    public String call(Prompt p, String user) {
        String k = key(p, user);
        var hit = jdbc.query("select response from llm_cache where key = ?", (rs, i) -> rs.getString(1), k);
        if (!hit.isEmpty()) return hit.get(0);
        ChatRequest req = ChatRequest.builder().messages(SystemMessage.from(p.text()), UserMessage.from(user)).build();
        String text = null;
        for (int attempt = 0; ; attempt++) {
            try {
                text = once(p, req);
                break;
            } catch (RuntimeException e) {
                if (!AiErrors.isRateLimit(e) || attempt >= rateLimitRetries) throw e;
                log.info("{} gặp 429, chờ {} ms rồi thử lại ({}/{})", p.kind(), rateLimitWaitMs, attempt + 1, rateLimitRetries);
                try {
                    Thread.sleep(rateLimitWaitMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
            }
        }
        jdbc.update("insert into llm_cache(key, kind, response) values (?, ?, ?) on conflict (key) do nothing", k, p.kind(),
                text == null ? "" : text);
        return text == null ? "" : text;
    }
}
