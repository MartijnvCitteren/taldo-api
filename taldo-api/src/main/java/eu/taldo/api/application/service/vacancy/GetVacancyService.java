package eu.taldo.api.application.service.vacancy;

import eu.taldo.api.application.port.in.vacancy.GetVacancyUseCase;
import eu.taldo.api.application.port.out.vacancy.VacancyRepository;
import eu.taldo.api.domain.vacancy.Vacancy;
import eu.taldo.api.domain.vacancy.exception.VacancyNotFoundException;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Fetches one vacancy, only through its own employer. */
@Service
@RequiredArgsConstructor
public class GetVacancyService implements GetVacancyUseCase {
  private final VacancyRepository vacancyRepository;

  @Override
  @Transactional(readOnly = true)
  public Vacancy getVacancy(UUID employerId, UUID vacancyId) {
    return vacancyRepository
        .findByIdAndEmployerId(vacancyId, employerId)
        .orElseThrow(() -> new VacancyNotFoundException(vacancyId));
  }
}
