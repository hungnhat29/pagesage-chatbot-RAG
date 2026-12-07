package vn.ontap.qa;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.service.AiServices;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class QaConfig {

    /** Mô hình chính + dự phòng (có thể null) — S-11-6. */
    public record QaAssistants(QaAssistant primary, QaAssistant fallback) {}

    @Bean
    QaAssistants qaAssistants(ChatModel chatModel, @Qualifier("fallbackChatModel") ObjectProvider<ChatModel> fallback) {
        ChatModel fb = fallback.getIfAvailable();
        return new QaAssistants(build(chatModel), fb == null ? null : build(fb));
    }

    @Bean
    QueryRewriter queryRewriter(@Qualifier("rewriteChatModel") ChatModel model) {
        return AiServices.builder(QueryRewriter.class).chatModel(model).build();
    }

    @Bean
    FollowUpRewriter followUpRewriter(@Qualifier("rewriteChatModel") ChatModel model) {
        return AiServices.builder(FollowUpRewriter.class).chatModel(model).build();
    }

    private static QaAssistant build(ChatModel model) {
        return AiServices.builder(QaAssistant.class).chatModel(model).build();
    }
}
