package eu.taldo.api.adapter.out.persistence.employer;

import eu.taldo.api.adapter.out.persistence.BaseJpaEntity;
import eu.taldo.api.domain.employer.valueobject.Address;
import eu.taldo.api.domain.employer.valueobject.Links;
import eu.taldo.api.domain.employer.valueobject.Registration;
import eu.taldo.api.shared.gdpr.ProcessData;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;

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
 *
 * <p>Address, registration numbers and links are embedded; an embedded part whose columns are all
 * {@code NULL} loads as {@code null}. Every column is process data: they describe an organisation,
 * not a person.
 */
@Getter
@Setter
@Entity
@Table(name = "employer")
@AttributeOverride(name = "lastModifiedBy", column = @Column(nullable = false))
public class EmployerJpaEntity extends BaseJpaEntity {
  @Id private UUID id;

  /**
   * Optimistic lock. Not null with a default of 0, so Hibernate's schema update can add the column
   * to a table that already has rows. A null version means "not saved yet" to Spring Data, so a new
   * employer is inserted and a loaded one is updated with a version check.
   */
  @Version
  @ColumnDefault("0")
  @Column(nullable = false)
  private Long version;

  @ProcessData
  @Column(nullable = false)
  private String name;

  @ProcessData
  @Column(nullable = false, unique = true)
  private String emailDomain;

  @ProcessData
  @Column(name = "keycloak_organization_id", length = 36)
  private String organizationId;

  @ProcessData
  @Column(length = 5000)
  private String description;

  @ProcessData @Embedded private Address address;

  @ProcessData @Embedded private Registration registration;

  @ProcessData @Embedded private Links links;
}
