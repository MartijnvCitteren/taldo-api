package eu.taldo.api.application.service.vacancy.generation;

import eu.taldo.api.application.port.in.vacancy.generation.StartVacancyDescriptionGenerationUseCase;
import eu.taldo.api.application.port.in.vacancy.generation.command.StartVacancyDescriptionGenerationCommand;
import eu.taldo.api.application.port.out.vacancy.VacancyRepository;
import eu.taldo.api.application.port.out.vacancy.generation.VacancyDescriptionGenerationRepository;
import eu.taldo.api.domain.vacancy.Vacancy;
import eu.taldo.api.domain.vacancy.exception.VacancyNotFoundException;
import eu.taldo.api.domain.vacancy.generation.VacancyDescriptionGeneration;
import eu.taldo.api.domain.vacancy.generation.VacancyDescriptionGenerationStarted;
import eu.taldo.api.domain.vacancy.generation.valueobject.GenerationInput;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Starts a description generation: snapshots the vacancy's job title and language together with the
 * user's answers, saves the generation as {@code PENDING} and publishes {@link
 * VacancyDescriptionGenerationStarted}. The draft itself is produced by {@code
 * VacancyDescriptionGenerationStartedListener} after this transaction commits, so the {@code
 * PENDING} row is visible to a poll before any work on it starts.
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class StartVacancyDescriptionGenerationService
    implements StartVacancyDescriptionGenerationUseCase {
  private final VacancyRepository vacancyRepository;
  private final VacancyDescriptionGenerationRepository generationRepository;
  private final ApplicationEventPublisher eventPublisher;
  private final Clock clock;

  @Override
  @Transactional
  public VacancyDescriptionGeneration start(StartVacancyDescriptionGenerationCommand command) {
    var vacancy = getVacancy(command.vacancyId(), command.employerId());
    var pendingGeneration =
        VacancyDescriptionGeneration.newPending(
            vacancy.getId(), toGenerationInput(vacancy, command), LocalDateTime.now(clock));

    generationRepository.save(pendingGeneration);
    eventPublisher.publishEvent(new VacancyDescriptionGenerationStarted(pendingGeneration.getId()));
    log.info("Description generation is started: {}", pendingGeneration);

    return pendingGeneration;
  }

  private Vacancy getVacancy(UUID vacancyId, UUID employerId) {
    return vacancyRepository
        .findByIdAndEmployerId(vacancyId, employerId)
        .orElseThrow(() -> new VacancyNotFoundException(vacancyId));
  }

  private static GenerationInput toGenerationInput(
      Vacancy vacancy, StartVacancyDescriptionGenerationCommand command) {
    return new GenerationInput(
        vacancy.getJobTitle(),
        vacancy.getLanguage(),
        command.mostImportantTasks(),
        command.team(),
        command.whyNiceJob());
  }
}
