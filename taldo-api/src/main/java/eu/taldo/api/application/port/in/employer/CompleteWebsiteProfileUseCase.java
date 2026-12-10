package eu.taldo.api.application.port.in.employer;

import java.util.UUID;

public interface CompleteWebsiteProfileUseCase {

  /**
   * Reads the website of a {@code PENDING} profile, screens and summarises it and records the
   * outcome. Does nothing when the profile was replaced in the meantime.
   */
  void complete(UUID profileId);
}
