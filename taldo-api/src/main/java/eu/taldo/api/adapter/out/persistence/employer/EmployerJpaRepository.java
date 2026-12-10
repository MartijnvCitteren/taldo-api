package eu.taldo.api.adapter.out.persistence.employer;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface EmployerJpaRepository extends JpaRepository<EmployerJpaEntity, UUID> {
  Optional<EmployerJpaEntity> findByEmailDomain(String emailDomain);
}
