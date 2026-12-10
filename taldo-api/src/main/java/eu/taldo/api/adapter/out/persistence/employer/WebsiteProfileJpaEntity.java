package eu.taldo.api.adapter.out.persistence.employer;

import eu.taldo.api.adapter.out.persistence.BaseJpaEntity;
import eu.taldo.api.domain.employer.valueobject.WebsiteProfileFailureReason;
import eu.taldo.api.domain.employer.valueobject.WebsiteProfileStatus;
import eu.taldo.api.shared.gdpr.ProcessData;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

/**
 * JPA entity for {@code WebsiteProfile}, one row per employer at most ({@code
 * uk_website_profile_employer}).
 *
 * <p>The version guards the background job: a profile that was replaced while its website was read
 * no longer exists in its loaded form, so saving its result fails instead of reinserting it. Every
 * column is process data: the profile describes an organisation, and the prompt tells the model
 * never to describe a person.
 */
@Getter
@Setter
@Entity
@Table(
    name = "employer_website_profile",
    uniqueConstraints =
        @UniqueConstraint(name = "uk_website_profile_employer", columnNames = "employer_id"))
public class WebsiteProfileJpaEntity extends BaseJpaEntity {
  @Id private UUID id;

  @Version private Long version;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(
      name = "employer_id",
      nullable = false,
      foreignKey = @ForeignKey(name = "fk_website_profile_employer"))
  private EmployerJpaEntity employer;

  @ProcessData
  @Column(nullable = false)
  private String website;

  @ProcessData
  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private WebsiteProfileStatus status;

  @ProcessData
  @Enumerated(EnumType.STRING)
  @Column(length = 30)
  private WebsiteProfileFailureReason failureReason;

  @ProcessData
  @Column(length = 1000)
  private String summary;

  @ProcessData
  @Column(length = 500)
  private String toneOfVoice;

  @ProcessData
  @Column(length = 100)
  private String model;

  @ProcessData
  @Column(length = 100)
  private String promptVersion;

  @ProcessData
  @Column(nullable = false)
  private LocalDateTime requestedAt;

  @ProcessData private LocalDateTime completedAt;
}
