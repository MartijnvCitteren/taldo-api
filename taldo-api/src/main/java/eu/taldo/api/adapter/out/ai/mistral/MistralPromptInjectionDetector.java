package eu.taldo.api.adapter.out.ai.mistral;

import eu.taldo.api.application.port.out.employer.PromptInjectionDetector;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.mistralai.MistralAiChatOptions;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.stereotype.Component;

/**
 * Screens untrusted text for prompt injection with a separate Mistral call: a classifier with one
 * narrow task, temperature 0 and an answer forced into a single boolean. Spring AI 2.1's {@code
 * DecisionModel} would fit this job, but has no Mistral implementation, and the platform stays on a
 * European model.
 *
 * <p>A classifier can be fooled too, so this is one layer of several (ADR 0011), never the only
 * one. Any failure is {@code NOT_SCREENED}, which the caller treats as unsafe. Nothing here logs
 * the text or the answer.
 */
@Log4j2
@Component
@RequiredArgsConstructor
public class MistralPromptInjectionDetector implements PromptInjectionDetector {
  private static final BeanOutputConverter<MistralScreeningResponse> OUTPUT_CONVERTER =
      new BeanOutputConverter<>(MistralScreeningResponse.class);

  /** Deterministic: the same text must get the same verdict. */
  private static final double TEMPERATURE = 0.0;

  /** The answer is one boolean in JSON; a longer answer is not a verdict. */
  private static final int MAX_TOKENS = 50;

  private final ChatClient chatClient;
  private final PromptInjectionScreeningPrompt prompt;

  @Override
  public Screening screen(String untrustedText) {
    var canary = MistralResponses.newCanary();
    try {
      var text = MistralResponses.usableText(callMistral(untrustedText, canary), canary);
      return toScreening(parse(text));
    } catch (NonTransientAiException e) {
      log.error("Mistral refused the screening request: {}", e.getMessage());
      return Screening.NOT_SCREENED;
    } catch (RuntimeException e) {
      log.warn("Screening failed, the text counts as unsafe: {}", e.toString());
      return Screening.NOT_SCREENED;
    }
  }

  private ChatResponse callMistral(String untrustedText, String canary) {
    return chatClient
        .prompt()
        .options(
            MistralAiChatOptions.builder()
                .temperature(TEMPERATURE)
                .maxTokens(MAX_TOKENS)
                .outputSchema(OUTPUT_CONVERTER.getJsonSchema()))
        .system(prompt.system(canary))
        .user(prompt.user(untrustedText))
        .call()
        .chatResponse();
  }

  private static MistralScreeningResponse parse(String text) {
    try {
      return OUTPUT_CONVERTER.convert(text);
    } catch (RuntimeException e) {
      throw new InvalidModelOutputException(
          "does not match the screening schema: " + e.getClass().getName());
    }
  }

  private static Screening toScreening(MistralScreeningResponse answer) {
    if (answer.containsAiInstructions()) {
      log.info(
          "Screening {} found instructions aimed at an AI", PromptInjectionScreeningPrompt.VERSION);
      return Screening.INJECTION_SUSPECTED;
    }
    return Screening.CLEAN;
  }
}
