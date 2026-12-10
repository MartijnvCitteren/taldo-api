package eu.taldo.api.application.port.in.vacancy;

import eu.taldo.api.domain.vacancy.Vacancy;
import eu.taldo.api.domain.vacancy.exception.VacancyNotFoundException;
import java.util.UUID;

public interface GetVacancyUseCase {

  /**
   * Returns a vacancy of the employer.
   *
   * @throws VacancyNotFoundException if the vacancy does not exist or belongs to another employer;
   *     both look the same, so the existence of another employer's vacancy is never revealed
   */
  Vacancy getVacancy(UUID employerId, UUID vacancyId);
}
