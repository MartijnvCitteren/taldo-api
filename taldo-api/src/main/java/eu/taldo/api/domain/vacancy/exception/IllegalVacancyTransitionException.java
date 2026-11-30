package eu.taldo.api.domain.vacancy.exception;

import eu.taldo.api.domain.vacancy.valueobject.VacancyStatus;
import eu.taldo.api.domain.vacancy.valueobject.VacancyTransition;
import eu.taldo.api.shared.exception.BaseException;
import java.util.UUID;

/**
 * Thrown when a transition is not legal from the vacancy's current status; mapped to 409 Problem
 * Details by {@code VacancyExceptionHandler}.
 */
public class IllegalVacancyTransitionException extends BaseException {

  public IllegalVacancyTransitionException(
      UUID id, VacancyStatus status, VacancyTransition transition) {
    super("Vacancy " + id + " cannot " + transition + " from " + status);
  }
}
