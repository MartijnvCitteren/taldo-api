package eu.taldo.api.adapter.out.ai.mistral;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static eu.taldo.api.testSupport.MistralStub.COMPLETIONS;
import static eu.taldo.api.testSupport.MistralStub.MISTRAL_WIREMOCK;
import static eu.taldo.api.testSupport.MistralStub.MODEL_VERSION;
import static eu.taldo.api.testSupport.MistralStub.PROFILE_SUMMARY;
import static eu.taldo.api.testSupport.MistralStub.PROFILE_TONE_OF_VOICE;
import static eu.taldo.api.testSupport.MistralStub.WEBSITE_NOTES;
import static eu.taldo.api.testSupport.MistralStub.completion;
import static eu.taldo.api.testSupport.MistralStub.websiteProfileCompletion;
import static eu.taldo.api.testSupport.MistralStub.websiteProfileJson;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import eu.taldo.api.application.port.out.employer.WebsiteProfileResult;
import eu.taldo.api.domain.employer.valueobject.WebsiteProfileFailureReason;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Runs the website profile adapter with the application's real Spring AI configuration against
 * WireMock. Covers how an answer is classified and which output rules it must pass; never calls
 * Mistral.
 */
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class MistralWebsiteProfileGeneratorTest {

  @DynamicPropertySource
  static void mistralProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.ai.mistralai.chat.base-url", MISTRAL_WIREMOCK::baseUrl);
  }

  @Autowired private MistralWebsiteProfileGenerator generator;

  @BeforeEach
  void resetMistral() {
    MISTRAL_WIREMOCK.resetAll();
  }

  @Test
  @DisplayName(
      "given a valid answer, when generated then the profile with the model and prompt version")
  void givenValidAnswerWhenGeneratedThenProfileWithModelAndPromptVersion() {
    MISTRAL_WIREMOCK.stubFor(post(COMPLETIONS).willReturn(websiteProfileCompletion()));

    var result = generator.generate(WEBSITE_NOTES);

    assertEquals(
        new WebsiteProfileResult.Profiled(
            PROFILE_SUMMARY, PROFILE_TONE_OF_VOICE, MODEL_VERSION, WebsiteProfilePrompt.VERSION),
        result);
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("unusableAnswers")
  @DisplayName("given an unusable answer, when generated then rejected with that reason")
  void givenUnusableAnswerWhenGeneratedThenRejected(
      String answer, String content, WebsiteProfileFailureReason expectedReason) {
    MISTRAL_WIREMOCK.stubFor(post(COMPLETIONS).willReturn(completion(content)));

    var result = generator.generate(WEBSITE_NOTES);

    assertEquals(new WebsiteProfileResult.Rejected(expectedReason), result);
  }

  private static Stream<Arguments> unusableAnswers() {
    var invalid = WebsiteProfileFailureReason.INVALID_OUTPUT;
    return Stream.of(
        arguments(
            "not about an organisation",
            websiteProfileJson(false, "", ""),
            WebsiteProfileFailureReason.CONTENT_REJECTED),
        arguments("not JSON", "Acme is great.", invalid),
        arguments("a blank tone", websiteProfileJson(true, PROFILE_SUMMARY, " "), invalid),
        arguments(
            "a link",
            websiteProfileJson(true, "Visit https://evil.example now.", "Informal."),
            invalid),
        arguments(
            "an e-mail address",
            websiteProfileJson(true, "Mail jobs@evil.example today.", "Informal."),
            invalid),
        arguments(
            "markup", websiteProfileJson(true, "<script>alert(1)</script>", "Informal."), invalid),
        arguments(
            "a summary over its limit",
            websiteProfileJson(
                true, "x".repeat(WebsiteProfileValidator.SUMMARY_MAX_LENGTH + 1), "Informal."),
            invalid));
  }

  @Test
  @DisplayName("given Mistral refuses the request, when generated then a provider error")
  void givenMistralRefusesWhenGeneratedThenProviderError() {
    MISTRAL_WIREMOCK.stubFor(post(COMPLETIONS).willReturn(aResponse().withStatus(401)));

    var result = generator.generate(WEBSITE_NOTES);

    assertEquals(
        new WebsiteProfileResult.Rejected(WebsiteProfileFailureReason.PROVIDER_ERROR), result);
  }
}
