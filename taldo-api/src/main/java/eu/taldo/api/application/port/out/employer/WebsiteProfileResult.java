package eu.taldo.api.application.port.out.employer;

import eu.taldo.api.domain.employer.valueobject.WebsiteProfileFailureReason;

/** Outcome of one {@link WebsiteProfileGenerator#generate} call: a profile or a rejection. */
public sealed interface WebsiteProfileResult
    permits WebsiteProfileResult.Profiled, WebsiteProfileResult.Rejected {

  /**
   * The model wrote a profile.
   *
   * @param model the model version that wrote it, as reported by the provider
   * @param promptVersion the prompt template version used
   */
  record Profiled(String summary, String toneOfVoice, String model, String promptVersion)
      implements WebsiteProfileResult {}

  /** No profile was written, for the given reason. */
  record Rejected(WebsiteProfileFailureReason reason) implements WebsiteProfileResult {}
}
