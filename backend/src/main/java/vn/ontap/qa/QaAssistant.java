package vn.ontap.qa;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/** AiService hỏi đáp (US-11). Prompt nằm trong resources/prompts, có dòng phiên bản. */
public interface QaAssistant {

    @SystemMessage(fromResource = "/prompts/qa-system.md")
    @UserMessage(fromResource = "/prompts/qa-answer.md")
    AnswerWithCitations answer(@V("question") String question, @V("context") String context);
}
