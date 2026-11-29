package eu.taldo.api.adapter.out.persistence.vacancy;

import eu.taldo.api.adapter.out.persistence.identity.CompanyJpaRepository;
import eu.taldo.api.adapter.out.persistence.vacancy.mapper.VacancyDescriptionJpaMapper;
import eu.taldo.api.adapter.out.persistence.vacancy.mapper.VacancyJpaMapper;
import eu.taldo.api.application.exception.VacancyModifiedConcurrentlyException;
import eu.taldo.api.application.port.out.vacancy.VacancyRepository;
import eu.taldo.api.domain.vacancy.Vacancy;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.jspecify.annotations.NonNull;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;

/**
 * Persistence adapter for {@code VacancyRepository}. Orchestrates saves and reads via the cascaded
 * {@code @OneToOne} relation between {@code VacancyJpaEntity} and {@code
 * VacancyDescriptionJpaEntity}, wiring the relation before persisting. Note: {@code orphanRemoval}
 * does not fire when merging a freshly-built transient parent graph, so explicit {@code deleteById}
 * is required to clear a description row (see ADR 0005 addendum). The company is set as a reference
 * (no query), so the foreign key is written without loading the company.
 */
@Component
@RequiredArgsConstructor
@Log4j2
public class VacancyRepositoryAdapter implements VacancyRepository {
  private final VacancyJpaMapper jpaMapper;
  private final VacancyDescriptionJpaMapper descriptionJpaMapper;
  private final VacancyJpaRepository jpaRepository;
  private final VacancyDescriptionJpaRepository descriptionJpaRepository;
  private final CompanyJpaRepository companyJpaRepository;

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
    jpaVacancy.setCompany(companyJpaRepository.getReferenceById(vacancy.getCompanyId()));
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
   * Load a vacancy of a company with its description (if present) in a single call, since
   * description is fetched EAGER. The company filter is part of the query, so a vacancy of another
   * company is never loaded.
   */
  @Override
  public Optional<Vacancy> findByIdAndCompanyId(@NonNull UUID id, @NonNull UUID companyId) {
    return jpaRepository.findByIdAndCompanyId(id, companyId).map(jpaMapper::toDomain);
  }

  @Override
  public boolean existsByIdAndCompanyId(@NonNull UUID id, @NonNull UUID companyId) {
    return jpaRepository.existsByIdAndCompanyId(id, companyId);
  }
}
