package eu.taldo.api.adapter.out.persistence.vacancy;

import eu.taldo.api.adapter.out.persistence.employer.EmployerJpaRepository;
import eu.taldo.api.adapter.out.persistence.vacancy.mapper.VacancyDescriptionJpaMapper;
import eu.taldo.api.adapter.out.persistence.vacancy.mapper.VacancyJpaMapper;
import eu.taldo.api.application.exception.VacancyModifiedConcurrentlyException;
import eu.taldo.api.application.port.in.vacancy.command.ListVacanciesCommand;
import eu.taldo.api.application.port.in.vacancy.query.VacancyPage;
import eu.taldo.api.application.port.out.vacancy.VacancyRepository;
import eu.taldo.api.domain.vacancy.Vacancy;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.OffsetScrollPosition;
import org.springframework.data.domain.ScrollPosition;
import org.springframework.data.domain.Window;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

/**
 * Persistence adapter for {@code VacancyRepository}. Orchestrates saves and reads via the cascaded
 * {@code @OneToOne} relation between {@code VacancyJpaEntity} and {@code
 * VacancyDescriptionJpaEntity}, wiring the relation before persisting. Note: {@code orphanRemoval}
 * does not fire when merging a freshly-built transient parent graph, so explicit {@code deleteById}
 * is required to clear a description row (see ADR 0005 addendum). The employer is set as a
 * reference (no query), so the foreign key is written without loading the employer.
 */
@Component
@RequiredArgsConstructor
@Log4j2
public class VacancyRepositoryAdapter implements VacancyRepository {
  private final VacancyJpaMapper jpaMapper;
  private final VacancyDescriptionJpaMapper descriptionJpaMapper;
  private final VacancyJpaRepository jpaRepository;
  private final VacancyDescriptionJpaRepository descriptionJpaRepository;
  private final EmployerJpaRepository employerJpaRepository;

  /**
   * Save a vacancy and its description (if present) via the cascaded {@code @OneToOne} relation in
   * a single {@code save()} call. If description is being removed (set to null), an explicit {@code
   * deleteById} is issued afterward, since {@code orphanRemoval} does not fire on a freshly-built
   * transient graph.
   *
   * <p>The save is flushed at once, so a version conflict surfaces here, where it can be translated
   * into {@link VacancyModifiedConcurrentlyException}, instead of at commit time.
   */
  @Override
  public void save(@NonNull Vacancy vacancy) {
    var jpaVacancy = jpaMapper.toJpaEntity(vacancy);
    jpaVacancy.setEmployer(employerJpaRepository.getReferenceById(vacancy.getEmployerId()));
    try {
      saveWithDescription(vacancy, jpaVacancy);
    } catch (OptimisticLockingFailureException e) {
      log.warn("Vacancy {} was modified concurrently", vacancy.getId(), e);
      throw new VacancyModifiedConcurrentlyException(vacancy.getId());
    }
    log.info("Vacancy is saved");
  }

  private void saveWithDescription(Vacancy vacancy, VacancyJpaEntity jpaVacancy) {
    if (vacancy.getDescription() != null) {
      var descriptionEntity = descriptionJpaMapper.toJpaEntity(vacancy.getDescription());
      // Set the @MapsId-derived id explicitly: without it, Hibernate's merge cascade cannot tell
      // this is an update of an existing row and always attempts an INSERT, which fails with a
      // duplicate-key error on the second save for the same vacancy.
      descriptionEntity.setId(jpaVacancy.getId());
      descriptionEntity.setVacancy(jpaVacancy);
      jpaVacancy.setDescription(descriptionEntity);
      jpaRepository.saveAndFlush(jpaVacancy);
    } else {
      // orphanRemoval does not fire from merging a freshly-built transient parent graph (verified
      // empirically: no DELETE is ever emitted, even after an explicit flush), since Hibernate has
      // no prior loaded snapshot of the association to diff against. Deleting the row explicitly
      // is required; deleteById is a no-op if no description exists yet.
      jpaVacancy.setDescription(null);
      jpaRepository.saveAndFlush(jpaVacancy);
      descriptionJpaRepository.deleteById(jpaVacancy.getId());
    }
  }

  /**
   * Load a vacancy of an employer with its description (if present) in a single call, since
   * description is fetched EAGER. The employer filter is part of the query, so a vacancy of another
   * employer is never loaded.
   */
  @Override
  public Optional<Vacancy> findByIdAndEmployerId(@NonNull UUID id, @NonNull UUID employerId) {
    return jpaRepository.findByIdAndEmployerId(id, employerId).map(jpaMapper::toDomain);
  }

  @Override
  public boolean existsByIdAndEmployerId(@NonNull UUID id, @NonNull UUID employerId) {
    return jpaRepository.existsByIdAndEmployerId(id, employerId);
  }

  /**
   * Loads one page of the listing and both counts.
   *
   * <p>It scrolls instead of using a {@code Page}: the contract's cursor maps to a scroll position,
   * which stays right when the client changes {@code limit} between pages (a page number would land
   * on other rows), and moving to a keyset cursor later only changes the position, not this code.
   */
  @Override
  public VacancyPage findPage(@NonNull ListVacanciesCommand command) {
    var matchingFilters = VacancyListQuery.matchingFilters(command);
    var window = scrollToPage(matchingFilters, command);
    return new VacancyPage(
        window.getContent().stream().map(jpaMapper::toDomain).toList(),
        jpaRepository.count(VacancyListQuery.ofEmployer(command.employerId())),
        jpaRepository.count(matchingFilters),
        nextOffset(window));
  }

  /** Spring Data reads one row past the limit, so the window knows whether a next page exists. */
  private Window<VacancyJpaEntity> scrollToPage(
      Specification<VacancyJpaEntity> matchingFilters, ListVacanciesCommand command) {
    return jpaRepository.findBy(
        matchingFilters,
        query ->
            query
                .sortBy(VacancyListQuery.order(command))
                .limit(command.limit())
                .scroll(startOf(command)));
  }

  private static ScrollPosition startOf(ListVacanciesCommand command) {
    var offset = command.offset();
    return offset == null ? ScrollPosition.offset() : ScrollPosition.offset(offset);
  }

  /** The position Spring Data reports for the last row is where the next page starts. */
  private static @Nullable Long nextOffset(Window<VacancyJpaEntity> window) {
    if (!window.hasNext()) {
      return null;
    }
    return ((OffsetScrollPosition) window.positionAt(window.size() - 1)).getOffset();
  }
}
