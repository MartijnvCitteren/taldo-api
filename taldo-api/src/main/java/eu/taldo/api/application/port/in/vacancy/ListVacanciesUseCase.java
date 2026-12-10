package eu.taldo.api.application.port.in.vacancy;

import eu.taldo.api.application.port.in.vacancy.command.ListVacanciesCommand;
import eu.taldo.api.application.port.in.vacancy.query.VacancyPage;

/**
 * Lists vacancies for the internal owner dashboard.
 *
 * <p>The listing covers every status, {@code DRAFT} included, so it is only for authenticated users
 * and never for anonymous candidates: it is not the public job board.
 */
public interface ListVacanciesUseCase {

  /**
   * Returns one page of the employer's vacancies that match every filter set in the command, in the
   * requested order.
   *
   * <p>A filter that is {@code null} is not applied. Days open are derived from the publication
   * date at query time; they are not stored.
   *
   * @param command the filters, the sort field and direction, and the page; the adapter has already
   *     validated them
   * @return the page, with an empty list of vacancies when none match
   */
  VacancyPage listVacancies(ListVacanciesCommand command);
}
