package eu.taldo.api.adapter.out.persistence.vacancy;

import eu.taldo.api.application.port.in.vacancy.command.ListVacanciesCommand;
import eu.taldo.api.application.port.in.vacancy.query.SortDirectionEnum;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.domain.Sort.Order;
import org.springframework.data.jpa.domain.Specification;

/**
 * Turns a {@link ListVacanciesCommand} into the filter and order of the listing query. A filter
 * that is {@code null} is left out; the company filter is always there, so a company never sees
 * another company's vacancies.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class VacancyListQuery {
  private static final char LIKE_ESCAPE = '\\';

  static Specification<VacancyJpaEntity> ofCompany(UUID companyId) {
    return (vacancy, query, builder) -> builder.equal(vacancy.get("company").get("id"), companyId);
  }

  static Specification<VacancyJpaEntity> matchingFilters(ListVacanciesCommand command) {
    return ofCompany(command.companyId()).and(filters(command));
  }

  private static Specification<VacancyJpaEntity> filters(ListVacanciesCommand command) {
    return (vacancy, query, builder) -> {
      List<Predicate> predicates = new ArrayList<>();
      addIfGiven(
          predicates,
          command.jobTitle(),
          jobTitle -> containsIgnoringCase(builder, vacancy.get("jobTitle"), jobTitle));
      addIfGiven(
          predicates,
          command.contactPersonName(),
          name -> containsIgnoringCase(builder, vacancy.get("contactPersonName"), name));
      addIfGiven(
          predicates, command.status(), status -> isIn(builder, vacancy.get("status"), status));
      addIfGiven(
          predicates,
          command.category(),
          category -> isIn(builder, vacancy.get("category"), category));
      addIfGiven(
          predicates,
          command.createdFrom(),
          from -> builder.greaterThanOrEqualTo(vacancy.get("createdAt"), from.atStartOfDay()));
      // createdTo includes that whole day.
      addIfGiven(
          predicates,
          command.createdTo(),
          to -> builder.lessThan(vacancy.get("createdAt"), to.plusDays(1).atStartOfDay()));
      if (command.openDaysMin() != null || command.openDaysMax() != null) {
        // shortcut: no vacancy has a publication date until publishing is built, so none has been
        // open for any number of days; filter on publishedAt once it exists.
        predicates.add(builder.disjunction());
      }
      return builder.and(predicates.toArray(Predicate[]::new));
    };
  }

  /** The requested order, then the id, so rows that tie never move between pages. */
  static Sort order(ListVacanciesCommand command) {
    var direction =
        command.sortDir() == SortDirectionEnum.ASCENDING ? Direction.ASC : Direction.DESC;
    var order =
        switch (command.sortBy()) {
          case JOB_TITLE -> new Order(direction, "jobTitle").ignoreCase();
          case CREATION_DATE -> new Order(direction, "createdAt");
          // shortcut: no publication date yet, so order by creation instead; fewest days open is
          // newest first, hence the reversed direction. Order on publishedAt once it exists.
          case DAYS_OPEN ->
              new Order(direction.isAscending() ? Direction.DESC : Direction.ASC, "createdAt");
        };
    return Sort.by(order, new Order(direction, "id"));
  }

  private static <T> void addIfGiven(
      List<Predicate> predicates, @Nullable T value, Function<T, Predicate> toPredicate) {
    if (value != null) {
      predicates.add(toPredicate.apply(value));
    }
  }

  private static Predicate containsIgnoringCase(
      CriteriaBuilder builder, Expression<String> field, String text) {
    var escaped =
        text.toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    return builder.like(builder.lower(field), "%" + escaped + "%", LIKE_ESCAPE);
  }

  /** An empty list matches nothing, e.g. when the only requested status does not exist yet. */
  private static Predicate isIn(
      CriteriaBuilder builder, Expression<?> field, Collection<?> values) {
    return values.isEmpty() ? builder.disjunction() : field.in(values);
  }
}
