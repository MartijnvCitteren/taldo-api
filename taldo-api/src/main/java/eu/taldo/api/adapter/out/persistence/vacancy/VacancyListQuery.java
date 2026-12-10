package eu.taldo.api.adapter.out.persistence.vacancy;

import eu.taldo.api.application.port.in.vacancy.command.ListVacanciesCommand;
import eu.taldo.api.application.port.in.vacancy.query.SortDirectionEnum;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.domain.Sort.Order;
import org.springframework.data.jpa.domain.Specification;

/**
 * The filter and order of the vacancy listing, built from a {@link ListVacanciesCommand}.
 *
 * <p>Every filter is optional, so the query is assembled from one small {@link Specification} per
 * filter: a filter the request left out is {@link Specification#unrestricted()}. The employer
 * filter is always there, so an employer never sees another employer's vacancies.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class VacancyListQuery {
  private static final String CREATED_AT = "createdAt";
  private static final char LIKE_ESCAPE = '\\';

  static Specification<VacancyJpaEntity> matchingFilters(ListVacanciesCommand command) {
    return Specification.allOf(
        List.of(
            ofEmployer(command.employerId()),
            containsIgnoringCase("jobTitle", command.jobTitle()),
            containsIgnoringCase("contactPersonName", command.contactPersonName()),
            isAnyOf("status", command.status()),
            isAnyOf("category", command.category()),
            createdOnOrAfter(command.createdFrom()),
            createdOnOrBefore(command.createdTo()),
            openForDays(command.openDaysMin(), command.openDaysMax())));
  }

  static Specification<VacancyJpaEntity> ofEmployer(UUID employerId) {
    return (vacancy, query, builder) ->
        builder.equal(vacancy.get("employer").get("id"), employerId);
  }

  /** The requested order, then the id, so rows that tie never move between pages. */
  static Sort order(ListVacanciesCommand command) {
    var direction =
        command.sortDir() == SortDirectionEnum.ASCENDING ? Direction.ASC : Direction.DESC;
    var order =
        switch (command.sortBy()) {
          case JOB_TITLE -> new Order(direction, "jobTitle").ignoreCase();
          case CREATION_DATE -> new Order(direction, CREATED_AT);
          // shortcut: no publication date yet, so order by creation instead; fewest days open is
          // newest first, hence the reversed direction. Order on publishedAt once it exists.
          case DAYS_OPEN ->
              new Order(direction.isAscending() ? Direction.DESC : Direction.ASC, CREATED_AT);
        };
    return Sort.by(order, new Order(direction, "id"));
  }

  /** Part of the text, ignoring case; {@code %} and {@code _} in it are taken literally. */
  private static Specification<VacancyJpaEntity> containsIgnoringCase(
      String field, @Nullable String text) {
    if (text == null) {
      return Specification.unrestricted();
    }
    var pattern = "%" + escapeLikeWildcards(text.toLowerCase(Locale.ROOT)) + "%";
    return (vacancy, query, builder) ->
        builder.like(builder.lower(vacancy.get(field)), pattern, LIKE_ESCAPE);
  }

  /** An empty list matches nothing, e.g. when the only requested status does not exist yet. */
  private static Specification<VacancyJpaEntity> isAnyOf(
      String field, @Nullable Collection<?> values) {
    if (values == null) {
      return Specification.unrestricted();
    }
    return (vacancy, query, builder) ->
        values.isEmpty() ? builder.disjunction() : vacancy.get(field).in(values);
  }

  private static Specification<VacancyJpaEntity> createdOnOrAfter(@Nullable LocalDate date) {
    if (date == null) {
      return Specification.unrestricted();
    }
    return (vacancy, query, builder) ->
        builder.greaterThanOrEqualTo(vacancy.get(CREATED_AT), date.atStartOfDay());
  }

  /** Includes that whole day: everything before the start of the next one. */
  private static Specification<VacancyJpaEntity> createdOnOrBefore(@Nullable LocalDate date) {
    if (date == null) {
      return Specification.unrestricted();
    }
    return (vacancy, query, builder) ->
        builder.lessThan(vacancy.get(CREATED_AT), date.plusDays(1).atStartOfDay());
  }

  private static Specification<VacancyJpaEntity> openForDays(
      @Nullable Integer minDays, @Nullable Integer maxDays) {
    if (minDays == null && maxDays == null) {
      return Specification.unrestricted();
    }
    // shortcut: no vacancy has a publication date until publishing is built, so none has been
    // open for any number of days; filter on publishedAt once it exists.
    return (vacancy, query, builder) -> builder.disjunction();
  }

  private static String escapeLikeWildcards(String text) {
    return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }
}
