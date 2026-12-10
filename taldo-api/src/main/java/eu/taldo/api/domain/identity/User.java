package eu.taldo.api.domain.identity;

import eu.taldo.api.domain.BaseObject;
import eu.taldo.api.domain.UuidV7Generator;
import eu.taldo.api.domain.employer.Employer;
import eu.taldo.api.domain.identity.valueobject.EmailAddress;
import eu.taldo.api.domain.identity.valueobject.JobRole;
import eu.taldo.api.domain.identity.valueobject.Membership;
import eu.taldo.api.domain.identity.valueobject.UserStatus;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * A person with a Taldo account, always belonging to exactly one {@link Employer}. The account
 * itself (credentials, e-mail verification, login) lives in the identity provider (ADR 0006) and is
 * linked by {@link #getSubject()}.
 *
 * <p>An owner also becomes a member of their employer's organization at the identity provider,
 * which is what will give them access to the employer's data. That happens after the user is saved,
 * because the identity provider cannot join our transaction; {@link #needsOrganizationMembership()}
 * tells an interrupted onboarding that it still has to happen. A member joins the organization only
 * when the owner approves them.
 *
 * <p>Only the employer's founder becomes {@code ACTIVE} right away; everyone who joins an existing
 * employer waits in {@code PENDING_APPROVAL} for its owner, so nobody gets into an employer's data
 * just by owning a mailbox on its domain.
 */
public class User extends BaseObject {

  private final UUID id;
  private final String subject;
  private String firstName;
  private String lastName;
  private final EmailAddress email;
  private final JobRole jobRole;
  private final UUID employerId;
  private final Membership membership;
  private final UserStatus status;
  private boolean organizationMember;

  private User(Builder builder, UUID id) {
    super(builder.createdAt);
    this.id = id;
    this.subject = builder.subject;
    this.firstName = builder.firstName;
    this.lastName = builder.lastName;
    this.email = builder.email;
    this.jobRole = builder.jobRole;
    this.employerId = builder.employerId;
    this.membership = builder.membership;
    this.status = builder.status;
    this.organizationMember = builder.organizationMember;
  }

  /**
   * Creates a user for a person whose e-mail address the identity provider has verified.
   *
   * @param id the user's id, generated up front with {@link #newId()} so that an employer created
   *     by this user can record it before the user is saved
   * @param subject the account's id at the identity provider
   * @param employerId the employer the e-mail domain belongs to
   * @param employerAlreadyExisted whether that employer existed before; decides whether the user
   *     becomes its {@code OWNER} ({@code ACTIVE}) or a {@code MEMBER} ({@code PENDING_APPROVAL})
   * @param createdAt when the user was created
   */
  public static User create(
      UUID id,
      String subject,
      String firstName,
      String lastName,
      EmailAddress email,
      JobRole jobRole,
      UUID employerId,
      boolean employerAlreadyExisted,
      LocalDateTime createdAt) {
    return builder()
        .id(id)
        .subject(subject)
        .firstName(firstName)
        .lastName(lastName)
        .email(email)
        .jobRole(jobRole)
        .employerId(employerId)
        .membership(employerAlreadyExisted ? Membership.MEMBER : Membership.OWNER)
        .status(employerAlreadyExisted ? UserStatus.PENDING_APPROVAL : UserStatus.ACTIVE)
        .createdAt(createdAt)
        .build();
  }

  /** A new user id: a UUIDv7, like every id in the domain. */
  public static UUID newId() {
    return UuidV7Generator.getUUID();
  }

  /**
   * Replaces the names. They are a copy of the identity provider's profile (ADR 0006, section 5),
   * so the caller changes them there first.
   */
  public void changeName(String newFirstName, String newLastName, LocalDateTime changedAt) {
    this.firstName = newFirstName;
    this.lastName = newLastName;
    setLastModifiedAt(changedAt);
  }

  /**
   * Whether the user may read and change their employer's data. Only an active user may: a member
   * who waits for the owner's approval cannot see the employer yet (ADR 0006, section 2).
   */
  public boolean mayAccessEmployerData() {
    return status == UserStatus.ACTIVE;
  }

  /**
   * Whether the user may change their employer's profile (name, description, address, links). Only
   * its owner may today; the contract calls this the employer's admin, so other admins can be added
   * without changing the API.
   */
  public boolean isEmployerAdmin() {
    return membership == Membership.OWNER && mayAccessEmployerData();
  }

  /** Whether the user is an owner who is not a member of the organization yet. */
  public boolean needsOrganizationMembership() {
    return membership == Membership.OWNER && !organizationMember;
  }

  /** Records that the identity provider made the user a member of the employer's organization. */
  public void markOrganizationMember(LocalDateTime markedAt) {
    this.organizationMember = true;
    setLastModifiedAt(markedAt);
  }

  public UUID getId() {
    return id;
  }

  /** The account's id at the identity provider: the {@code sub} claim of its access tokens. */
  public String getSubject() {
    return subject;
  }

  public String getFirstName() {
    return firstName;
  }

  public String getLastName() {
    return lastName;
  }

  public EmailAddress getEmail() {
    return email;
  }

  public JobRole getJobRole() {
    return jobRole;
  }

  public UUID getEmployerId() {
    return employerId;
  }

  public Membership getMembership() {
    return membership;
  }

  public UserStatus getStatus() {
    return status;
  }

  public boolean isOrganizationMember() {
    return organizationMember;
  }

  public static Builder builder() {
    return new Builder();
  }

  @Override
  public boolean equals(Object o) {
    if (!(o instanceof User user)) {
      return false;
    }
    return Objects.equals(getId(), user.getId());
  }

  @Override
  public int hashCode() {
    return Objects.hashCode(getId());
  }

  /** Ids and process data only: names and e-mail address are personal data. */
  @Override
  public String toString() {
    return "User{id="
        + id
        + ", employerId="
        + employerId
        + ", membership="
        + membership
        + ", status="
        + status
        + '}';
  }

  /** Builds a user; also used to load one from the database, with an explicit id. */
  public static class Builder {
    private UUID explicitId;
    private String subject;
    private String firstName;
    private String lastName;
    private EmailAddress email;
    private JobRole jobRole;
    private UUID employerId;
    private Membership membership;
    private UserStatus status;
    private boolean organizationMember;
    private LocalDateTime createdAt;

    private Builder() {}

    public Builder id(UUID id) {
      this.explicitId = id;
      return this;
    }

    public Builder subject(String subject) {
      this.subject = subject;
      return this;
    }

    public Builder firstName(String firstName) {
      this.firstName = firstName;
      return this;
    }

    public Builder lastName(String lastName) {
      this.lastName = lastName;
      return this;
    }

    public Builder email(EmailAddress email) {
      this.email = email;
      return this;
    }

    public Builder jobRole(JobRole jobRole) {
      this.jobRole = jobRole;
      return this;
    }

    public Builder employerId(UUID employerId) {
      this.employerId = employerId;
      return this;
    }

    public Builder membership(Membership membership) {
      this.membership = membership;
      return this;
    }

    public Builder status(UserStatus status) {
      this.status = status;
      return this;
    }

    public Builder organizationMember(boolean organizationMember) {
      this.organizationMember = organizationMember;
      return this;
    }

    public Builder createdAt(LocalDateTime createdAt) {
      this.createdAt = createdAt;
      return this;
    }

    public User build() {
      Objects.requireNonNull(subject, "subject is required");
      Objects.requireNonNull(firstName, "firstName is required");
      Objects.requireNonNull(lastName, "lastName is required");
      Objects.requireNonNull(email, "email is required");
      Objects.requireNonNull(jobRole, "jobRole is required");
      Objects.requireNonNull(employerId, "employerId is required");
      Objects.requireNonNull(membership, "membership is required");
      Objects.requireNonNull(status, "status is required");
      Objects.requireNonNull(createdAt, "createdAt is required");
      return new User(this, explicitId != null ? explicitId : newId());
    }
  }
}
