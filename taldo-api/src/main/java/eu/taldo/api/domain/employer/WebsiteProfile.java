package eu.taldo.api.domain.employer;

import eu.taldo.api.domain.UuidV7Generator;
import eu.taldo.api.domain.employer.valueobject.WebsiteProfileFailureReason;
import eu.taldo.api.domain.employer.valueobject.WebsiteProfileStatus;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * What AI read on an employer's website: a short summary of what the employer does and how the
 * website communicates. A suggestion for the employer's admin, never copied into the employer's own
 * description: AI advises, a human decides.
 *
 * <p>A separate aggregate from {@code Employer} on purpose: it is written by a background job long
 * after the user's change was saved, so the two must not compete for one optimistic lock. It only
 * references the employer by id. An employer has at most one profile; a new website replaces it.
 *
 * <p>Rules this aggregate owns:
 *
 * <ul>
 *   <li>A profile starts {@code PENDING} and ends exactly once, in {@code READY} or {@code FAILED}.
 *   <li>A {@code PENDING} profile older than {@link #PENDING_TIMEOUT} has timed out: the work on it
 *       was lost (crash or restart), so nobody will finish it. A late result cannot turn it into a
 *       success any more.
 *   <li>A profile is outdated for a website when it was made from another one, or failed; only then
 *       is a new one worth its AI calls.
 * </ul>
 */
public final class WebsiteProfile {

  /**
   * How long a profile may stay {@code PENDING}. Well above the worst case of a healthy run: one
   * provider call that reads the website (at most a minute) and two more of under a minute each,
   * including retries.
   */
  private static final Duration PENDING_TIMEOUT = Duration.ofMinutes(5);

  private final UUID id;
  private final Long version;
  private final UUID employerId;
  private final String website;
  private final LocalDateTime requestedAt;
  private WebsiteProfileStatus status;
  private WebsiteProfileFailureReason failureReason;
  private String summary;
  private String toneOfVoice;
  private String model;
  private String promptVersion;
  private LocalDateTime completedAt;

  private WebsiteProfile(Builder builder) {
    this.id = builder.id != null ? builder.id : UuidV7Generator.getUUID();
    this.version = builder.version;
    this.employerId = builder.employerId;
    this.website = builder.website;
    this.requestedAt = builder.requestedAt;
    this.status = builder.status;
    this.failureReason = builder.failureReason;
    this.summary = builder.summary;
    this.toneOfVoice = builder.toneOfVoice;
    this.model = builder.model;
    this.promptVersion = builder.promptVersion;
    this.completedAt = builder.completedAt;
  }

  /**
   * Creates a new {@code PENDING} profile for an employer's website. Only builds the object: the
   * website is read once the profile is saved.
   */
  public static WebsiteProfile request(UUID employerId, String website, LocalDateTime requestedAt) {
    return builder()
        .employerId(employerId)
        .website(website)
        .requestedAt(requestedAt)
        .status(WebsiteProfileStatus.PENDING)
        .build();
  }

  /**
   * Records the profile a model wrote. Ends in {@code READY}, unless the deadline has already
   * passed ({@code FAILED} / {@code TIMEOUT}).
   *
   * @throws IllegalStateException if the profile already ended
   */
  public void complete(
      String summary,
      String toneOfVoice,
      String model,
      String promptVersion,
      LocalDateTime completedAt) {
    requirePending();
    this.model = model;
    this.promptVersion = promptVersion;
    if (isTimedOutAt(completedAt)) {
      end(WebsiteProfileFailureReason.TIMEOUT, completedAt);
      return;
    }
    this.status = WebsiteProfileStatus.READY;
    this.summary = summary;
    this.toneOfVoice = toneOfVoice;
    this.completedAt = completedAt;
  }

  /**
   * Records that no profile could be made. Once the deadline has passed the reason is always {@code
   * TIMEOUT}.
   *
   * @throws IllegalStateException if the profile already ended
   */
  public void fail(WebsiteProfileFailureReason reason, LocalDateTime failedAt) {
    requirePending();
    end(isTimedOutAt(failedAt) ? WebsiteProfileFailureReason.TIMEOUT : reason, failedAt);
  }

  /** Whether this profile is still {@code PENDING} past its deadline at the given moment. */
  public boolean isTimedOutAt(LocalDateTime now) {
    return status == WebsiteProfileStatus.PENDING
        && !now.isBefore(requestedAt.plus(PENDING_TIMEOUT));
  }

  /**
   * Whether a new profile is needed for the given website: this one was made from another website,
   * failed, or timed out. A profile that is ready or still on its way is kept, so sending the same
   * website again costs no AI calls.
   */
  public boolean isOutdatedFor(String website, LocalDateTime now) {
    return !this.website.equals(website)
        || status == WebsiteProfileStatus.FAILED
        || isTimedOutAt(now);
  }

  private void end(WebsiteProfileFailureReason reason, LocalDateTime endedAt) {
    this.status = WebsiteProfileStatus.FAILED;
    this.failureReason = reason;
    this.completedAt = endedAt;
  }

  private void requirePending() {
    if (status != WebsiteProfileStatus.PENDING) {
      throw new IllegalStateException("Website profile " + id + " already ended as " + status);
    }
  }

  public UUID getId() {
    return id;
  }

  /** The version it had when it was loaded, or {@code null} when it has not been saved yet. */
  public Long getVersion() {
    return version;
  }

  public UUID getEmployerId() {
    return employerId;
  }

  /** The website the profile is (being) made from. */
  public String getWebsite() {
    return website;
  }

  public LocalDateTime getRequestedAt() {
    return requestedAt;
  }

  public WebsiteProfileStatus getStatus() {
    return status;
  }

  /** Only present when {@code FAILED}. */
  public WebsiteProfileFailureReason getFailureReason() {
    return failureReason;
  }

  /** What the employer does; only present when {@code READY}. */
  public String getSummary() {
    return summary;
  }

  /** How the website addresses its readers; only present when {@code READY}. */
  public String getToneOfVoice() {
    return toneOfVoice;
  }

  /** The model version that wrote the profile, as reported by the provider. */
  public String getModel() {
    return model;
  }

  /** The prompt template version that wrote the profile. */
  public String getPromptVersion() {
    return promptVersion;
  }

  /** When the profile ended, in either final state. */
  public LocalDateTime getCompletedAt() {
    return completedAt;
  }

  /** Builder for reconstituting a stored profile; new profiles use {@link #request}. */
  public static Builder builder() {
    return new Builder();
  }

  @Override
  public boolean equals(Object o) {
    if (!(o instanceof WebsiteProfile other)) {
      return false;
    }
    return Objects.equals(id, other.id);
  }

  @Override
  public int hashCode() {
    return Objects.hashCode(id);
  }

  @Override
  public String toString() {
    return "WebsiteProfile{id="
        + id
        + ", employerId="
        + employerId
        + ", status="
        + status
        + ", failureReason="
        + failureReason
        + '}';
  }

  public static class Builder {
    private UUID id;
    private Long version;
    private UUID employerId;
    private String website;
    private LocalDateTime requestedAt;
    private WebsiteProfileStatus status;
    private WebsiteProfileFailureReason failureReason;
    private String summary;
    private String toneOfVoice;
    private String model;
    private String promptVersion;
    private LocalDateTime completedAt;

    private Builder() {}

    public Builder id(UUID id) {
      this.id = id;
      return this;
    }

    public Builder version(Long version) {
      this.version = version;
      return this;
    }

    public Builder employerId(UUID employerId) {
      this.employerId = employerId;
      return this;
    }

    public Builder website(String website) {
      this.website = website;
      return this;
    }

    public Builder requestedAt(LocalDateTime requestedAt) {
      this.requestedAt = requestedAt;
      return this;
    }

    public Builder status(WebsiteProfileStatus status) {
      this.status = status;
      return this;
    }

    public Builder failureReason(WebsiteProfileFailureReason failureReason) {
      this.failureReason = failureReason;
      return this;
    }

    public Builder summary(String summary) {
      this.summary = summary;
      return this;
    }

    public Builder toneOfVoice(String toneOfVoice) {
      this.toneOfVoice = toneOfVoice;
      return this;
    }

    public Builder model(String model) {
      this.model = model;
      return this;
    }

    public Builder promptVersion(String promptVersion) {
      this.promptVersion = promptVersion;
      return this;
    }

    public Builder completedAt(LocalDateTime completedAt) {
      this.completedAt = completedAt;
      return this;
    }

    public WebsiteProfile build() {
      Objects.requireNonNull(employerId, "employerId is required");
      Objects.requireNonNull(website, "website is required");
      Objects.requireNonNull(requestedAt, "requestedAt is required");
      Objects.requireNonNull(status, "status is required");
      return new WebsiteProfile(this);
    }
  }
}
