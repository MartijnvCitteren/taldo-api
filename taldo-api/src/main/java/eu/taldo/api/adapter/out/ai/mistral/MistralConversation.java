package eu.taldo.api.adapter.out.ai.mistral;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import tools.jackson.databind.JsonNode;

/**
 * The parts of Mistral's Conversations API ({@code POST /v1/conversations}) the website reader
 * uses. Spring AI only speaks Mistral's Chat Completions API, which has no built-in web access.
 */
final class MistralConversation {

  private MistralConversation() {}

  /**
   * One conversation, not stored at Mistral ({@code store: false}), so the website's text is not
   * kept there after the call.
   */
  record Request(
      String model,
      String instructions,
      String inputs,
      List<Tool> tools,
      @JsonProperty("completion_args") CompletionArgs completionArgs,
      boolean store,
      boolean stream) {}

  /** A built-in tool, such as {@code web_search}. */
  record Tool(String type) {}

  record CompletionArgs(double temperature, @JsonProperty("max_tokens") int maxTokens) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  record Response(List<Output> outputs) {}

  /**
   * One entry of the answer: a tool execution or a message. A message's {@code content} is a plain
   * string or a list of chunks ({@code text}, {@code tool_reference} with the {@code url} of a
   * source).
   */
  @JsonIgnoreProperties(ignoreUnknown = true)
  record Output(String type, JsonNode content) {}
}
