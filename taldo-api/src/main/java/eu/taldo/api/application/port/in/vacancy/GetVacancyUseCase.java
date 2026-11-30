package eu.taldo.api.application.port.in.vacancy;

import eu.taldo.api.domain.vacancy.Vacancy;
import eu.taldo.api.domain.vacancy.exception.VacancyNotFoundException;
import java.util.UUID;

public interface GetVacancyUseCase {

  /**
   * Returns a vacancy of the company.
   *
   * @throws VacancyNotFoundException if the vacancy does not exist or belongs to another company;
   *     both look the same, so the existence of another company's vacancy is never revealed
   */
  Vacancy getVacancy(UUID companyId, UUID vacancyId);
}
