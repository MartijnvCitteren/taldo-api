package eu.taldo.api.domain.employer.valueobject;

/** The employer's own web pages, each optional. */
public record Links(String website, String linkedIn, String instagram, String facebook) {

  /** Whether no link is given: how a user clears the links ({@code {}}). */
  public boolean isEmpty() {
    return website == null && linkedIn == null && instagram == null && facebook == null;
  }
}
