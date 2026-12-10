package eu.taldo.api.adapter.out.ai.mistral;

import java.util.Map;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * The versioned prompt for letting the AI provider read an employer's website, rendered from the
 * classpath templates under {@code prompt/website-reading/}. Versioned and changed like {@code
 * VacancyDescriptionPrompt}: a change bumps {@link #VERSION} and adds a changelog line to the
 * templates' header comment, which the model never sees.
 */
@Component
class WebsiteReadingPrompt {

  static final String VERSION = "website-reading/V1.0.0";

  /** What the model answers when it cannot find or open the website. */
  static final String UNREADABLE = "WEBSITE_UNREADABLE";

  private final PromptTemplate systemTemplate = load("system.st");
  private final PromptTemplate userTemplate = load("user.st");

  /**
   * Renders the instructions.
   *
   * @param canary a token unique to this call; seeing it in the output means the model leaked its
   *     instructions
   */
  String system(String canary) {
    return systemTemplate.render(Map.of("canary", canary, "unreadable", UNREADABLE)).strip();
  }

  String user(String website) {
    return userTemplate.render(Map.of("website", PromptDelimiters.strip(website))).strip();
  }

  private static PromptTemplate load(String fileName) {
    var resource = new ClassPathResource("prompt/website-reading/" + fileName);
    return PromptTemplate.builder().resource(resource).build();
  }
}
