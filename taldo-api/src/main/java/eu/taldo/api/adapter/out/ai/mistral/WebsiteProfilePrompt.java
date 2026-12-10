package eu.taldo.api.adapter.out.ai.mistral;

import java.util.Map;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * The versioned prompt for writing a website profile, rendered from the classpath templates under
 * {@code prompt/website-profile/}. Versioned and changed like {@code VacancyDescriptionPrompt}: a
 * change bumps {@link #VERSION} and adds a changelog line to the templates' header comment, which
 * the model never sees. Every profile records the version it used.
 */
@Component
class WebsiteProfilePrompt {

  static final String VERSION = "website-profile/V1.0.0";

  private final PromptTemplate systemTemplate = load("system.st");
  private final PromptTemplate userTemplate = load("user.st");

  /**
   * @param canary a token unique to this call; seeing it in the output means the model leaked its
   *     instructions
   */
  String system(String canary) {
    return systemTemplate.render(Map.of("canary", canary)).strip();
  }

  String user(String websiteText) {
    return userTemplate.render(Map.of("websiteText", PromptDelimiters.strip(websiteText))).strip();
  }

  private static PromptTemplate load(String fileName) {
    var resource = new ClassPathResource("prompt/website-profile/" + fileName);
    return PromptTemplate.builder().resource(resource).build();
  }
}
