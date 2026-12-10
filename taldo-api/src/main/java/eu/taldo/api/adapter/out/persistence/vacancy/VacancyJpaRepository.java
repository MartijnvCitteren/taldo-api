package eu.taldo.api.adapter.out.persistence.vacancy;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface VacancyJpaRepository
    extends JpaRepository<VacancyJpaEntity, UUID>, JpaSpecificationExecutor<VacancyJpaEntity> {

  Optional<VacancyJpaEntity> findByIdAndEmployerId(UUID id, UUID employerId);

  boolean existsByIdAndEmployerId(UUID id, UUID employerId);
}
