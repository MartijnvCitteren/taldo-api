package eu.taldo.api.application.port.out.employer;

/**
 * Reads what an employer's website says about the employer. Taldo never fetches a website itself:
 * implementations let an AI provider's own web access do it, so no user-supplied URL is ever
 * requested from our network.
 *
 * <p>The text that comes back is untrusted: it is written from a page anyone can write, so the
 * caller screens it before it goes into another prompt.
 */
public interface WebsiteReader {

  /**
   * Reads the website and returns plain-text notes on what it says about the organisation, with a
   * few passages that show its tone.
   *
   * @return the notes, capped in length; never blank
   * @throws eu.taldo.api.application.exception.WebsiteUnreadableException when the website could
   *     not be found or read. Any other exception means the provider failed.
   */
  String readText(String website);
}
