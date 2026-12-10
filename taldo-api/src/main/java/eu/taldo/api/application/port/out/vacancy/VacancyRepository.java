package eu.taldo.api.application.port.out.vacancy;

import eu.taldo.api.application.exception.VacancyModifiedConcurrentlyException;
import eu.taldo.api.application.port.in.vacancy.command.ListVacanciesCommand;
import eu.taldo.api.application.port.in.vacancy.query.VacancyPage;
import eu.taldo.api.domain.vacancy.Vacancy;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public interface VacancyRepository {
  /**
   * Saves a new vacancy, or the changes to a loaded one.
   *
   * @throws VacancyModifiedConcurrentlyException when the vacancy was changed after it was loaded
   */
  void save(Vacancy vacancy);

  /**
   * Finds a vacancy of an employer. A vacancy of another employer is not found, the same as one
   * that does not exist, so its existence is never revealed (ADR 0006, revision 2026-11-21, point
   * 4). There is deliberately no finder by id alone.
   */
  Optional<Vacancy> findByIdAndEmployerId(UUID id, UUID employerId);

  /** Whether a vacancy exists for the employer; cheaper than loading it for a frequent check. */
  boolean existsByIdAndEmployerId(UUID id, UUID employerId);

  /**
   * Finds one page of the command's employer's vacancies that match its filters, in its order. Like
   * {@link #findByIdAndEmployerId}, it never reaches another employer's vacancies.
   */
  VacancyPage findPage(ListVacanciesCommand command);
}
