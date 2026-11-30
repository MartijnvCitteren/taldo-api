package eu.taldo.api.application.port.in.vacancy;

import eu.taldo.api.domain.vacancy.Vacancy;
import eu.taldo.api.domain.vacancy.exception.IllegalVacancyTransitionException;
import eu.taldo.api.domain.vacancy.exception.VacancyNotFoundException;
import eu.taldo.api.domain.vacancy.valueobject.VacancyTransition;
import java.util.UUID;

public interface TransitionVacancyUseCase {

  /**
   * Moves a vacancy of the company to its next status.
   *
   * @throws VacancyNotFoundException if the vacancy does not exist or belongs to another company
   * @throws IllegalVacancyTransitionException if the transition is not legal from its status
   */
  Vacancy transitionVacancy(UUID companyId, UUID vacancyId, VacancyTransition transition);
}
