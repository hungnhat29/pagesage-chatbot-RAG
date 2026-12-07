package vn.ontap.qa;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/**
 * US-25 R-25-10, R-25-11: viết lại câu hỏi tiếp (có hội thoại trước, có thể kèm mục đang hỏi) thành MỘT truy vấn tìm kiếm
 * tiếng Anh độc lập. Prompt có dòng phiên bản.
 */
public interface FollowUpRewriter {
    @SystemMessage(fromResource = "/prompts/qa-rewrite-followup.md")
    @UserMessage("""
            Hội thoại trước:
            {{history}}

            {{scope}}
            Câu hỏi tiếp của sinh viên:
            {{question}}""")
    String rewrite(@V("question") String question, @V("history") String history, @V("scope") String scope);
}
