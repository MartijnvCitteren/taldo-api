package eu.taldo.api.integration.vacancy;

import static eu.taldo.api.integration.IntegrationCommons.JSON_MAPPER;
import static eu.taldo.api.testSupport.KeycloakStub.accessToken;
import static eu.taldo.api.testSupport.SeededAccounts.asAcmeOwner;
import static eu.taldo.api.testSupport.SeededAccounts.asInitechOwner;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.taldo.api.integration.BaseIntegrationTest;
import eu.taldo.api.shared.Constants;
import eu.taldo.api.testSupport.SeededAccounts;
import eu.taldo.api.vacancy.adapter.in.web.contract.ProblemDetails;
import eu.taldo.api.vacancy.adapter.in.web.contract.VacancyResponse;
import eu.taldo.api.vacancy.adapter.in.web.contract.VacancyStatus;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.jdbc.Sql;

/** Moving a vacancy to its next status ({@code POST /vacancy/{id}/transitions}). */
@Sql({SeededAccounts.SEED, "/sql/existing-vacancy.sql"})
class VacancyTransitionIntegrationTest extends BaseIntegrationTest {

  private static final String PROBLEM_JSON = "application/problem+json";
  private static final String TRANSITIONS = "/vacancy/{id}/transitions";

  /** Seeded by {@code sql/existing-vacancy.sql} for Acme, in status {@code DRAFT}. */
  private static final UUID VACANCY_ID = UUID.fromString("0199a000-0000-7000-8000-000000000011");

  private static final String PUBLISH = "{\"action\": \"PUBLISH\"}";
  private static final String FILL = "{\"action\": \"FILL\"}";

  @Test
  @DisplayName("given a draft, when published then 200 and the vacancy stays published")
  void givenDraftWhenPublishedThen200AndVacancyStaysPublished() {
    var response =
        postTransition(asAcmeOwner(), VACANCY_ID, PUBLISH)
            .statusCode(HttpStatus.OK.value())
            .extract()
            .asString();

    var result = JSON_MAPPER.readValue(response, VacancyResponse.class);
    assertEquals(VacancyStatus.PUBLISHED, result.getStatus());
    asAcmeOwner()
        .when()
        .get("/vacancy/{id}", VACANCY_ID)
        .then()
        .body("status", equalTo(VacancyStatus.PUBLISHED.getValue()));
  }

  @Test
  @DisplayName("given a published vacancy, when filled then 200 with status filled")
  void givenPublishedVacancyWhenFilledThen200WithStatusFilled() {
    postTransition(asAcmeOwner(), VACANCY_ID, PUBLISH).statusCode(HttpStatus.OK.value());

    var response =
        postTransition(asAcmeOwner(), VACANCY_ID, FILL)
            .statusCode(HttpStatus.OK.value())
            .extract()
            .asString();

    var result = JSON_MAPPER.readValue(response, VacancyResponse.class);
    assertEquals(VacancyStatus.FILLED, result.getStatus());
  }

  @Test
  @DisplayName("given a draft, when filled then 409 because a draft cannot be filled")
  void givenDraftWhenFilledThen409() {
    var response =
        postTransition(asAcmeOwner(), VACANCY_ID, FILL)
            .statusCode(HttpStatus.CONFLICT.value())
            .contentType(PROBLEM_JSON)
            .extract()
            .asString();

    var problemDetails = JSON_MAPPER.readValue(response, ProblemDetails.class);
    assertEquals(Constants.ILLEGAL_TRANSITION_TITLE, problemDetails.getTitle());
  }

  @Test
  @DisplayName(
      "given a vacancy of another employer, when transitioned then 404, the same as an unknown id")
  void givenVacancyOfAnotherEmployerWhenTransitionedThen404() {
    postTransition(asInitechOwner(), VACANCY_ID, PUBLISH)
        .statusCode(HttpStatus.NOT_FOUND.value())
        .contentType(PROBLEM_JSON);
  }

  @Test
  @DisplayName("given an unknown vacancy id, when transitioned then 404")
  void givenUnknownVacancyIdWhenTransitionedThen404() {
    var unknownId = UUID.fromString("0199a000-0000-7000-8000-0000000000ff");

    postTransition(asAcmeOwner(), unknownId, PUBLISH)
        .statusCode(HttpStatus.NOT_FOUND.value())
        .contentType(PROBLEM_JSON);
  }

  @Test
  @DisplayName("given no access token, when transitioned then 401")
  void givenNoAccessTokenWhenTransitionedThen401() {
    postTransition(given(), VACANCY_ID, PUBLISH)
        .statusCode(HttpStatus.UNAUTHORIZED.value())
        .contentType(PROBLEM_JSON);
  }

  @Test
  @DisplayName("given a user waiting for approval, when transitioned then 403")
  void givenUserWaitingForApprovalWhenTransitionedThen403() {
    var pendingMember = given().auth().oauth2(accessToken(SeededAccounts.PENDING_MEMBER_SUBJECT));

    postTransition(pendingMember, VACANCY_ID, PUBLISH)
        .statusCode(HttpStatus.FORBIDDEN.value())
        .contentType(PROBLEM_JSON);
  }

  @Test
  @DisplayName("given a request without action, when a transition is requested then 400 naming it")
  void givenRequestWithoutActionWhenTransitionRequestedThen400NamingIt() {
    var response =
        postTransition(asAcmeOwner(), VACANCY_ID, "{}")
            .statusCode(HttpStatus.BAD_REQUEST.value())
            .contentType(PROBLEM_JSON)
            .extract()
            .asString();

    var problemDetails = JSON_MAPPER.readValue(response, ProblemDetails.class);
    assertEquals("action", problemDetails.getErrors().getFirst().getField());
  }

  @Test
  @DisplayName("given an unknown action, when a transition is requested then 400")
  void givenUnknownActionWhenTransitionRequestedThen400() {
    postTransition(asAcmeOwner(), VACANCY_ID, "{\"action\": \"ARCHIVE\"}")
        .statusCode(HttpStatus.BAD_REQUEST.value())
        .contentType(PROBLEM_JSON);
  }

  private static ValidatableResponse postTransition(
      RequestSpecification request, UUID vacancyId, String body) {
    return request
        .contentType(ContentType.JSON)
        .body(body)
        .when()
        .post(TRANSITIONS, vacancyId)
        .then();
  }
}
