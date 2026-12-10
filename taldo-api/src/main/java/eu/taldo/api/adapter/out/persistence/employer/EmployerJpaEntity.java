package eu.taldo.api.adapter.out.persistence.employer;

import eu.taldo.api.adapter.out.persistence.BaseJpaEntity;
import eu.taldo.api.shared.gdpr.ProcessData;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

/**
 * JPA entity for employers. The e-mail domain is unique: it is how a user is matched to their
 * employer, so two employers on one domain would make that match ambiguous.
 *
 * <p>{@code last_modified_by} is required here: every change to an employer is traced to the {@code
 * app_user} who made it. It holds the user id without a foreign key, so deleting a user never fails
 * on, or rewrites, the audit trail of an employer.
 *
 * <p>{@code keycloak_organization_id} is {@code NULL} until the employer is linked to its Keycloak
 * organization (ADR 0006, section 7). It has no unique constraint: Keycloak keeps the ids unique.
 */
@Getter
@Setter
@Entity
@Table(name = "employer")
@AttributeOverride(name = "lastModifiedBy", column = @Column(nullable = false))
public class EmployerJpaEntity extends BaseJpaEntity {
  @Id private UUID id;

  @ProcessData
  @Column(nullable = false)
  private String name;

  @ProcessData
  @Column(nullable = false, unique = true)
  private String emailDomain;

  @ProcessData
  @Column(name = "keycloak_organization_id", length = 36)
  private String organizationId;
}
