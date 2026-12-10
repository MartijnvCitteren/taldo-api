package eu.taldo.api.adapter.out.persistence.employer;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface WebsiteProfileJpaRepository extends JpaRepository<WebsiteProfileJpaEntity, UUID> {

  Optional<WebsiteProfileJpaEntity> findByEmployerId(UUID employerId);

  /**
   * A bulk delete, executed at once: Hibernate orders a derived delete after the inserts of the
   * same flush, which would break the one-profile-per-employer constraint when a profile is
   * replaced.
   */
  @Modifying
  @Query("delete from WebsiteProfileJpaEntity profile where profile.employer.id = :employerId")
  void deleteByEmployerId(@Param("employerId") UUID employerId);
}
