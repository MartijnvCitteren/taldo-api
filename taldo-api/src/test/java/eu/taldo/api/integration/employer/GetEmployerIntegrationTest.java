package eu.taldo.api.integration.employer;

import static eu.taldo.api.testSupport.KeycloakStub.accessToken;
import static eu.taldo.api.testSupport.SeededAccounts.asAcmeOwner;
import static eu.taldo.api.testSupport.SeededAccounts.asInitechOwner;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;

import eu.taldo.api.integration.BaseIntegrationTest;
import eu.taldo.api.testSupport.SeededAccounts;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.jdbc.Sql;

/**
 * The logged-in user's employer ({@code GET /employer}), only through the API. The expected values
 * are those of the seed ({@code identity-acme.sql}).
 */
@Sql(SeededAccounts.SEED)
class GetEmployerIntegrationTest extends BaseIntegrationTest {

  @Test
  @DisplayName(
      "given an active owner, when getting the employer then 200 with their employer, and the"
          + " fields not filled in yet are present as null")
  void givenActiveOwnerWhenGettingTheEmployerThen200WithTheirEmployer() {
    asAcmeOwner()
        .when()
        .get("/employer")
        .then()
        .statusCode(HttpStatus.OK.value())
        .body("name", equalTo("Acme"))
        .body("emailDomain", equalTo("acme.nl"))
        .body("createdAt", equalTo("2026-01-01T09:00:00Z"))
        .body("lastModifiedAt", equalTo("2026-01-01T09:00:00Z"))
        .body("$", hasKey("description"))
        .body("description", nullValue())
        .body("$", hasKey("address"))
        .body("address", nullValue())
        .body("$", hasKey("registration"))
        .body("registration", nullValue())
        .body("$", hasKey("links"))
        .body("links", nullValue());
  }

  @Test
  @DisplayName(
      "given the owner of another employer, when getting the employer then 200 with their own"
          + " employer")
  void givenOwnerOfAnotherEmployerWhenGettingTheEmployerThen200WithTheirOwnEmployer() {
    asInitechOwner()
        .when()
        .get("/employer")
        .then()
        .statusCode(HttpStatus.OK.value())
        .body("name", equalTo("Initech"))
        .body("emailDomain", equalTo("initech.nl"));
  }

  @Test
  @DisplayName(
      "given the response, when getting the employer then the internal ids are not part of it")
  void givenTheResponseWhenGettingTheEmployerThenInternalIdsAreNotPartOfIt() {
    asAcmeOwner()
        .when()
        .get("/employer")
        .then()
        .statusCode(HttpStatus.OK.value())
        .body("$", not(hasKey("id")))
        .body("$", not(hasKey("lastModifiedBy")));
  }

  @Test
  @DisplayName("given a member pending approval, when getting the employer then 403")
  void givenMemberPendingApprovalWhenGettingTheEmployerThen403() {
    given()
        .auth()
        .oauth2(accessToken(SeededAccounts.PENDING_MEMBER_SUBJECT))
        .when()
        .get("/employer")
        .then()
        .statusCode(HttpStatus.FORBIDDEN.value());
  }

  @Test
  @DisplayName("given no access token, when getting the employer then 401")
  void givenNoAccessTokenWhenGettingTheEmployerThen401() {
    given().when().get("/employer").then().statusCode(HttpStatus.UNAUTHORIZED.value());
  }
}
