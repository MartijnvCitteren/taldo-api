package eu.taldo.api.adapter.out.ai.mistral;

import eu.taldo.api.application.exception.WebsiteUnreadableException;
import eu.taldo.api.application.port.out.employer.WebsiteReader;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

/**
 * Lets Mistral read an employer's website with its built-in {@code web_search} tool, through the
 * Conversations API. Taldo itself never requests the URL: Mistral fetches it from its own
 * infrastructure, so a URL that points into our network reaches nothing of ours.
 *
 * <p>The answer is checked before anything uses it:
 *
 * <ul>
 *   <li>at least one source the tool returned lies on the website's own domain, so the notes come
 *       from that website and not from the model's memory or another site;
 *   <li>it is not the {@link WebsiteReadingPrompt#UNREADABLE} answer and does not contain the
 *       per-call canary token;
 *   <li>control and invisible format characters are removed, and the length is capped at {@value
 *       #MAX_TEXT_LENGTH} characters.
 * </ul>
 *
 * <p>The notes are still untrusted (the model read them from a page anyone can write); the caller
 * screens them. A provider failure (4xx, 5xx, timeout) is not retried and propagates. Nothing here
 * logs the notes.
 */
@Log4j2
@RequiredArgsConstructor
public class MistralWebsiteReader implements WebsiteReader {

  /** About 1,000 tokens: enough for what a home page says, and a cap on what follows. */
  static final int MAX_TEXT_LENGTH = 4_000;

  static final String CONVERSATIONS = "/v1/conversations";

  /** Deterministic: the notes restate the website, nothing to be creative about. */
  private static final double TEMPERATURE = 0.0;

  private static final int MAX_TOKENS = 1_500;

  private static final Pattern INVISIBLE_CHARACTERS =
      Pattern.compile("[\\p{Cc}\\p{Cf}&&[^\\n\\t]]+");

  private final RestClient restClient;
  private final WebsiteReadingPrompt prompt;
  private final String model;

  @Override
  public String readText(String website) {
    var canary = MistralResponses.newCanary();
    var response = callMistral(website, canary);

    var texts = new ArrayList<String>();
    var sources = new ArrayList<String>();
    collectMessages(response, texts, sources);
    requireSourceOnWebsite(website, sources);
    return validateNotes(String.join("\n", texts), canary);
  }

  private MistralConversation.Response callMistral(String website, String canary) {
    var request =
        new MistralConversation.Request(
            model,
            prompt.system(canary),
            prompt.user(website),
            List.of(new MistralConversation.Tool("web_search")),
            new MistralConversation.CompletionArgs(TEMPERATURE, MAX_TOKENS),
            false,
            false);
    var response =
        restClient
            .post()
            .uri(CONVERSATIONS)
            .body(request)
            .retrieve()
            .body(MistralConversation.Response.class);
    if (response == null || response.outputs() == null) {
      throw new WebsiteUnreadableException("Mistral answered without outputs");
    }
    return response;
  }

  /** Splits the message outputs into their text and the URLs of the sources the tool returned. */
  private static void collectMessages(
      MistralConversation.Response response, List<String> texts, List<String> sources) {
    response.outputs().stream()
        .filter(output -> "message.output".equals(output.type()))
        .map(MistralConversation.Output::content)
        .filter(Objects::nonNull)
        .forEach(content -> collectContent(content, texts, sources));
  }

  private static void collectContent(JsonNode content, List<String> texts, List<String> sources) {
    if (content.isString()) {
      texts.add(content.asString());
      return;
    }
    for (JsonNode chunk : content) {
      switch (chunk.path("type").asString()) {
        case "text" -> texts.add(chunk.path("text").asString());
        case "tool_reference" -> sources.add(chunk.path("url").asString());
        default -> {
          // Other chunk types (e.g. thinking) carry nothing the profile needs.
        }
      }
    }
  }

  /**
   * At least one source must be on the website's domain or a subdomain of it ({@code www.} is
   * ignored on both sides), else the notes are not about this website.
   */
  private static void requireSourceOnWebsite(String website, List<String> sources) {
    var domain = domainOf(website);
    boolean readFromWebsite =
        sources.stream()
            .map(MistralWebsiteReader::domainOf)
            .anyMatch(source -> source.equals(domain) || source.endsWith("." + domain));
    if (domain.isEmpty() || !readFromWebsite) {
      throw new WebsiteUnreadableException("no source on the website's own domain");
    }
  }

  private static String domainOf(String url) {
    try {
      var host = URI.create(url).getHost();
      if (host == null) {
        return "";
      }
      var lowerCase = host.toLowerCase(Locale.ROOT);
      return lowerCase.startsWith("www.") ? lowerCase.substring(4) : lowerCase;
    } catch (IllegalArgumentException e) {
      return "";
    }
  }

  private static String validateNotes(String text, String canary) {
    var notes = INVISIBLE_CHARACTERS.matcher(text).replaceAll(" ").strip();
    if (notes.isEmpty() || notes.contains(WebsiteReadingPrompt.UNREADABLE)) {
      throw new WebsiteUnreadableException("Mistral could not read the website");
    }
    if (notes.contains(canary)) {
      log.warn("Website notes contain the canary token; the instructions leaked");
      throw new WebsiteUnreadableException("the answer leaked the instructions");
    }
    return notes.length() > MAX_TEXT_LENGTH ? notes.substring(0, MAX_TEXT_LENGTH) : notes;
  }
}
