package eu.taldo.api.domain.employer.valueobject;

/** Where a website profile is in its life: {@code PENDING} ends once, in one of the other two. */
public enum WebsiteProfileStatus {
  PENDING,
  READY,
  FAILED
}
