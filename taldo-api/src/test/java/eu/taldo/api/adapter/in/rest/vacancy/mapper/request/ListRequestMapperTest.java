package eu.taldo.api.adapter.in.rest.vacancy.mapper.request;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.taldo.api.adapter.in.rest.vacancy.exception.InvalidVacancyListRequestException;
import eu.taldo.api.adapter.in.rest.vacancy.mapper.OffsetCursor;
import eu.taldo.api.application.port.in.identity.ActingUser;
import eu.taldo.api.application.port.in.vacancy.query.SortByEnum;
import eu.taldo.api.application.port.in.vacancy.query.SortDirectionEnum;
import eu.taldo.api.vacancy.adapter.in.web.contract.VacancyCategory;
import eu.taldo.api.vacancy.adapter.in.web.contract.VacancyStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ListRequestMapperTest {
  private static final ActingUser ACTING_USER =
      new ActingUser(UUID.randomUUID(), UUID.randomUUID());

  private final ListRequestMapper mapper =
      new ListRequestMapperImpl(new VacancyCategoryMapperImpl());

  @Test
  @DisplayName("given every filter, when toCommand then maps every field")
  void givenEveryFilterWhenToCommandThenMapsEveryField() {
    var createdFrom = LocalDate.of(2026, 1, 1);
    var createdTo = LocalDate.of(2026, 6, 30);
    var jobTitle = "Backend Engineer";
    var contactPersonName = "Sanne de Vries";
    var offset = 30L;
    var limit = 50;

    var result =
        mapper.toCommand(
            ACTING_USER,
            jobTitle,
            List.of(VacancyStatus.DRAFT, VacancyStatus.PUBLISHED),
            List.of(VacancyCategory.ENGINEERING),
            createdFrom,
            createdTo,
            5,
            30,
            contactPersonName,
            "jobTitle",
            "ASC",
            OffsetCursor.toCursor(offset),
            limit);

    assertEquals(ACTING_USER.employerId(), result.employerId());
    assertEquals(ACTING_USER.userId(), result.userId());
    assertEquals(jobTitle, result.jobTitle());
    assertEquals(
        List.of(
            eu.taldo.api.domain.vacancy.valueobject.VacancyStatus.DRAFT,
            eu.taldo.api.domain.vacancy.valueobject.VacancyStatus.PUBLISHED),
        result.status());
    assertEquals(
        List.of(eu.taldo.api.domain.vacancy.valueobject.VacancyCategory.ENGINEERING),
        result.category());
    assertEquals(createdFrom, result.createdFrom());
    assertEquals(createdTo, result.createdTo());
    assertEquals(5, result.openDaysMin());
    assertEquals(30, result.openDaysMax());
    assertEquals(contactPersonName, result.contactPersonName());
    assertEquals(SortByEnum.JOB_TITLE, result.sortBy());
    assertEquals(SortDirectionEnum.ASCENDING, result.sortDir());
    assertEquals(offset, result.offset());
    assertEquals(limit, result.limit());
  }

  @Test
  @DisplayName("given no filters and no cursor, when toCommand then filters and offset stay null")
  void givenNoFiltersAndNoCursorWhenToCommandThenFiltersAndOffsetStayNull() {
    var result =
        mapper.toCommand(
            ACTING_USER,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            "createdAt",
            "DESC",
            null,
            20);

    assertNull(result.jobTitle());
    assertNull(result.status());
    assertNull(result.category());
    assertNull(result.createdFrom());
    assertNull(result.createdTo());
    assertNull(result.openDaysMin());
    assertNull(result.openDaysMax());
    assertNull(result.contactPersonName());
    assertNull(result.offset());
  }

  @Test
  @DisplayName("given drafts and archived, when toCommand then only drafts, as none is archived")
  void givenDraftsAndArchivedWhenToCommandThenOnlyDrafts() {
    var result =
        mapper.toCommand(
            ACTING_USER,
            null,
            List.of(VacancyStatus.DRAFT, VacancyStatus.ARCHIVED),
            null,
            null,
            null,
            null,
            null,
            null,
            "createdAt",
            "ASC",
            null,
            15);

    assertEquals(
        List.of(eu.taldo.api.domain.vacancy.valueobject.VacancyStatus.DRAFT), result.status());
  }

  @ParameterizedTest
  @CsvSource({"createdAt, CREATION_DATE", "jobTitle, JOB_TITLE", "openDays, DAYS_OPEN"})
  @DisplayName("given a contract sort field, when toSortBy then maps to the sort field")
  void givenContractSortFieldWhenToSortByThenMapsToSortField(String sortBy, SortByEnum expected) {
    var result = mapper.toSortBy(sortBy);

    assertEquals(expected, result);
  }

  @ParameterizedTest
  @CsvSource({"ASC, ASCENDING", "DESC, DESCENDING"})
  @DisplayName("given a contract sort direction, when toSortDirection then maps to the direction")
  void givenContractSortDirectionWhenToSortDirectionThenMapsToDirection(
      String sortDir, SortDirectionEnum expected) {
    var result = mapper.toSortDirection(sortDir);

    assertEquals(expected, result);
  }

  @ParameterizedTest
  @ValueSource(strings = {"status", "CREATED_AT", ""})
  @DisplayName("given an unknown sort field, when toSortBy then throws")
  void givenUnknownSortFieldWhenToSortByThenThrows(String sortBy) {
    assertThrows(InvalidVacancyListRequestException.class, () -> mapper.toSortBy(sortBy));
  }

  @ParameterizedTest
  @ValueSource(strings = {"asc", "DESCENDING", ""})
  @DisplayName("given an unknown sort direction, when toSortDirection then throws")
  void givenUnknownSortDirectionWhenToSortDirectionThenThrows(String sortDir) {
    assertThrows(InvalidVacancyListRequestException.class, () -> mapper.toSortDirection(sortDir));
  }

  @Test
  @DisplayName("given the archived status, when toDomainStatus then throws")
  void givenArchivedStatusWhenToDomainStatusThenThrows() {
    assertThrows(
        InvalidVacancyListRequestException.class,
        () -> mapper.toDomainStatus(VacancyStatus.ARCHIVED));
  }
}
