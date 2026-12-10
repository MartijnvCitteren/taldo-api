package eu.taldo.api.application.port.in.vacancy.query;

import eu.taldo.api.domain.vacancy.Vacancy;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * One page of a vacancy listing.
 *
 * @param vacancies the vacancies on this page, in the requested order
 * @param totalVacancies every vacancy of the employer, filters ignored
 * @param vacanciesMatchingCriteria the vacancies that match the filters, on all pages together
 * @param nextOffset where the next page starts, or {@code null} when this is the last page
 */
public record VacancyPage(
    List<Vacancy> vacancies,
    long totalVacancies,
    long vacanciesMatchingCriteria,
    @Nullable Long nextOffset) {

  public VacancyPage {
    vacancies = List.copyOf(vacancies);
  }
}
