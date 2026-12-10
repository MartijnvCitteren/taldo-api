package eu.taldo.api.domain.employer.valueobject;

/**
 * Why no website profile could be made. Kept for monitoring and support; the API only reports
 * {@code FAILED}.
 */
public enum WebsiteProfileFailureReason {
  /** The AI provider could not find or read the website. */
  WEBSITE_UNREADABLE,
  /** The screening found text aimed at an AI model in the website, or could not screen it. */
  INJECTION_SUSPECTED,
  /** The model found that the website does not describe an organisation. */
  CONTENT_REJECTED,
  /** The AI provider failed, also after its retries. */
  PROVIDER_ERROR,
  /** The model's answer broke the output rules. */
  INVALID_OUTPUT,
  /** The profile stayed {@code PENDING} past its deadline: the work on it was lost. */
  TIMEOUT
}
