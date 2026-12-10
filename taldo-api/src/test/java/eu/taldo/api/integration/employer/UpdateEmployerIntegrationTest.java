package eu.taldo.api.integration.employer;

import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static eu.taldo.api.testSupport.KeycloakStub.accessToken;
import static eu.taldo.api.testSupport.MistralStub.COMPLETIONS;
import static eu.taldo.api.testSupport.MistralStub.CONVERSATIONS;
import static eu.taldo.api.testSupport.MistralStub.MISTRAL_WIREMOCK;
import static eu.taldo.api.testSupport.MistralStub.PROFILE_SUMMARY;
import static eu.taldo.api.testSupport.MistralStub.PROFILE_TONE_OF_VOICE;
import static eu.taldo.api.testSupport.MistralStub.SCREENING_PROMPT;
import static eu.taldo.api.testSupport.MistralStub.WEBSITE;
import static eu.taldo.api.testSupport.MistralStub.WEBSITE_NOTES;
import static eu.taldo.api.testSupport.MistralStub.WEBSITE_PROFILE_PROMPT;
import static eu.taldo.api.testSupport.MistralStub.conversationCompletion;
import static eu.taldo.api.testSupport.MistralStub.screeningCompletion;
import static eu.taldo.api.testSupport.MistralStub.websiteProfileCompletion;
import static eu.taldo.api.testSupport.MistralStub.websiteReadCompletion;
import static eu.taldo.api.testSupport.SeededAccounts.asAcmeMember;
import static eu.taldo.api.testSupport.SeededAccounts.asAcmeOwner;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

import eu.taldo.api.integration.BaseIntegrationTest;
import eu.taldo.api.testSupport.SeededAccounts;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.jdbc.Sql;

/**
 * Changing the logged-in user's employer ({@code PATCH /employer}), only through the API, with
 * Mistral on WireMock. The website profile runs in the background; the test executor finishes it
 * before the {@code PATCH} returns, so the next {@code GET} shows its outcome. The seed ({@code
 * identity-acme.sql}) has Acme with only a name and its e-mail domain.
 */
@Sql(SeededAccounts.SEED)
class UpdateEmployerIntegrationTest extends BaseIntegrationTest {
  private static final String PROBLEM_JSON = "application/problem+json";
  private static final String SEEDED_TIMESTAMP = "2026-01-01T09:00:00Z";
  private static final String WEBSITE_BODY = "{\"links\": {\"website\": \"" + WEBSITE + "\"}}";

  @BeforeEach
  void stubMistral() {
    MISTRAL_WIREMOCK.resetAll();
    MISTRAL_WIREMOCK.stubFor(post(CONVERSATIONS).willReturn(websiteReadCompletion()));
    MISTRAL_WIREMOCK.stubFor(
        post(COMPLETIONS)
            .withRequestBody(containing(SCREENING_PROMPT))
            .willReturn(screeningCompletion(false)));
    MISTRAL_WIREMOCK.stubFor(
        post(COMPLETIONS)
            .withRequestBody(containing(WEBSITE_PROFILE_PROMPT))
            .willReturn(websiteProfileCompletion()));
  }

  @Test
  @DisplayName(
      "given an employer with a description and address, when the owner sends only a new name then"
          + " 200 with the new name and every other field as it was")
  void givenDescriptionAndAddressWhenOwnerSendsOnlyNameThen200WithOtherFieldsAsTheyWere() {
    patchAsOwner(
        """
        {
          "description": "We store and deliver goods for web shops.",
          "address": {
            "street": "Ringbaan-West",
            "houseNumber": "240A",
            "postalCode": "5038 KE",
            "city": "Tilburg",
            "country": "NL"
          }
        }
        """);

    patchAsOwner("{\"name\": \"Acme Logistics B.V.\"}")
        .body("name", equalTo("Acme Logistics B.V."))
        .body("emailDomain", equalTo("acme.nl"))
        .body("description", equalTo("We store and deliver goods for web shops."))
        .body("address.city", equalTo("Tilburg"))
        .body("address.houseNumber", equalTo("240A"))
        .body("createdAt", equalTo(SEEDED_TIMESTAMP));
    getAsOwner()
        .body("name", equalTo("Acme Logistics B.V."))
        .body("description", equalTo("We store and deliver goods for web shops."))
        .body("lastModifiedAt", not(equalTo(SEEDED_TIMESTAMP)));
  }

  @Test
  @DisplayName(
      "given registration numbers and links, when an empty registration and smaller links are sent"
          + " then each section is replaced as a whole")
  void givenRegistrationAndLinksWhenEmptyRegistrationAndSmallerLinksSentThenReplacedAsWhole() {
    patchAsOwner(
        """
        {
          "registration": {"chamberOfCommerceNumber": "12345678", "vatNumber": "NL123456789B01"},
          "links": {
            "linkedIn": "https://www.linkedin.com/company/acme",
            "instagram": "https://www.instagram.com/acme"
          }
        }
        """);

    patchAsOwner(
            """
            {"registration": {}, "links": {"linkedIn": "https://www.linkedin.com/company/acme"}}
            """)
        .body("registration", nullValue())
        .body("links.linkedIn", equalTo("https://www.linkedin.com/company/acme"))
        .body("links.instagram", nullValue());
    getAsOwner().body("registration", nullValue());
  }

  @Test
  @DisplayName(
      "given fields sent as null or a body without fields, when updated then 200 unchanged")
  void givenNullFieldsOrEmptyBodyWhenUpdatedThen200Unchanged() {
    patchAsOwner("{\"name\": null, \"address\": null}").body("name", equalTo("Acme"));

    patchAsOwner("{}")
        .body("name", equalTo("Acme"))
        .body("lastModifiedAt", equalTo(SEEDED_TIMESTAMP));
  }

  @Test
  @DisplayName(
      "given an active member who is not the admin, when updating then 403 and the employer stays"
          + " as it was")
  void givenActiveMemberWhenUpdatingThen403AndEmployerUnchanged() {
    asAcmeMember()
        .contentType(ContentType.JSON)
        .body("{\"name\": \"Hacked\"}")
        .when()
        .patch("/employer")
        .then()
        .statusCode(HttpStatus.FORBIDDEN.value())
        .contentType(PROBLEM_JSON);

    getAsOwner().body("name", equalTo("Acme"));
  }

  @Test
  @DisplayName("given a member pending approval, when updating then 403")
  void givenMemberPendingApprovalWhenUpdatingThen403() {
    given()
        .auth()
        .oauth2(accessToken(SeededAccounts.PENDING_MEMBER_SUBJECT))
        .contentType(ContentType.JSON)
        .body("{\"name\": \"Hacked\"}")
        .when()
        .patch("/employer")
        .then()
        .statusCode(HttpStatus.FORBIDDEN.value());
  }

  @Test
  @DisplayName("given no access token, when updating then 401")
  void givenNoAccessTokenWhenUpdatingThen401() {
    given()
        .contentType(ContentType.JSON)
        .body("{\"name\": \"Hacked\"}")
        .when()
        .patch("/employer")
        .then()
        .statusCode(HttpStatus.UNAUTHORIZED.value());
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource(
      delimiter = '|',
      value = {
        "description | {\"description\": \"We <b>deliver</b>.\"}",
        "description | {\"description\": \"We deliver.\\u0007\"}",
        "name | {\"name\": \"Acme <script>\"}",
        "links.website | {\"links\": {\"website\": \"ftp://acme.nl\"}}",
        "registration.chamberOfCommerceNumber | {\"registration\": {\"chamberOfCommerceNumber\": \"123\"}}"
      })
  @DisplayName("given a request that breaks the contract, when updated then 400 naming the field")
  void givenRequestThatBreaksContractWhenUpdatedThen400NamingTheField(
      String expectedField, String body) {
    asAcmeOwner()
        .contentType(ContentType.JSON)
        .body(body)
        .when()
        .patch("/employer")
        .then()
        .statusCode(HttpStatus.BAD_REQUEST.value())
        .contentType(PROBLEM_JSON)
        .body("errors[0].field", equalTo(expectedField));
  }

  @Test
  @DisplayName(
      "given a new website, when updated then 200 with a ready website profile from one reading"
          + " conversation, one screening and one profile call")
  void givenNewWebsiteWhenUpdatedThen200WithReadyWebsiteProfile() {
    patchAsOwner(WEBSITE_BODY).body("links.website", equalTo(WEBSITE));

    getAsOwner()
        .body("websiteProfile.website", equalTo(WEBSITE))
        .body("websiteProfile.status", equalTo("READY"))
        .body("websiteProfile.summary", equalTo(PROFILE_SUMMARY))
        .body("websiteProfile.toneOfVoice", equalTo(PROFILE_TONE_OF_VOICE))
        .body("websiteProfile.generatedAt", notNullValue())
        .body("description", nullValue());

    MISTRAL_WIREMOCK.verify(1, postRequestedFor(urlEqualTo(CONVERSATIONS)));
    MISTRAL_WIREMOCK.verify(
        1,
        postRequestedFor(urlEqualTo(COMPLETIONS))
            .withRequestBody(containing(SCREENING_PROMPT))
            .withRequestBody(containing("Acme Logistics stores and delivers goods")));
    MISTRAL_WIREMOCK.verify(
        1,
        postRequestedFor(urlEqualTo(COMPLETIONS))
            .withRequestBody(containing(WEBSITE_PROFILE_PROMPT)));
  }

  @Test
  @DisplayName(
      "given website notes with instructions aimed at an AI, when updated then the profile failed"
          + " and the profile model never saw them")
  void givenNotesWithAiInstructionsWhenUpdatedThenFailedAndProfileModelNeverSawThem() {
    MISTRAL_WIREMOCK.stubFor(
        post(COMPLETIONS)
            .withRequestBody(containing(SCREENING_PROMPT))
            .willReturn(screeningCompletion(true)));

    patchAsOwner(WEBSITE_BODY);

    getAsOwner()
        .body("websiteProfile.status", equalTo("FAILED"))
        .body("websiteProfile.summary", nullValue())
        .body("websiteProfile.generatedAt", nullValue());

    MISTRAL_WIREMOCK.verify(
        0,
        postRequestedFor(urlEqualTo(COMPLETIONS))
            .withRequestBody(containing(WEBSITE_PROFILE_PROMPT)));
  }

  @Test
  @DisplayName(
      "given a website the AI service cannot read, when updated then the profile failed and no"
          + " further AI call is made")
  void givenUnreadableWebsiteWhenUpdatedThenFailedWithoutFurtherAiCalls() {
    MISTRAL_WIREMOCK.stubFor(
        post(CONVERSATIONS)
            .willReturn(conversationCompletion(WEBSITE_NOTES, "https://www.kvk.nl/acme")));

    patchAsOwner(WEBSITE_BODY);

    getAsOwner().body("websiteProfile.status", equalTo("FAILED"));
    MISTRAL_WIREMOCK.verify(0, postRequestedFor(urlEqualTo(COMPLETIONS)));
  }

  @Test
  @DisplayName(
      "given a ready profile, when the same website is sent again then no AI call is made and the"
          + " profile stays")
  void givenReadyProfileWhenSameWebsiteSentAgainThenNoAiCall() {
    patchAsOwner(WEBSITE_BODY);

    patchAsOwner(WEBSITE_BODY).body("websiteProfile.status", equalTo("READY"));

    MISTRAL_WIREMOCK.verify(1, postRequestedFor(urlEqualTo(CONVERSATIONS)));
  }

  @Test
  @DisplayName(
      "given a failed profile, when the same website is sent again then a new profile is made")
  void givenFailedProfileWhenSameWebsiteSentAgainThenNewProfile() {
    MISTRAL_WIREMOCK.stubFor(
        post(COMPLETIONS)
            .withRequestBody(containing(SCREENING_PROMPT))
            .willReturn(screeningCompletion(true)));
    patchAsOwner(WEBSITE_BODY);
    getAsOwner().body("websiteProfile.status", equalTo("FAILED"));
    stubMistral();

    patchAsOwner(WEBSITE_BODY);

    getAsOwner().body("websiteProfile.status", equalTo("READY"));
  }

  @Test
  @DisplayName("given a profile, when links without a website are sent then the profile is removed")
  void givenProfileWhenLinksWithoutWebsiteSentThenProfileRemoved() {
    patchAsOwner(WEBSITE_BODY);

    patchAsOwner("{\"links\": {\"linkedIn\": \"https://www.linkedin.com/company/acme\"}}")
        .body("links.website", nullValue())
        .body("websiteProfile", nullValue());
  }

  private static ValidatableResponse getAsOwner() {
    return asAcmeOwner().when().get("/employer").then().statusCode(HttpStatus.OK.value());
  }

  private static ValidatableResponse patchAsOwner(String body) {
    return asAcmeOwner()
        .contentType(ContentType.JSON)
        .body(body)
        .when()
        .patch("/employer")
        .then()
        .statusCode(HttpStatus.OK.value());
  }
}
