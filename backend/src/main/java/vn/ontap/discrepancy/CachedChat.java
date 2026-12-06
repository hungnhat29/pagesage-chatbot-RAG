package vn.ontap.discrepancy;

import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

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

    public CachedChat(ChatModel primary, @Qualifier("fallbackChatModel") ObjectProvider<ChatModel> fallback, JdbcTemplate jdbc) {
        this.primary = primary;
        this.fallback = fallback.getIfAvailable();
        this.jdbc = jdbc;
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

    public boolean isCached(Prompt p, String user) {
        Integer n = jdbc.queryForObject("select count(*) from llm_cache where key = ?", Integer.class, key(p, user));
        return n != null && n > 0;
    }

    public String call(Prompt p, String user) {
        String k = key(p, user);
        var hit = jdbc.query("select response from llm_cache where key = ?", (rs, i) -> rs.getString(1), k);
        if (!hit.isEmpty()) return hit.get(0);
        ChatRequest req = ChatRequest.builder().messages(SystemMessage.from(p.text()), UserMessage.from(user)).build();
        String text;
        try {
            text = primary.chat(req).aiMessage().text();
        } catch (RuntimeException primaryError) {
            if (fallback == null) throw primaryError;
            log.warn("{} mô hình chính lỗi ({}), chuyển sang dự phòng", p.kind(), primaryError.toString());
            text = fallback.chat(req).aiMessage().text();
        }
        jdbc.update("insert into llm_cache(key, kind, response) values (?, ?, ?) on conflict (key) do nothing", k, p.kind(),
                text == null ? "" : text);
        return text == null ? "" : text;
    }
}
