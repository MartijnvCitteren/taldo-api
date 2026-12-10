package eu.taldo.api.integration.vacancy;

import static eu.taldo.api.integration.IntegrationCommons.JSON_MAPPER;
import static eu.taldo.api.testSupport.KeycloakStub.accessToken;
import static eu.taldo.api.testSupport.SeededAccounts.asAcmeOwner;
import static eu.taldo.api.testSupport.SeededAccounts.asInitechOwner;
import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import eu.taldo.api.integration.BaseIntegrationTest;
import eu.taldo.api.testSupport.SeededAccounts;
import eu.taldo.api.vacancy.adapter.in.web.contract.ProblemDetails;
import eu.taldo.api.vacancy.adapter.in.web.contract.VacancyListResponse;
import eu.taldo.api.vacancy.adapter.in.web.contract.VacancyResponse;
import io.restassured.specification.RequestSpecification;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.jdbc.Sql;

/**
 * Listing an employer's vacancies ({@code GET /vacancy}), against the 25 vacancies of {@code
 * sql/list-vacancies.sql}. Expected results name vacancies by their number in that file:
 *
 * <ul>
 *   <li>Acme's owner sees vacancies 1-20, numbered in order of creation;
 *   <li>Initech's owner sees vacancies 21-25;
 *   <li>Acme's colleague who waits for approval sees none.
 * </ul>
 */
@Sql({SeededAccounts.SEED, "/sql/list-vacancies.sql"})
class VacancyListIntegrationTest extends BaseIntegrationTest {
  private static final int ACME_VACANCIES = 20;
  private static final int DEFAULT_LIMIT = 15;
  private static final String PROBLEM_JSON = "application/problem+json";

  /** Who may list, and whose vacancies they see. */
  @Nested
  class Access {

    @Test
    @DisplayName("given no access token, when listing then 401")
    void givenNoAccessTokenWhenListingThen401() {
      given()
          .when()
          .get("/vacancy")
          .then()
          .statusCode(HttpStatus.UNAUTHORIZED.value())
          .contentType(PROBLEM_JSON);
    }

    @Test
    @DisplayName("given a user waiting for approval, when listing then 403")
    void givenUserWaitingForApprovalWhenListingThen403() {
      given()
          .auth()
          .oauth2(accessToken(SeededAccounts.PENDING_MEMBER_SUBJECT))
          .when()
          .get("/vacancy")
          .then()
          .statusCode(HttpStatus.FORBIDDEN.value())
          .contentType(PROBLEM_JSON);
    }

    @Test
    @DisplayName(
        "given the owner of another employer, when listing then only that employer's vacancies")
    void givenOwnerOfAnotherEmployerWhenListingThenOnlyThatEmployersVacancies() {
      var result = list(asInitechOwner());

      assertEquals(vacanciesFromTo(21, 25), ids(result));
      assertEquals(5, result.getTotalVacancies());
    }
  }

  /** Pages, the cursor and the counts. */
  @Nested
  class Paging {

    @Test
    @DisplayName(
        "given no parameters, when listing then the first 15 of the employer's vacancies, oldest"
            + " first, with both counts and a next cursor")
    void givenNoParametersWhenListingThenFirstPageOldestFirstWithCountsAndCursor() {
      var result = list(asAcmeOwner());

      assertEquals(vacanciesFromTo(1, DEFAULT_LIMIT), ids(result));
      assertEquals(ACME_VACANCIES, result.getTotalVacancies());
      assertEquals(ACME_VACANCIES, result.getVacanciesMatchingCriteria());
      assertNotNull(result.getNextCursor());
    }

    @Test
    @DisplayName(
        "given the next cursor, when listing then the rest of the vacancies and no further cursor")
    void givenNextCursorWhenListingThenTheRestAndNoFurtherCursor() {
      var firstPage = list(asAcmeOwner());

      var result = list(asAcmeOwner().queryParam("cursor", firstPage.getNextCursor()));

      assertEquals(vacanciesFromTo(DEFAULT_LIMIT + 1, ACME_VACANCIES), ids(result));
      assertNull(result.getNextCursor());
    }

    @Test
    @DisplayName(
        "given a limit that splits two vacancies created at the same moment, when paging then each"
            + " shows up once")
    void givenLimitThatSplitsTiedVacanciesWhenPagingThenEachShowsUpOnce() {
      var firstPage = list(asAcmeOwner().queryParam("limit", 3));

      var result =
          list(
              asAcmeOwner().queryParam("limit", 3).queryParam("cursor", firstPage.getNextCursor()));

      assertEquals(vacanciesFromTo(1, 3), ids(firstPage));
      assertEquals(vacanciesFromTo(4, 6), ids(result));
    }

    @Test
    @DisplayName("given an unreadable cursor, when listing then the first page")
    void givenUnreadableCursorWhenListingThenFirstPage() {
      var result = list(asAcmeOwner().queryParam("cursor", "not-a-cursor"));

      assertEquals(vacanciesFromTo(1, DEFAULT_LIMIT), ids(result));
    }
  }

  /** Each filter, as Acme's owner. */
  @Nested
  class Filtering {

    @Test
    @DisplayName(
        "given part of a job title in another case, when listing then the matching vacancies of the"
            + " employer only")
    void givenPartOfJobTitleWhenListingThenMatchingVacanciesOfEmployerOnly() {
      var result = list(asAcmeOwner().queryParam("jobTitle", "ENGINEER"));

      assertEquals(vacancies(1, 2, 5, 13, 20), ids(result));
      assertEquals(ACME_VACANCIES, result.getTotalVacancies());
      assertEquals(5, result.getVacanciesMatchingCriteria());
    }

    @Test
    @DisplayName("given part of a contact person's name, when listing then the matching vacancies")
    void givenPartOfContactPersonNameWhenListingThenMatchingVacancies() {
      var result = list(asAcmeOwner().queryParam("contactPersonName", "sanne"));

      assertEquals(vacancies(1, 2, 12), ids(result));
    }

    @Test
    @DisplayName(
        "given a job title with a LIKE wildcard, when listing then the wildcard matches itself only")
    void givenJobTitleWithLikeWildcardWhenListingThenWildcardMatchesItselfOnly() {
      var result = list(asAcmeOwner().queryParam("jobTitle", "%"));

      assertEquals(List.of(), ids(result));
    }

    @Test
    @DisplayName("given a status and a category, when listing then vacancies that match both")
    void givenStatusAndCategoryWhenListingThenVacanciesThatMatchBoth() {
      var result =
          list(
              asAcmeOwner()
                  .queryParam("status", "PUBLISHED")
                  .queryParam("category", "ENGINEERING"));

      assertEquals(vacancies(1, 13), ids(result));
    }

    @Test
    @DisplayName("given drafts and archived, when listing then the drafts, as none is archived")
    void givenDraftsAndArchivedWhenListingThenTheDrafts() {
      var result = list(asAcmeOwner().queryParam("status", "DRAFT", "ARCHIVED"));

      assertEquals(vacancies(2, 4, 8, 11, 14, 16, 19), ids(result));
    }

    @Test
    @DisplayName("given only archived, when listing then nothing, as none is archived")
    void givenOnlyArchivedWhenListingThenNothing() {
      var result = list(asAcmeOwner().queryParam("status", "ARCHIVED"));

      assertEquals(List.of(), ids(result));
      assertEquals(0, result.getVacanciesMatchingCriteria());
      assertNull(result.getNextCursor());
    }

    @Test
    @DisplayName(
        "given a creation period, when listing then vacancies created from the first to the end of"
            + " the last day")
    void givenCreationPeriodWhenListingThenVacanciesFromFirstToEndOfLastDay() {
      var result =
          list(
              asAcmeOwner()
                  .queryParam("createdFrom", "2026-02-01")
                  .queryParam("createdTo", "2026-02-28"));

      assertEquals(vacanciesFromTo(7, 12), ids(result));
    }

    @ParameterizedTest
    @ValueSource(strings = {"openDaysMin", "openDaysMax"})
    @DisplayName("given a days-open filter, when listing then nothing, as none is published yet")
    void givenDaysOpenFilterWhenListingThenNothing(String filter) {
      var result = list(asAcmeOwner().queryParam(filter, 0));

      assertEquals(List.of(), ids(result));
    }
  }

  /** Sort field and direction, as Acme's owner. */
  @Nested
  class Ordering {

    @Test
    @DisplayName("given descending order, when listing then newest first")
    void givenDescendingOrderWhenListingThenNewestFirst() {
      var result = list(asAcmeOwner().queryParam("sortDir", "DESC").queryParam("limit", 3));

      assertEquals(vacanciesFromTo(20, 18), ids(result));
    }

    @Test
    @DisplayName(
        "given order by days open, when listing then newest first, as the fewest days open come first")
    void givenOrderByDaysOpenWhenListingThenNewestFirst() {
      var result = list(asAcmeOwner().queryParam("sortBy", "openDays").queryParam("limit", 3));

      assertEquals(vacanciesFromTo(20, 18), ids(result));
    }

    @Test
    @DisplayName("given order by job title, when listing then A to Z ignoring case")
    void givenOrderByJobTitleWhenListingThenAToZIgnoringCase() {
      var result =
          list(asAcmeOwner().queryParam("sortBy", "jobTitle").queryParam("limit", ACME_VACANCIES));

      assertEquals(
          List.of(
              "Account Manager",
              "Backend Engineer",
              "Chef",
              "Customer Support Agent",
              "data engineer",
              "Financial Controller",
              "Frontend Engineer",
              "HR Advisor",
              "Legal Counsel",
              "Marketing Lead",
              "Nurse",
              "Operations Manager",
              "Product Designer",
              "Research Scientist",
              "Sales Manager",
              "Site Engineer",
              "Store Manager",
              "Teacher",
              "Test Engineer",
              "Warehouse Operator"),
          result.getItems().stream().map(VacancyResponse::getJobTitle).toList());
    }
  }

  /** Query parameters the contract does not allow. */
  @Nested
  class InvalidParameters {

    @ParameterizedTest
    @ValueSource(
        strings = {
          "limit=0",
          "limit=101",
          "sortBy=status",
          "sortDir=asc",
          "status=OPEN",
          "createdFrom=01-02-2026",
          "openDaysMin=-1"
        })
    @DisplayName("given a parameter the contract does not allow, when listing then 400")
    void givenParameterContractDoesNotAllowWhenListingThen400(String parameter) {
      var response =
          asAcmeOwner()
              .when()
              .get("/vacancy?" + parameter)
              .then()
              .statusCode(HttpStatus.BAD_REQUEST.value())
              .contentType(PROBLEM_JSON)
              .extract()
              .asString();

      assertEquals(
          HttpStatus.BAD_REQUEST.value(),
          JSON_MAPPER.readValue(response, ProblemDetails.class).getStatus());
    }
  }

  private static VacancyListResponse list(RequestSpecification request) {
    var response =
        request
            .when()
            .get("/vacancy")
            .then()
            .statusCode(HttpStatus.OK.value())
            .extract()
            .asString();
    return JSON_MAPPER.readValue(response, VacancyListResponse.class);
  }

  private static List<UUID> ids(VacancyListResponse response) {
    return response.getItems().stream().map(VacancyResponse::getId).toList();
  }

  /** The ids of the seeded vacancies with these numbers, in this order. */
  private static List<UUID> vacancies(int... numbers) {
    return IntStream.of(numbers).mapToObj(VacancyListIntegrationTest::seededId).toList();
  }

  /** The ids of the seeded vacancies from {@code first} to {@code last}, counting up or down. */
  private static List<UUID> vacanciesFromTo(int first, int last) {
    var step = first <= last ? 1 : -1;
    return IntStream.iterate(first, number -> number != last + step, number -> number + step)
        .mapToObj(VacancyListIntegrationTest::seededId)
        .toList();
  }

  /** Vacancy 7 has the id ending in {@code 000000000007}. */
  private static UUID seededId(int number) {
    return UUID.fromString("0199a100-0000-7000-8000-%012d".formatted(number));
  }
}
