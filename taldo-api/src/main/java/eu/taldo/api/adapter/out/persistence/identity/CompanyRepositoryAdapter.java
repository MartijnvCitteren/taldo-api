package eu.taldo.api.adapter.out.persistence.identity;

import eu.taldo.api.adapter.out.persistence.identity.mapper.CompanyJpaMapper;
import eu.taldo.api.application.port.out.identity.CompanyRepository;
import eu.taldo.api.domain.company.Company;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Persistence adapter for {@code CompanyRepository}. */
@Component
@RequiredArgsConstructor
public class CompanyRepositoryAdapter implements CompanyRepository {
  private final CompanyJpaMapper jpaMapper;
  private final CompanyJpaRepository jpaRepository;

  @Override
  public void save(Company company) {
    jpaRepository.save(jpaMapper.toJpaEntity(company));
  }

  @Override
  public Optional<Company> findByEmailDomain(String emailDomain) {
    return jpaRepository.findByEmailDomain(emailDomain).map(jpaMapper::toDomain);
  }

  @Override
  public Optional<Company> findById(UUID id) {
    return jpaRepository.findById(id).map(jpaMapper::toDomain);
  }
}
