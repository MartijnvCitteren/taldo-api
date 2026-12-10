package eu.taldo.api.adapter.out.persistence.employer;

import static eu.taldo.api.testSupport.IdentityFactory.CREATOR_ID;
import static eu.taldo.api.testSupport.IdentityFactory.EMAIL_DOMAIN;
import static eu.taldo.api.testSupport.IdentityFactory.NOW;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.taldo.api.adapter.out.persistence.employer.mapper.EmployerJpaMapperImpl;
import eu.taldo.api.application.exception.EmployerModifiedConcurrentlyException;
import eu.taldo.api.domain.employer.Employer;
import eu.taldo.api.domain.employer.valueobject.Address;
import eu.taldo.api.domain.employer.valueobject.EmployerChanges;
import eu.taldo.api.domain.employer.valueobject.Links;
import eu.taldo.api.domain.employer.valueobject.Registration;
import eu.taldo.api.testSupport.IdentityFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
@DataJpaTest
@Import({EmployerRepositoryAdapter.class, EmployerJpaMapperImpl.class})
class EmployerRepositoryAdapterTest {

  @Autowired private EmployerRepositoryAdapter adapter;
  @Autowired private EmployerJpaRepository employerJpaRepository;
  @Autowired private TestEntityManager entityManager;

  @Test
  @DisplayName("given a saved employer, when found by e-mail domain then every field round-trips")
  void givenSavedEmployerWhenFoundByEmailDomainThenEveryFieldRoundTrips() {
    var employer = IdentityFactory.employer();

    adapter.save(employer);
    flushAndClear();
    var reloaded = adapter.findByEmailDomain(EMAIL_DOMAIN).orElseThrow();

    assertEquals(employer.getId(), reloaded.getId());
    assertEquals(employer.getName(), reloaded.getName());
    assertEquals(employer.getEmailDomain(), reloaded.getEmailDomain());
    assertEquals(employer.getLastModifiedBy(), reloaded.getLastModifiedBy());
    assertEquals(employer.getOrganizationId(), reloaded.getOrganizationId());
  }

  @Test
  @DisplayName(
      "given an employer linked to its organization, when saved again and found by id then the link"
          + " is stored")
  void givenEmployerLinkedToOrganizationWhenSavedAgainAndFoundByIdThenLinkIsStored() {
    var employer = IdentityFactory.employer();
    adapter.save(employer);
    flushAndClear();
    var loaded = adapter.findById(employer.getId()).orElseThrow();
    loaded.linkOrganization(IdentityFactory.ORGANIZATION_ID, CREATOR_ID, NOW);

    adapter.save(loaded);
    flushAndClear();

    assertEquals(
        IdentityFactory.ORGANIZATION_ID,
        adapter.findById(employer.getId()).orElseThrow().getOrganizationId());
  }

  @Test
  @DisplayName(
      "given two employers not linked to an organization yet, when saved then both are stored")
  void givenTwoEmployersNotLinkedYetWhenSavedThenBothAreStored() {
    adapter.save(IdentityFactory.employer());
    adapter.save(Employer.create("globex.com", CREATOR_ID, NOW));
    flushAndClear();

    assertEquals(2, employerJpaRepository.count());
  }

  @Test
  @DisplayName("given an unknown e-mail domain, when found then empty")
  void givenUnknownEmailDomainWhenFoundThenEmpty() {
    assertTrue(adapter.findByEmailDomain("unknown.nl").isEmpty());
  }

  @Test
  @DisplayName(
      "given an employer for a domain, when a second employer for the same domain is saved then"
          + " rejected")
  void givenEmployerForDomainWhenSecondEmployerForSameDomainIsSavedThenRejected() {
    adapter.save(IdentityFactory.employer());
    flushAndClear();
    var sameDomain = Employer.create(EMAIL_DOMAIN, CREATOR_ID, NOW);

    assertThrows(DataIntegrityViolationException.class, () -> adapter.save(sameDomain));
  }

  @Test
  @DisplayName(
      "given a changed employer, when saved and found then the description, address,"
          + " registration and links round-trip")
  void givenChangedEmployerWhenSavedAndFoundThenNewFieldsRoundTrip() {
    var employer = IdentityFactory.employer();
    adapter.save(employer);
    flushAndClear();
    var loaded = adapter.findById(employer.getId()).orElseThrow();
    var changes =
        new EmployerChanges(
            "Acme Logistics B.V.",
            "We deliver.",
            new Address("Ringbaan-West", "240A", "5038 KE", "Tilburg", null, "NL"),
            new Registration("12345678", "NL123456789B01"),
            new Links("https://www.acme.nl", null, null, null));
    loaded.change(changes, CREATOR_ID, NOW.plusDays(1));

    adapter.save(loaded);
    flushAndClear();
    var result = adapter.findById(employer.getId()).orElseThrow();

    assertEquals(changes.name(), result.getName());
    assertEquals(changes.description(), result.getDescription());
    assertEquals(changes.address(), result.getAddress());
    assertEquals(changes.registration(), result.getRegistration());
    assertEquals(changes.links(), result.getLinks());
  }

  @Test
  @DisplayName(
      "given two copies of an employer, when the second is saved after the first then it is"
          + " rejected as modified concurrently")
  void givenTwoCopiesWhenSecondSavedAfterFirstThenModifiedConcurrently() {
    var employer = IdentityFactory.employer();
    adapter.save(employer);
    flushAndClear();
    var first = adapter.findById(employer.getId()).orElseThrow();
    var second = adapter.findById(employer.getId()).orElseThrow();
    first.change(new EmployerChanges("Acme B.V.", null, null, null, null), CREATOR_ID, NOW);
    adapter.save(first);
    flushAndClear();
    second.change(new EmployerChanges("Acme N.V.", null, null, null, null), CREATOR_ID, NOW);

    assertThrows(EmployerModifiedConcurrentlyException.class, () -> adapter.save(second));
  }

  private void flushAndClear() {
    entityManager.flush();
    entityManager.clear();
  }
}
