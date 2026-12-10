package eu.taldo.api.adapter.out.ai.mistral;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static eu.taldo.api.testSupport.MistralStub.CONVERSATIONS;
import static eu.taldo.api.testSupport.MistralStub.MISTRAL_WIREMOCK;
import static eu.taldo.api.testSupport.MistralStub.WEBSITE;
import static eu.taldo.api.testSupport.MistralStub.WEBSITE_NOTES;
import static eu.taldo.api.testSupport.MistralStub.conversationCompletion;
import static eu.taldo.api.testSupport.MistralStub.websiteReadCompletion;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.taldo.api.application.exception.WebsiteUnreadableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.HttpServerErrorException;

/**
 * Runs the website reader with the application's configuration against WireMock with the response
 * shape of Mistral's Conversations API. Covers the request it sends and how it checks the answer;
 * never calls Mistral, and no website is ever requested.
 */
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class MistralWebsiteReaderTest {

  @DynamicPropertySource
  static void mistralProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.ai.mistralai.chat.base-url", MISTRAL_WIREMOCK::baseUrl);
  }

  @Autowired private MistralWebsiteReader reader;

  @BeforeEach
  void resetMistral() {
    MISTRAL_WIREMOCK.resetAll();
  }

  @Test
  @DisplayName(
      "given a website, when read then Mistral gets one unstored conversation with web search and"
          + " the website inside a delimited block")
  void givenWebsiteWhenReadThenOneUnstoredConversationWithWebSearch() {
    MISTRAL_WIREMOCK.stubFor(post(CONVERSATIONS).willReturn(websiteReadCompletion()));

    reader.readText(WEBSITE);

    MISTRAL_WIREMOCK.verify(
        postRequestedFor(urlEqualTo(CONVERSATIONS))
            .withHeader("Authorization", equalTo("Bearer test-key"))
            .withRequestBody(matchingJsonPath("$.model", equalTo("mistral-small-latest")))
            .withRequestBody(matchingJsonPath("$.tools[0].type", equalTo("web_search")))
            .withRequestBody(matchingJsonPath("$.store", equalTo("false")))
            .withRequestBody(matchingJsonPath("$.completion_args.temperature", equalTo("0.0")))
            .withRequestBody(matchingJsonPath("$.instructions", containing("ref-")))
            .withRequestBody(
                matchingJsonPath(
                    "$.inputs", containing("[[[website]]]\n" + WEBSITE + "\n[[[/website]]]"))));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "https://www.acme-logistics.nl/over-ons",
        "https://acme-logistics.nl/",
        "https://werken.acme-logistics.nl/vacatures"
      })
  @DisplayName("given a source on the website's domain, when read then the notes are returned")
  void givenSourceOnWebsiteDomainWhenReadThenNotesReturned(String source) {
    MISTRAL_WIREMOCK.stubFor(
        post(CONVERSATIONS).willReturn(conversationCompletion(WEBSITE_NOTES, source)));

    var result = reader.readText(WEBSITE);

    assertEquals(WEBSITE_NOTES, result);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"https://www.kvk.nl/acme-logistics", "https://acme-logistics.nl.evil.com/"})
  @DisplayName(
      "given sources only on other domains, when read then unreadable: the notes are not from the"
          + " website")
  void givenSourcesOnOtherDomainsWhenReadThenUnreadable(String source) {
    MISTRAL_WIREMOCK.stubFor(
        post(CONVERSATIONS).willReturn(conversationCompletion(WEBSITE_NOTES, source)));

    assertThrows(WebsiteUnreadableException.class, () -> reader.readText(WEBSITE));
  }

  @Test
  @DisplayName("given Mistral could not open the website, when read then unreadable")
  void givenMistralCouldNotOpenWebsiteWhenReadThenUnreadable() {
    MISTRAL_WIREMOCK.stubFor(
        post(CONVERSATIONS)
            .willReturn(conversationCompletion(WebsiteReadingPrompt.UNREADABLE, WEBSITE + "/404")));

    assertThrows(WebsiteUnreadableException.class, () -> reader.readText(WEBSITE));
  }

  @Test
  @DisplayName(
      "given notes with invisible characters and over the limit, when read then they are removed"
          + " and the notes capped")
  void givenNotesWithInvisibleCharactersAndOverLimitWhenReadThenCleanedAndCapped() {
    var notes = "Acme​ delivers.\u0007 " + "x".repeat(MistralWebsiteReader.MAX_TEXT_LENGTH);
    MISTRAL_WIREMOCK.stubFor(
        post(CONVERSATIONS).willReturn(conversationCompletion(notes, WEBSITE)));

    var result = reader.readText(WEBSITE);

    assertEquals(MistralWebsiteReader.MAX_TEXT_LENGTH, result.length());
    assertFalse(result.contains("​"));
    assertFalse(result.contains("\u0007"));
  }

  @Test
  @DisplayName("given Mistral fails, when read then the provider error propagates")
  void givenMistralFailsWhenReadThenProviderErrorPropagates() {
    MISTRAL_WIREMOCK.stubFor(post(CONVERSATIONS).willReturn(aResponse().withStatus(503)));

    assertThrows(HttpServerErrorException.class, () -> reader.readText(WEBSITE));
  }
}
