package eu.taldo.api.application.exception;

import eu.taldo.api.application.port.out.employer.WebsiteReader;
import eu.taldo.api.shared.exception.BaseException;

/**
 * Thrown by {@link WebsiteReader} when the website could not be found or read, or the answer does
 * not show it was read. Retrying at once rarely helps; the user can send the website again later.
 */
public class WebsiteUnreadableException extends BaseException {

  /**
   * Creates the exception.
   *
   * @param problem what went wrong; never contains the website's content
   */
  public WebsiteUnreadableException(String problem) {
    super("Website unreadable: " + problem);
  }
}
