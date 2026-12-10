package eu.taldo.api.domain.vacancy;

import eu.taldo.api.domain.BaseObject;
import eu.taldo.api.domain.UuidV7Generator;
import eu.taldo.api.domain.vacancy.exception.IllegalVacancyTransitionException;
import eu.taldo.api.domain.vacancy.valueobject.ContactPerson;
import eu.taldo.api.domain.vacancy.valueobject.HoursPerWeek;
import eu.taldo.api.domain.vacancy.valueobject.Language;
import eu.taldo.api.domain.vacancy.valueobject.Location;
import eu.taldo.api.domain.vacancy.valueobject.Offer;
import eu.taldo.api.domain.vacancy.valueobject.VacancyCategory;
import eu.taldo.api.domain.vacancy.valueobject.VacancyDescription;
import eu.taldo.api.domain.vacancy.valueobject.VacancyStatus;
import eu.taldo.api.domain.vacancy.valueobject.VacancyTransition;
import eu.taldo.api.domain.vacancy.valueobject.WorkplaceType;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

public class Vacancy extends BaseObject {

  private final UUID id;
  private final UUID employerId;
  private final Long version;
  private String jobTitle;
  private Language language;
  private VacancyCategory category;
  private Location location;
  private WorkplaceType workplaceType;
  private HoursPerWeek hoursPerWeek;
  private VacancyStatus status;
  private VacancyDescription description;
  private ContactPerson contactPerson;
  private Offer offer;

  private Vacancy(
      UUID id,
      UUID employerId,
      Long version,
      String jobTitle,
      Language language,
      VacancyCategory category,
      Location location,
      WorkplaceType workplaceType,
      HoursPerWeek hoursPerWeek,
      VacancyStatus status,
      VacancyDescription description,
      ContactPerson contactPerson,
      Offer offer,
      LocalDateTime createdAt) {
    super(createdAt);
    this.id = id;
    this.employerId = employerId;
    this.version = version;
    this.jobTitle = jobTitle;
    this.language = language;
    this.category = category;
    this.location = location;
    this.workplaceType = workplaceType;
    this.hoursPerWeek = hoursPerWeek;
    this.status = status;
    this.description = description;
    this.contactPerson = contactPerson;
    this.offer = offer;
  }

  public UUID getId() {
    return id;
  }

  /**
   * The employer the vacancy belongs to. Fixed when the vacancy is created and never changed: only
   * users of this employer may read or change it (ADR 0006, revision 2026-11-21, point 4).
   */
  public UUID getEmployerId() {
    return employerId;
  }

  /**
   * The version this vacancy had when it was loaded, or {@code null} for a vacancy that has not
   * been saved yet. Saving a vacancy that was changed by someone else since it was loaded fails, so
   * one user's changes never silently overwrite another's.
   */
  public Long getVersion() {
    return version;
  }

  public String getJobTitle() {
    return jobTitle;
  }

  public void setJobTitle(String jobTitle) {
    this.jobTitle = jobTitle;
  }

  public Language getLanguage() {
    return language;
  }

  public void setLanguage(Language language) {
    this.language = language;
  }

  public VacancyCategory getCategory() {
    return category;
  }

  public void setCategory(VacancyCategory category) {
    this.category = category;
  }

  public Location getLocation() {
    return location;
  }

  public void setLocation(Location location) {
    this.location = location;
  }

  public WorkplaceType getWorkplaceType() {
    return workplaceType;
  }

  public void setWorkplaceType(WorkplaceType workplaceType) {
    this.workplaceType = workplaceType;
  }

  public HoursPerWeek getHoursPerWeek() {
    return hoursPerWeek;
  }

  public void setHoursPerWeek(HoursPerWeek hoursPerWeek) {
    this.hoursPerWeek = hoursPerWeek;
  }

  public VacancyStatus getStatus() {
    return status;
  }

  /**
   * Moves the vacancy to the transition's target status. The status only changes through a
   * transition, so a vacancy never skips a step of its lifecycle.
   *
   * @throws IllegalVacancyTransitionException if the transition is not legal from the current
   *     status
   */
  public void apply(VacancyTransition transition) {
    if (!transition.isAllowedFrom(status)) {
      throw new IllegalVacancyTransitionException(id, status, transition);
    }
    status = transition.getTarget();
  }

  public VacancyDescription getDescription() {
    return description;
  }

  public void setDescription(VacancyDescription description) {
    this.description = description;
  }

  public ContactPerson getContactPerson() {
    return contactPerson;
  }

  public void setContactPerson(ContactPerson contactPerson) {
    this.contactPerson = contactPerson;
  }

  public Offer getOffer() {
    return offer;
  }

  public void setOffer(Offer offer) {
    this.offer = offer;
  }

  public static Builder builder() {
    return new Builder();
  }

  @Override
  public boolean equals(Object o) {
    if (!(o instanceof Vacancy vacancy)) {
      return false;
    }
    return Objects.equals(getId(), vacancy.getId());
  }

  @Override
  public int hashCode() {
    return Objects.hashCode(getId());
  }

  @Override
  public String toString() {
    return "Vacancy{"
        + "id="
        + id
        + ", employerId="
        + employerId
        + ", jobTitle='"
        + jobTitle
        + '\''
        + ", language="
        + language
        + ", category="
        + category
        + ", location="
        + location
        + ", workplaceType="
        + workplaceType
        + ", hoursPerWeek="
        + hoursPerWeek
        + ", status="
        + status
        + '}';
  }

  public static class Builder {
    private UUID explicitId;
    private UUID employerId;
    private Long version;
    private String jobTitle;
    private Language language;
    private VacancyCategory category;
    private Location location;
    private WorkplaceType workplaceType;
    private HoursPerWeek hoursPerWeek;
    private VacancyStatus status = VacancyStatus.DRAFT;
    private VacancyDescription description;
    private ContactPerson contactPerson;
    private Offer offer;
    private LocalDateTime createdAt;

    private Builder() {}

    public Builder id(UUID id) {
      this.explicitId = id;
      return this;
    }

    public Builder employerId(UUID employerId) {
      this.employerId = employerId;
      return this;
    }

    public Builder version(Long version) {
      this.version = version;
      return this;
    }

    public Builder jobTitle(String jobTitle) {
      this.jobTitle = jobTitle;
      return this;
    }

    public Builder language(Language language) {
      this.language = language;
      return this;
    }

    public Builder category(VacancyCategory category) {
      this.category = category;
      return this;
    }

    public Builder location(Location location) {
      this.location = location;
      return this;
    }

    public Builder workplaceType(WorkplaceType workplaceType) {
      this.workplaceType = workplaceType;
      return this;
    }

    public Builder hoursPerWeek(HoursPerWeek hoursPerWeek) {
      this.hoursPerWeek = hoursPerWeek;
      return this;
    }

    public Builder status(VacancyStatus status) {
      this.status = status;
      return this;
    }

    public Builder description(VacancyDescription description) {
      this.description = description;
      return this;
    }

    public Builder contactPerson(ContactPerson contactPerson) {
      this.contactPerson = contactPerson;
      return this;
    }

    public Builder offer(Offer offer) {
      this.offer = offer;
      return this;
    }

    public Builder createdAt(LocalDateTime createdAt) {
      this.createdAt = createdAt;
      return this;
    }

    public Vacancy build() {
      UUID id = explicitId != null ? explicitId : UuidV7Generator.getUUID();
      return new Vacancy(
          id,
          Objects.requireNonNull(employerId, "employerId is required"),
          version,
          Objects.requireNonNull(jobTitle, "jobTitle is required"),
          Objects.requireNonNull(language, "language is required"),
          Objects.requireNonNull(category, "category is required"),
          Objects.requireNonNull(location, "location is required"),
          Objects.requireNonNull(workplaceType, "workplaceType is required"),
          Objects.requireNonNull(hoursPerWeek, "hoursPerWeek is required"),
          status,
          description,
          contactPerson,
          offer,
          Objects.requireNonNull(createdAt, "createdAt is required"));
    }
  }
}
