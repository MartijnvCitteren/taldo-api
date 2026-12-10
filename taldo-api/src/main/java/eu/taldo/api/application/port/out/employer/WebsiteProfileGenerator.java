package eu.taldo.api.application.port.out.employer;

/**
 * Writes a website profile with an AI model: what the employer does and how its website
 * communicates. Implementations wrap one provider and are the only place that knows it.
 *
 * <p>Implementations never throw for a failed profile: every failure comes back as a {@link
 * WebsiteProfileResult.Rejected}, so the caller can record it on the profile.
 */
public interface WebsiteProfileGenerator {

  /**
   * Writes the profile of one website.
   *
   * @param websiteText the screened plain text of the employer's home page
   */
  WebsiteProfileResult generate(String websiteText);
}
