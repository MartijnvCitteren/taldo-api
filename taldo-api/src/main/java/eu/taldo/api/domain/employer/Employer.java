package eu.taldo.api.domain.employer;

import eu.taldo.api.domain.BaseObject;
import eu.taldo.api.domain.UuidV7Generator;
import eu.taldo.api.domain.employer.valueobject.Address;
import eu.taldo.api.domain.employer.valueobject.EmployerChanges;
import eu.taldo.api.domain.employer.valueobject.Links;
import eu.taldo.api.domain.employer.valueobject.Registration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * An employer that uses Taldo. Identified by its e-mail domain: everyone who registers with an
 * address on that domain belongs to it, which is why the domain is unique and stored in lower case.
 * The first user of a domain creates the employer.
 *
 * <p>Each employer gets an organization at the identity provider, which scopes access to its data
 * and will carry its SSO settings (ADR 0006, section 4). It is created after the employer is saved,
 * because the identity provider cannot join our transaction, so an employer can briefly exist
 * without one; {@link #isLinkedToOrganization()} tells an interrupted onboarding to finish the
 * link.
 *
 * <p>An employer always records which user last created or changed it ({@link
 * #getLastModifiedBy()}), so every change can be traced back to a person by their user id.
 *
 * <p>Name, description, address, registration numbers and links are what its admin fills in or
 * corrects after onboarding ({@link #change}). The e-mail domain never changes: it decides which
 * users belong to the employer.
 */
public class Employer extends BaseObject {

  /**
   * Second-level labels under which countries register employer domains, as in {@code acme.co.uk}
   * or {@code acme.com.au}. Skipped when deriving a name, so these become "Acme" and not "Co".
   */
  private static final Set<String> SECOND_LEVEL_LABELS =
      Set.of("co", "com", "org", "net", "ac", "gov", "edu");

  private final UUID id;
  private final Long version;
  private final String emailDomain;
  private String name;
  private String description;
  private Address address;
  private Registration registration;
  private Links links;
  private String organizationId;

  private Employer(Builder builder, UUID id) {
    super(builder.createdAt);
    this.id = id;
    this.version = builder.version;
    this.name = builder.name;
    this.emailDomain = builder.emailDomain;
    this.description = builder.description;
    this.address = builder.address;
    this.registration = builder.registration;
    this.links = builder.links;
    this.organizationId = builder.organizationId;
    setLastModifiedBy(builder.lastModifiedBy);
    if (builder.lastModifiedAt != null) {
      setLastModifiedAt(builder.lastModifiedAt);
    }
  }

  /**
   * Creates a new employer for an e-mail domain that has no employer yet. Nobody is asked for a
   * employer name, to keep sign-up short; the employer starts with a name derived from the domain,
   * which its users can correct later.
   *
   * @param emailDomain the lower-case e-mail domain of the first user
   * @param createdBy the id of the first user, recorded as the user who last modified it
   * @param createdAt when the first user was created
   */
  public static Employer create(String emailDomain, UUID createdBy, LocalDateTime createdAt) {
    return builder()
        .name(nameFrom(emailDomain))
        .emailDomain(emailDomain)
        .lastModifiedBy(createdBy)
        .createdAt(createdAt)
        .build();
  }

  /**
   * Derives a provisional name from the registrable part of an e-mail domain, capitalised: {@code
   * acme.nl} and {@code sales.acme.co.uk} both become "Acme". A heuristic, not a public-suffix
   * lookup: good enough for a first guess the users can correct.
   */
  private static String nameFrom(String emailDomain) {
    List<String> labels = Arrays.asList(emailDomain.split("\\."));
    List<String> withoutTopLevel = labels.subList(0, labels.size() - 1);
    int registrable = withoutTopLevel.size() - 1;
    if (registrable > 0 && SECOND_LEVEL_LABELS.contains(withoutTopLevel.get(registrable))) {
      registrable--;
    }
    String label = withoutTopLevel.get(registrable);
    return label.substring(0, 1).toUpperCase(Locale.ROOT) + label.substring(1);
  }

  public boolean isLinkedToOrganization() {
    return organizationId != null;
  }

  /**
   * Links the employer to its organization at the identity provider.
   *
   * @param linkedBy the id of the user whose onboarding created or found the organization
   */
  public void linkOrganization(String organizationId, UUID linkedBy, LocalDateTime linkedAt) {
    this.organizationId = organizationId;
    setLastModifiedBy(linkedBy);
    setLastModifiedAt(linkedAt);
  }

  /**
   * Applies what a user changed and records them as the last one to modify the employer. A part
   * that is not given stays as it is; a part that is given replaces the current one as a whole. A
   * registration or links section without any value clears it: the employer then has none, the same
   * as an employer that never had one.
   *
   * @param changedBy the id of the user who made the change
   */
  public void change(EmployerChanges changes, UUID changedBy, LocalDateTime changedAt) {
    if (changes.name() != null) {
      this.name = changes.name();
    }
    if (changes.description() != null) {
      this.description = changes.description();
    }
    if (changes.address() != null) {
      this.address = changes.address();
    }
    if (changes.registration() != null) {
      this.registration = changes.registration().isEmpty() ? null : changes.registration();
    }
    if (changes.links() != null) {
      this.links = changes.links().isEmpty() ? null : changes.links();
    }
    setLastModifiedBy(changedBy);
    setLastModifiedAt(changedAt);
  }

  /** The employer's website, or {@code null} when it has none. */
  public String getWebsite() {
    return links == null ? null : links.website();
  }

  public UUID getId() {
    return id;
  }

  /**
   * The version this employer had when it was loaded, or {@code null} for one that has not been
   * saved yet. Saving with an outdated version fails, so a concurrent change is never overwritten.
   */
  public Long getVersion() {
    return version;
  }

  public String getName() {
    return name;
  }

  public String getEmailDomain() {
    return emailDomain;
  }

  /** What the employer is and does, as its admin wrote it; {@code null} until filled in. */
  public String getDescription() {
    return description;
  }

  public Address getAddress() {
    return address;
  }

  public Registration getRegistration() {
    return registration;
  }

  public Links getLinks() {
    return links;
  }

  /** The organization's id at the identity provider, or {@code null} until it is linked. */
  public String getOrganizationId() {
    return organizationId;
  }

  public static Builder builder() {
    return new Builder();
  }

  @Override
  public boolean equals(Object o) {
    if (!(o instanceof Employer employer)) {
      return false;
    }
    return Objects.equals(getId(), employer.getId());
  }

  @Override
  public int hashCode() {
    return Objects.hashCode(getId());
  }

  @Override
  public String toString() {
    return "Employer{id=" + id + ", emailDomain='" + emailDomain + "'}";
  }

  /** Builds an employer; also used to load one from the database, with an explicit id. */
  public static class Builder {
    private UUID explicitId;
    private Long version;
    private String name;
    private String emailDomain;
    private String description;
    private Address address;
    private Registration registration;
    private Links links;
    private String organizationId;
    private UUID lastModifiedBy;
    private LocalDateTime createdAt;
    private LocalDateTime lastModifiedAt;

    private Builder() {}

    public Builder id(UUID id) {
      this.explicitId = id;
      return this;
    }

    public Builder version(Long version) {
      this.version = version;
      return this;
    }

    public Builder description(String description) {
      this.description = description;
      return this;
    }

    public Builder address(Address address) {
      this.address = address;
      return this;
    }

    public Builder registration(Registration registration) {
      this.registration = registration;
      return this;
    }

    public Builder links(Links links) {
      this.links = links;
      return this;
    }

    /** When it was last changed; defaults to {@code createdAt} for a new employer. */
    public Builder lastModifiedAt(LocalDateTime lastModifiedAt) {
      this.lastModifiedAt = lastModifiedAt;
      return this;
    }

    public Builder name(String name) {
      this.name = name;
      return this;
    }

    public Builder emailDomain(String emailDomain) {
      this.emailDomain = emailDomain;
      return this;
    }

    public Builder organizationId(String organizationId) {
      this.organizationId = organizationId;
      return this;
    }

    public Builder lastModifiedBy(UUID lastModifiedBy) {
      this.lastModifiedBy = lastModifiedBy;
      return this;
    }

    public Builder createdAt(LocalDateTime createdAt) {
      this.createdAt = createdAt;
      return this;
    }

    public Employer build() {
      Objects.requireNonNull(name, "name is required");
      Objects.requireNonNull(emailDomain, "emailDomain is required");
      Objects.requireNonNull(lastModifiedBy, "lastModifiedBy is required");
      Objects.requireNonNull(createdAt, "createdAt is required");
      return new Employer(this, explicitId != null ? explicitId : UuidV7Generator.getUUID());
    }
  }
}
