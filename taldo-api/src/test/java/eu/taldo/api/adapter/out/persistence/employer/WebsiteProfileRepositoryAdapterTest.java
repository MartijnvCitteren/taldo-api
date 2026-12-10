package eu.taldo.api.adapter.out.persistence.employer;

import static eu.taldo.api.testSupport.IdentityFactory.NOW;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.taldo.api.adapter.out.persistence.employer.mapper.EmployerJpaMapperImpl;
import eu.taldo.api.adapter.out.persistence.employer.mapper.WebsiteProfileJpaMapperImpl;
import eu.taldo.api.application.exception.WebsiteProfileReplacedException;
import eu.taldo.api.domain.employer.Employer;
import eu.taldo.api.domain.employer.WebsiteProfile;
import eu.taldo.api.domain.employer.valueobject.WebsiteProfileStatus;
import eu.taldo.api.testSupport.IdentityFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
@DataJpaTest
@Import({
  WebsiteProfileRepositoryAdapter.class,
  WebsiteProfileJpaMapperImpl.class,
  EmployerRepositoryAdapter.class,
  EmployerJpaMapperImpl.class
})
class WebsiteProfileRepositoryAdapterTest {
  private static final String WEBSITE = "https://www.acme.nl";

  @Autowired private WebsiteProfileRepositoryAdapter adapter;
  @Autowired private EmployerRepositoryAdapter employerAdapter;
  @Autowired private TestEntityManager entityManager;

  private Employer employer;

  @BeforeEach
  void saveEmployer() {
    employer = IdentityFactory.employer();
    employerAdapter.save(employer);
  }

  @Test
  @DisplayName("given a completed profile, when found by employer then every field round-trips")
  void givenCompletedProfileWhenFoundByEmployerThenEveryFieldRoundTrips() {
    var profile = WebsiteProfile.request(employer.getId(), WEBSITE, NOW);
    adapter.save(profile);
    flushAndClear();
    var pending = adapter.findById(profile.getId()).orElseThrow();
    pending.complete(
        "We deliver.", "Informal.", "mistral-small-2506", "website-profile/V1.0.0", NOW);

    adapter.save(pending);
    flushAndClear();
    var result = adapter.findByEmployerId(employer.getId()).orElseThrow();

    assertEquals(profile.getId(), result.getId());
    assertEquals(employer.getId(), result.getEmployerId());
    assertEquals(WEBSITE, result.getWebsite());
    assertEquals(WebsiteProfileStatus.READY, result.getStatus());
    assertEquals(pending.getSummary(), result.getSummary());
    assertEquals(pending.getToneOfVoice(), result.getToneOfVoice());
    assertEquals(pending.getModel(), result.getModel());
    assertEquals(pending.getPromptVersion(), result.getPromptVersion());
  }

  @Test
  @DisplayName(
      "given a profile, when deleted and a new one saved in the same transaction then only the new"
          + " one exists")
  void givenProfileWhenDeletedAndNewSavedThenOnlyNewExists() {
    adapter.save(WebsiteProfile.request(employer.getId(), WEBSITE, NOW));
    var replacement = WebsiteProfile.request(employer.getId(), "https://www.acme.com", NOW);

    adapter.deleteByEmployerId(employer.getId());
    adapter.save(replacement);
    flushAndClear();

    assertEquals(
        replacement.getId(), adapter.findByEmployerId(employer.getId()).orElseThrow().getId());
  }

  @Test
  @DisplayName(
      "given a loaded profile that was replaced meanwhile, when its result is saved then rejected")
  void givenLoadedProfileReplacedMeanwhileWhenSavedThenRejected() {
    var profile = WebsiteProfile.request(employer.getId(), WEBSITE, NOW);
    adapter.save(profile);
    flushAndClear();
    var loaded = adapter.findById(profile.getId()).orElseThrow();
    adapter.deleteByEmployerId(employer.getId());
    adapter.save(WebsiteProfile.request(employer.getId(), "https://www.acme.com", NOW));
    flushAndClear();
    loaded.complete("We deliver.", "Informal.", "model", "version", NOW);

    assertThrows(WebsiteProfileReplacedException.class, () -> adapter.save(loaded));
  }

  @Test
  @DisplayName("given no profile, when found by employer then empty")
  void givenNoProfileWhenFoundByEmployerThenEmpty() {
    assertTrue(adapter.findByEmployerId(employer.getId()).isEmpty());
  }

  private void flushAndClear() {
    entityManager.flush();
    entityManager.clear();
  }
}
