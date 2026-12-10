package eu.taldo.api.adapter.out.ai.mistral;

import eu.taldo.api.domain.vacancy.generation.valueobject.GenerationInput;
import eu.taldo.api.domain.vacancy.valueobject.Language;
import java.util.Map;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * The versioned prompt for drafting a vacancy description, rendered from the classpath templates
 * under {@code prompt/vacancy-description/}. A prompt change is a reviewed PR, never a runtime
 * setting: it bumps {@link #VERSION} (major.minor.patch) and adds a changelog line to the header
 * comment of the templates, so the files themselves keep the trail of what changed. The header is a
 * template comment, removed when rendering, so the model never sees it. Every generation records
 * the version it used.
 *
 * <p>The user's answers go into the user message only, each wrapped in fixed delimiters that the
 * system prompt declares to be data ({@link PromptDelimiters}).
 */
@Component
class VacancyDescriptionPrompt {

  static final String VERSION = "vacancy-description/V1.0.0";

  private final PromptTemplate systemTemplate = load("system.st");
  private final PromptTemplate userTemplate = load("user.st");

  /**
   * @param canary a token unique to this call; seeing it in the output means the model leaked its
   *     instructions
   */
  String system(Language language, String canary) {
    return systemTemplate
        .render(Map.of("language", languageName(language), "canary", canary))
        .strip();
  }

  String user(GenerationInput input) {
    return userTemplate
        .render(
            Map.of(
                "jobTitle", PromptDelimiters.strip(input.jobTitle()),
                "mostImportantTasks", PromptDelimiters.strip(input.mostImportantTasks()),
                "team", PromptDelimiters.strip(input.team()),
                "whyNiceJob", PromptDelimiters.strip(input.whyNiceJob())))
        .strip();
  }

  private static String languageName(Language language) {
    return switch (language) {
      case NL -> "Dutch";
      case EN -> "English";
      case DE -> "German";
      case FR -> "French";
    };
  }

  private static PromptTemplate load(String fileName) {
    var resource = new ClassPathResource("prompt/vacancy-description/" + fileName);
    return PromptTemplate.builder().resource(resource).build();
  }
}
