package vn.ontap.support;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.Capability;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/**
 * Mô hình chat giả cho test: không gọi Gemini. Trả lời bằng hàm cấu hình được,
 * ghi lại request cuối cùng để test kiểm ngữ cảnh gửi cho mô hình.
 */
public class FakeChatModel implements ChatModel {

    private volatile Function<ChatRequest, String> responder = req -> "{\"answer\":\"\",\"chunkIds\":[]}";
    private volatile RuntimeException failure;
    private final AtomicInteger calls = new AtomicInteger();
    private final List<ChatRequest> requests = new ArrayList<>();

    public void reset() {
        responder = req -> "{\"answer\":\"\",\"chunkIds\":[]}";
        failure = null;
        calls.set(0);
        synchronized (requests) { requests.clear(); }
    }

    public void respondWith(Function<ChatRequest, String> responder) { this.responder = responder; }

    public void failWith(RuntimeException failure) { this.failure = failure; }

    public int calls() { return calls.get(); }

    public ChatRequest lastRequest() {
        synchronized (requests) { return requests.isEmpty() ? null : requests.get(requests.size() - 1); }
    }

    public static String userText(ChatRequest request) {
        StringBuilder sb = new StringBuilder();
        for (ChatMessage m : request.messages()) {
            if (m instanceof UserMessage um) sb.append(um.singleText()).append('\n');
        }
        return sb.toString();
    }

    public static String systemText(ChatRequest request) {
        StringBuilder sb = new StringBuilder();
        for (ChatMessage m : request.messages()) {
            if (m instanceof SystemMessage sm) sb.append(sm.text()).append('\n');
        }
        return sb.toString();
    }

    @Override
    public ChatResponse doChat(ChatRequest request) {
        calls.incrementAndGet();
        synchronized (requests) { requests.add(request); }
        if (failure != null) throw failure;
        return ChatResponse.builder().aiMessage(AiMessage.from(responder.apply(request))).build();
    }

    @Override
    public Set<Capability> supportedCapabilities() {
        return Set.of(Capability.RESPONSE_FORMAT_JSON_SCHEMA);
    }
}
