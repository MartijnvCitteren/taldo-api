package eu.taldo.api.adapter.out.ai.mistral;

import eu.taldo.api.application.port.out.employer.WebsiteProfileGenerator;
import eu.taldo.api.application.port.out.employer.WebsiteProfileResult;
import eu.taldo.api.domain.employer.valueobject.WebsiteProfileFailureReason;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.mistralai.MistralAiChatOptions;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.stereotype.Component;

/**
 * Writes a website profile with Mistral through Spring AI. The text it gets has already passed the
 * prompt-injection screening; this adapter still treats it as untrusted, with the same layers as
 * the vacancy description generator: one fixed task in one call, the text only inside a delimited
 * data block, a strict JSON schema in which the model can refuse ({@code describesEmployer}), a
 * per-call canary token, and the output rules of {@link WebsiteProfileValidator}.
 *
 * <p>Never throws for a failed profile; every failure becomes a {@link
 * WebsiteProfileResult.Rejected}. Nothing here logs the prompt, the website text or the output.
 */
@Log4j2
@Component
@RequiredArgsConstructor
public class MistralWebsiteProfileGenerator implements WebsiteProfileGenerator {
  private static final BeanOutputConverter<MistralWebsiteProfileResponse> OUTPUT_CONVERTER =
      new BeanOutputConverter<>(MistralWebsiteProfileResponse.class);

  /** Low: the profile restates facts from the page, it does not need to be lively. */
  private static final double TEMPERATURE = 0.3;

  /** Room for both fields at their limits in JSON, and no more. */
  private static final int MAX_TOKENS = 600;

  private final ChatClient chatClient;
  private final WebsiteProfilePrompt prompt;

  @Override
  public WebsiteProfileResult generate(String websiteText) {
    var canary = MistralResponses.newCanary();
    try {
      return processResponse(callMistral(websiteText, canary), canary);
    } catch (InvalidModelOutputException e) {
      log.warn("Mistral website profile is invalid: {}", e.getMessage());
      return rejected(WebsiteProfileFailureReason.INVALID_OUTPUT);
    } catch (NonTransientAiException e) {
      log.error("Mistral refused the website profile request: {}", e.getMessage());
      return rejected(WebsiteProfileFailureReason.PROVIDER_ERROR);
    } catch (RuntimeException e) {
      log.warn("Mistral website profile call failed after its retries: {}", e.toString());
      return rejected(WebsiteProfileFailureReason.PROVIDER_ERROR);
    }
  }

  private ChatResponse callMistral(String websiteText, String canary) {
    return chatClient
        .prompt()
        .options(
            MistralAiChatOptions.builder()
                .temperature(TEMPERATURE)
                .maxTokens(MAX_TOKENS)
                .outputSchema(OUTPUT_CONVERTER.getJsonSchema()))
        .system(prompt.system(canary))
        .user(prompt.user(websiteText))
        .call()
        .chatResponse();
  }

  private WebsiteProfileResult processResponse(ChatResponse response, String canary) {
    var text = MistralResponses.usableText(response, canary);
    var answer = parse(text);
    if (!answer.describesEmployer()) {
      log.info("Mistral found that the website does not describe an organisation");
      return rejected(WebsiteProfileFailureReason.CONTENT_REJECTED);
    }
    WebsiteProfileValidator.validate(answer);
    return new WebsiteProfileResult.Profiled(
        answer.summary(),
        answer.toneOfVoice(),
        response.getMetadata().getModel(),
        WebsiteProfilePrompt.VERSION);
  }

  private static MistralWebsiteProfileResponse parse(String text) {
    try {
      return OUTPUT_CONVERTER.convert(text);
    } catch (RuntimeException e) {
      throw new InvalidModelOutputException(
          "does not match the website profile schema: " + e.getClass().getName());
    }
  }

  private static WebsiteProfileResult rejected(WebsiteProfileFailureReason reason) {
    return new WebsiteProfileResult.Rejected(reason);
  }
}
