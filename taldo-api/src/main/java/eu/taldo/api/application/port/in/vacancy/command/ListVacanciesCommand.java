package eu.taldo.api.application.port.in.vacancy.command;

import eu.taldo.api.application.port.in.vacancy.query.SortByEnum;
import eu.taldo.api.application.port.in.vacancy.query.SortDirectionEnum;
import eu.taldo.api.domain.vacancy.valueobject.VacancyCategory;
import eu.taldo.api.domain.vacancy.valueobject.VacancyStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.Builder;
import org.jspecify.annotations.Nullable;

/**
 * The filters, order and page of a vacancy listing. {@code offset} is where the page starts, as the
 * previous page reported it; {@code null} is the first page.
 */
@Builder
public record ListVacanciesCommand(
    UUID employerId,
    UUID userId,
    @Nullable String jobTitle,
    @Nullable List<VacancyStatus> status,
    @Nullable List<VacancyCategory> category,
    @Nullable LocalDate createdFrom,
    @Nullable LocalDate createdTo,
    @Nullable Integer openDaysMin,
    @Nullable Integer openDaysMax,
    @Nullable String contactPersonName,
    SortByEnum sortBy,
    SortDirectionEnum sortDir,
    @Nullable Long offset,
    int limit) {

  /** An absent filter stays {@code null}; a given one is copied so the command cannot change. */
  public ListVacanciesCommand {
    status = status == null ? null : List.copyOf(status);
    category = category == null ? null : List.copyOf(category);
  }
}
