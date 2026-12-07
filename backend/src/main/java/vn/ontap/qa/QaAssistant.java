package vn.ontap.qa;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/** AiService hỏi đáp (US-11). Prompt nằm trong resources/prompts, có dòng phiên bản. */
public interface QaAssistant {

    @SystemMessage(fromResource = "/prompts/qa-system.md")
    @UserMessage(fromResource = "/prompts/qa-answer.md")
    AnswerWithCitations answer(@V("question") String question, @V("context") String context);

    /** US-25 R-25-10, R-25-11: câu hỏi trong cuộc trò chuyện ({@code history}) và/hoặc theo mục ({@code scope}). */
    @SystemMessage(fromResource = "/prompts/qa-system.md")
    @UserMessage(fromResource = "/prompts/qa-answer-chat.md")
    AnswerWithCitations answerChat(@V("question") String question, @V("history") String history,
                                   @V("scope") String scope, @V("context") String context);
}
