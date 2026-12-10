package eu.taldo.api.application.service.employer;

import eu.taldo.api.application.exception.WebsiteProfileReplacedException;
import eu.taldo.api.application.exception.WebsiteUnreadableException;
import eu.taldo.api.application.port.in.employer.CompleteWebsiteProfileUseCase;
import eu.taldo.api.application.port.out.employer.PromptInjectionDetector;
import eu.taldo.api.application.port.out.employer.WebsiteProfileGenerator;
import eu.taldo.api.application.port.out.employer.WebsiteProfileRepository;
import eu.taldo.api.application.port.out.employer.WebsiteProfileResult;
import eu.taldo.api.application.port.out.employer.WebsiteReader;
import eu.taldo.api.domain.employer.WebsiteProfile;
import eu.taldo.api.domain.employer.valueobject.WebsiteProfileFailureReason;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;

/**
 * Makes the profile of a {@code PENDING} website profile in three steps: let the AI provider read
 * the website into plain-text notes, screen those notes for instructions aimed at an AI, and only
 * when they are clean let a model without web access write the profile. A website is written by
 * anyone, so its text is never trusted: a suspicious page fails the profile without ever reaching
 * the model that writes it (fail closed, also when the screening itself fails).
 *
 * <p>Deliberately not {@code @Transactional}: it runs on a background thread after the requesting
 * transaction committed, and loading and saving are each their own short transaction, so no
 * database connection is held while waiting on the website and the AI provider.
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class CompleteWebsiteProfileService implements CompleteWebsiteProfileUseCase {
  private final WebsiteProfileRepository websiteProfileRepository;
  private final WebsiteReader websiteReader;
  private final PromptInjectionDetector promptInjectionDetector;
  private final WebsiteProfileGenerator websiteProfileGenerator;
  private final Clock clock;

  @Override
  public void complete(UUID profileId) {
    var stored = websiteProfileRepository.findById(profileId);
    if (stored.isEmpty()) {
      log.info("Website profile {} was replaced before it was started", profileId);
      return;
    }
    var profile = stored.get();

    var result = profileWebsite(profile);
    recordResult(profile, result);
    saveUnlessReplaced(profile);
  }

  private WebsiteProfileResult profileWebsite(WebsiteProfile profile) {
    try {
      var websiteText = websiteReader.readText(profile.getWebsite());
      return screenAndGenerate(profile, websiteText);
    } catch (WebsiteUnreadableException e) {
      log.warn("Website of profile {} is unreadable: {}", profile.getId(), e.getMessage());
      return rejected(WebsiteProfileFailureReason.WEBSITE_UNREADABLE);
    } catch (RuntimeException e) {
      // The provider failed while reading the website. Recording it beats a profile that stays
      // PENDING until it times out.
      log.error("Website profile {} failed in the AI provider", profile.getId(), e);
      return rejected(WebsiteProfileFailureReason.PROVIDER_ERROR);
    }
  }

  private WebsiteProfileResult screenAndGenerate(WebsiteProfile profile, String websiteText) {
    return switch (promptInjectionDetector.screen(websiteText)) {
      case CLEAN -> websiteProfileGenerator.generate(websiteText);
      case INJECTION_SUSPECTED -> {
        log.warn(
            "Website of employer {} contains instructions aimed at an AI; profile {} is not made",
            profile.getEmployerId(),
            profile.getId());
        yield rejected(WebsiteProfileFailureReason.INJECTION_SUSPECTED);
      }
      case NOT_SCREENED -> rejected(WebsiteProfileFailureReason.INJECTION_SUSPECTED);
    };
  }

  private void recordResult(WebsiteProfile profile, WebsiteProfileResult result) {
    var now = LocalDateTime.now(clock);
    switch (result) {
      case WebsiteProfileResult.Profiled(
              var summary,
              var toneOfVoice,
              var model,
              var promptVersion) ->
          profile.complete(summary, toneOfVoice, model, promptVersion, now);
      case WebsiteProfileResult.Rejected(var reason) -> profile.fail(reason, now);
    }
  }

  /** A website changed while its profile was made is not an error: the newer profile wins. */
  private void saveUnlessReplaced(WebsiteProfile profile) {
    try {
      websiteProfileRepository.save(profile);
      log.info("Website profile is completed: {}", profile);
    } catch (WebsiteProfileReplacedException e) {
      log.info("Website profile {} was replaced while it was made; dropped", profile.getId());
    }
  }

  private static WebsiteProfileResult rejected(WebsiteProfileFailureReason reason) {
    return new WebsiteProfileResult.Rejected(reason);
  }
}
