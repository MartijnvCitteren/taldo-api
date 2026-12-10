package eu.taldo.api.integration.vacancy;

import static eu.taldo.api.integration.IntegrationCommons.JSON_MAPPER;
import static eu.taldo.api.testSupport.SeededAccounts.asAcmeOwner;
import static eu.taldo.api.testSupport.SeededAccounts.asInitechOwner;
import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.taldo.api.integration.BaseIntegrationTest;
import eu.taldo.api.testSupport.SeededAccounts;
import eu.taldo.api.vacancy.adapter.in.web.contract.Language;
import eu.taldo.api.vacancy.adapter.in.web.contract.VacancyCategory;
import eu.taldo.api.vacancy.adapter.in.web.contract.VacancyResponse;
import eu.taldo.api.vacancy.adapter.in.web.contract.VacancyStatus;
import eu.taldo.api.vacancy.adapter.in.web.contract.WorkplaceType;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.jdbc.Sql;

/** Fetching a single vacancy ({@code GET /vacancy/{id}}). */
@Sql({SeededAccounts.SEED, "/sql/existing-vacancy.sql"})
class VacancyGetIntegrationTest extends BaseIntegrationTest {

  /** Seeded by {@code sql/existing-vacancy.sql} for Acme: Sales Manager in Amsterdam, NL. */
  private static final UUID VACANCY_ID = UUID.fromString("0199a000-0000-7000-8000-000000000011");

  private static final String PROBLEM_JSON = "application/problem+json";

  @Test
  @DisplayName("given a vacancy of the user's employer, when fetched then 200 with the vacancy")
  void givenVacancyOfUsersEmployerWhenFetchedThen200WithVacancy() {
    var response =
        asAcmeOwner()
            .when()
            .get("/vacancy/{id}", VACANCY_ID)
            .then()
            .statusCode(HttpStatus.OK.value())
            .extract()
            .asString();

    var result = JSON_MAPPER.readValue(response, VacancyResponse.class);
    assertEquals(VACANCY_ID, result.getId());
    assertEquals("Sales Manager", result.getJobTitle());
    assertEquals(Language.NL, result.getLanguage());
    assertEquals(VacancyCategory.SALES, result.getCategory());
    assertEquals("NL", result.getLocation().getCountry());
    assertEquals("Amsterdam", result.getLocation().getCity());
    assertEquals(WorkplaceType.HYBRID, result.getWorkplaceType());
    assertEquals(0, new BigDecimal("32").compareTo(result.getMinHoursPerWeek()));
    assertEquals(0, new BigDecimal("40").compareTo(result.getMaxHoursPerWeek()));
    assertEquals(VacancyStatus.DRAFT, result.getStatus());
  }

  @Test
  @DisplayName("given an unknown vacancy id, when fetched then 404")
  void givenUnknownVacancyIdWhenFetchedThen404() {
    asAcmeOwner()
        .when()
        .get("/vacancy/{id}", UUID.fromString("0199a000-0000-7000-8000-0000000000ff"))
        .then()
        .statusCode(HttpStatus.NOT_FOUND.value())
        .contentType(PROBLEM_JSON);
  }

  @Test
  @DisplayName(
      "given a vacancy of another employer, when fetched then 404, the same as an unknown id")
  void givenVacancyOfAnotherEmployerWhenFetchedThen404() {
    asInitechOwner()
        .when()
        .get("/vacancy/{id}", VACANCY_ID)
        .then()
        .statusCode(HttpStatus.NOT_FOUND.value())
        .contentType(PROBLEM_JSON);
  }

  @Test
  @DisplayName("given an id that is not a UUID, when fetched then 400")
  void givenIdThatIsNotUuidWhenFetchedThen400() {
    asAcmeOwner()
        .when()
        .get("/vacancy/{id}", "not-a-uuid")
        .then()
        .statusCode(HttpStatus.BAD_REQUEST.value());
  }
}
