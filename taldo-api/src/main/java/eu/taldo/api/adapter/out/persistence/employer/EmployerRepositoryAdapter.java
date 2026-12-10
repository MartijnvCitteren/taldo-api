package eu.taldo.api.adapter.out.persistence.employer;

import eu.taldo.api.adapter.out.persistence.employer.mapper.EmployerJpaMapper;
import eu.taldo.api.application.port.out.employer.EmployerRepository;
import eu.taldo.api.domain.employer.Employer;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Persistence adapter for {@code EmployerRepository}. */
@Component
@RequiredArgsConstructor
public class EmployerRepositoryAdapter implements EmployerRepository {
  private final EmployerJpaMapper jpaMapper;
  private final EmployerJpaRepository jpaRepository;

  @Override
  public void save(Employer employer) {
    jpaRepository.save(jpaMapper.toJpaEntity(employer));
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
