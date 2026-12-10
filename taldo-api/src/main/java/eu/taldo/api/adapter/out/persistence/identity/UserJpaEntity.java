package eu.taldo.api.adapter.out.persistence.identity;

import eu.taldo.api.adapter.out.persistence.BaseJpaEntity;
import eu.taldo.api.adapter.out.persistence.employer.EmployerJpaEntity;
import eu.taldo.api.domain.identity.valueobject.JobRole;
import eu.taldo.api.domain.identity.valueobject.Membership;
import eu.taldo.api.domain.identity.valueobject.UserStatus;
import eu.taldo.api.shared.gdpr.PersonalData;
import eu.taldo.api.shared.gdpr.ProcessData;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

/**
 * JPA entity for users, in table {@code app_user} because {@code user} is a reserved word in
 * PostgreSQL. An employer has many users: {@code employer_id} is a foreign key to {@code employer},
 * mapped as a lazy {@code @ManyToOne} so the database guards the relation. The domain still
 * references the employer by id only, because employer and user are separate aggregates.
 *
 * <p>Keycloak accepts names in any script ({@code Łukasz}, {@code 李}). The database is UTF-8 (ADR
 * 0007), so a plain {@code varchar} stores them intact.
 *
 * <p>{@code keycloak_subject} links the row to the Keycloak account (ADR 0006): a random id that
 * identifies nobody without Keycloak, so process data.
 */
@Getter
@Setter
@Entity
@Table(
    name = "app_user",
    indexes = {@Index(name = "ix_app_user_employer_id", columnList = "employer_id")})
public class UserJpaEntity extends BaseJpaEntity {
  @Id private UUID id;

  @ProcessData
  @Column(name = "keycloak_subject", nullable = false, unique = true, length = 36)
  private String subject;

  @PersonalData
  @Column(nullable = false)
  private String firstName;

  @PersonalData
  @Column(nullable = false)
  private String lastName;

  @PersonalData
  @Column(nullable = false, unique = true)
  private String email;

  @ProcessData
  @Column(nullable = false)
  @Enumerated(EnumType.STRING)
  private JobRole jobRole;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(
      name = "employer_id",
      nullable = false,
      foreignKey = @ForeignKey(name = "fk_app_user_employer"))
  private EmployerJpaEntity employer;

  @ProcessData
  @Column(nullable = false)
  @Enumerated(EnumType.STRING)
  private Membership membership;

  @ProcessData
  @Column(nullable = false)
  @Enumerated(EnumType.STRING)
  private UserStatus status;

  @ProcessData
  @Column(nullable = false)
  private boolean organizationMember;
}
