package eu.taldo.api.adapter.out.ai.mistral;

import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.UUID;
import org.springframework.ai.chat.model.ChatResponse;

/**
 * Checks every Mistral adapter applies to a raw answer before it parses it, and the canary token
 * that makes leaked instructions visible.
 */
final class MistralResponses {

  private MistralResponses() {}

  /** A token unique to one call; seeing it in the output means the model leaked its prompt. */
  static String newCanary() {
    return "ref-" + UUID.randomUUID();
  }

  /**
   * The text of the answer, after checking it is there, does not contain the canary and names the
   * model version that wrote it.
   *
   * @throws InvalidModelOutputException naming what is wrong; never containing the answer itself
   */
  static String usableText(ChatResponse response, String canary) {
    var result = response == null ? null : response.getResult();
    if (result == null) {
      throw new InvalidModelOutputException("has no result");
    }
    var text = result.getOutput().getText();
    if (text == null || text.isBlank()) {
      throw new InvalidModelOutputException("is an empty message");
    }
    if (text.contains(canary)) {
      throw new InvalidModelOutputException("contains the canary token; the instructions leaked");
    }
    var model = response.getMetadata().getModel();
    if (model == null || model.isBlank()) {
      throw new InvalidModelOutputException("reports no model version");
    }
    return text;
  }

  /** A timeout surfaces as an I/O exception somewhere in the cause chain. */
  static boolean hasTimeoutCause(Throwable e) {
    for (Throwable cause = e; cause != null; cause = cause.getCause()) {
      if (cause instanceof HttpTimeoutException || cause instanceof SocketTimeoutException) {
        return true;
      }
    }
    return false;
  }
}
