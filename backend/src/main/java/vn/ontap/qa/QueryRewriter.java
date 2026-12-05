package vn.ontap.qa;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/** US-12 / R-11-2: viết lại câu hỏi tiếng Việt thành truy vấn tìm kiếm tiếng Anh. Prompt có dòng phiên bản. */
public interface QueryRewriter {
    @SystemMessage(fromResource = "/prompts/qa-rewrite.md")
    @UserMessage("{{question}}")
    String rewrite(@V("question") String question);
}
