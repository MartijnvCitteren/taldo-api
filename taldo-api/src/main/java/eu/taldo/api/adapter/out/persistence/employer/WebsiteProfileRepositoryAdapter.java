package eu.taldo.api.adapter.out.persistence.employer;

import eu.taldo.api.adapter.out.persistence.employer.mapper.WebsiteProfileJpaMapper;
import eu.taldo.api.application.exception.WebsiteProfileReplacedException;
import eu.taldo.api.application.port.out.employer.WebsiteProfileRepository;
import eu.taldo.api.domain.employer.WebsiteProfile;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;

/**
 * Persistence adapter for {@code WebsiteProfileRepository}. The employer is set as a reference (no
 * query), so the foreign key is written without loading the employer.
 */
@Component
@RequiredArgsConstructor
public class WebsiteProfileRepositoryAdapter implements WebsiteProfileRepository {
  private final WebsiteProfileJpaMapper jpaMapper;
  private final WebsiteProfileJpaRepository jpaRepository;
  private final EmployerJpaRepository employerJpaRepository;

  /**
   * A loaded profile that was deleted in the meantime fails its version check: merging it would
   * otherwise insert it again next to the profile that replaced it.
   */
  @Override
  public void save(WebsiteProfile profile) {
    var entity = jpaMapper.toJpaEntity(profile);
    entity.setEmployer(employerJpaRepository.getReferenceById(profile.getEmployerId()));
    try {
      jpaRepository.saveAndFlush(entity);
    } catch (OptimisticLockingFailureException e) {
      throw new WebsiteProfileReplacedException(profile.getId());
    }
  }

  @Override
  public Optional<WebsiteProfile> findById(UUID id) {
    return jpaRepository.findById(id).map(jpaMapper::toDomain);
  }

  @Override
  public Optional<WebsiteProfile> findByEmployerId(UUID employerId) {
    return jpaRepository.findByEmployerId(employerId).map(jpaMapper::toDomain);
  }

  @Override
  public void deleteByEmployerId(UUID employerId) {
    jpaRepository.deleteByEmployerId(employerId);
  }
}
