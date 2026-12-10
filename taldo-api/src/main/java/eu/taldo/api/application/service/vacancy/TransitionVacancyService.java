package eu.taldo.api.application.service.vacancy;

import eu.taldo.api.application.port.in.vacancy.TransitionVacancyUseCase;
import eu.taldo.api.application.port.out.vacancy.VacancyRepository;
import eu.taldo.api.domain.vacancy.Vacancy;
import eu.taldo.api.domain.vacancy.exception.VacancyNotFoundException;
import eu.taldo.api.domain.vacancy.valueobject.VacancyTransition;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Applies a status transition to a vacancy, only through its own employer. */
@Service
@Log4j2
@RequiredArgsConstructor
public class TransitionVacancyService implements TransitionVacancyUseCase {
  private final VacancyRepository vacancyRepository;

  @Override
  @Transactional
  public Vacancy transitionVacancy(UUID employerId, UUID vacancyId, VacancyTransition transition) {
    var vacancy =
        vacancyRepository
            .findByIdAndEmployerId(vacancyId, employerId)
            .orElseThrow(() -> new VacancyNotFoundException(vacancyId));

    vacancy.apply(transition);

    vacancyRepository.save(vacancy);
    log.info("Vacancy {} is now {}", vacancy.getId(), vacancy.getStatus());
    return vacancy;
  }
}
