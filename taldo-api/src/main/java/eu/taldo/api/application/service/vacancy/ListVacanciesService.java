package eu.taldo.api.application.service.vacancy;

import eu.taldo.api.application.port.in.vacancy.ListVacanciesUseCase;
import eu.taldo.api.application.port.in.vacancy.command.ListVacanciesCommand;
import eu.taldo.api.application.port.in.vacancy.query.VacancyPage;
import eu.taldo.api.application.port.out.vacancy.VacancyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lists an employer's vacancies. Read-only, so Hibernate skips dirty checking on what it loads. */
@Service
@RequiredArgsConstructor
public class ListVacanciesService implements ListVacanciesUseCase {
  private final VacancyRepository vacancyRepository;

  @Override
  @Transactional(readOnly = true)
  public VacancyPage listVacancies(ListVacanciesCommand command) {
    return vacancyRepository.findPage(command);
  }
}
