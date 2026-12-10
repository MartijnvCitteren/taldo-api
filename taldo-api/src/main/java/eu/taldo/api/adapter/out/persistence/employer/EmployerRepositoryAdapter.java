package eu.taldo.api.adapter.out.persistence.employer;

import eu.taldo.api.adapter.out.persistence.employer.mapper.EmployerJpaMapper;
import eu.taldo.api.application.exception.EmployerModifiedConcurrentlyException;
import eu.taldo.api.application.port.out.employer.EmployerRepository;
import eu.taldo.api.domain.employer.Employer;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;

/** Persistence adapter for {@code EmployerRepository}. */
@Log4j2
@Component
@RequiredArgsConstructor
public class EmployerRepositoryAdapter implements EmployerRepository {
  private final EmployerJpaMapper jpaMapper;
  private final EmployerJpaRepository jpaRepository;

  /**
   * Flushed at once, so a version conflict surfaces here, where it can be translated into {@link
   * EmployerModifiedConcurrentlyException}, instead of at commit time.
   */
  @Override
  public void save(Employer employer) {
    try {
      jpaRepository.saveAndFlush(jpaMapper.toJpaEntity(employer));
    } catch (OptimisticLockingFailureException e) {
      log.warn("Employer {} was modified concurrently", employer.getId(), e);
      throw new EmployerModifiedConcurrentlyException(employer.getId());
    }
  }

  @Override
  public Optional<Employer> findByEmailDomain(String emailDomain) {
    return jpaRepository.findByEmailDomain(emailDomain).map(jpaMapper::toDomain);
  }

  @Override
  public Optional<Employer> findById(UUID id) {
    return jpaRepository.findById(id).map(jpaMapper::toDomain);
  }
}
