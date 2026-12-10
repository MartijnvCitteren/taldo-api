package eu.taldo.api.adapter.out.persistence.identity;

import eu.taldo.api.adapter.out.persistence.employer.EmployerJpaRepository;
import eu.taldo.api.adapter.out.persistence.identity.mapper.UserJpaMapper;
import eu.taldo.api.application.port.out.identity.UserRepository;
import eu.taldo.api.domain.identity.User;
import eu.taldo.api.domain.identity.valueobject.EmailAddress;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Persistence adapter for {@code UserRepository}. The employer is set as a reference (no query), so
 * the foreign key is written without loading the employer.
 */
@Component
@RequiredArgsConstructor
public class UserRepositoryAdapter implements UserRepository {
  private final UserJpaMapper jpaMapper;
  private final UserJpaRepository jpaRepository;
  private final EmployerJpaRepository employerJpaRepository;

  @Override
  public void save(User user) {
    var entity = jpaMapper.toJpaEntity(user);
    entity.setEmployer(employerJpaRepository.getReferenceById(user.getEmployerId()));
    jpaRepository.save(entity);
  }

  @Override
  public Optional<User> findById(UUID id) {
    return jpaRepository.findById(id).map(jpaMapper::toDomain);
  }

  @Override
  public Optional<User> findByEmail(EmailAddress email) {
    return jpaRepository.findByEmail(email.value()).map(jpaMapper::toDomain);
  }

  @Override
  public Optional<User> findBySubject(String subject) {
    return jpaRepository.findBySubject(subject).map(jpaMapper::toDomain);
  }
}
