package eu.taldo.api.adapter.out.persistence.employer;

import static eu.taldo.api.testSupport.IdentityFactory.CREATOR_ID;
import static eu.taldo.api.testSupport.IdentityFactory.EMAIL_DOMAIN;
import static eu.taldo.api.testSupport.IdentityFactory.NOW;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.taldo.api.adapter.out.persistence.employer.mapper.EmployerJpaMapperImpl;
import eu.taldo.api.domain.employer.Employer;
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
    employer.linkOrganization(IdentityFactory.ORGANIZATION_ID, CREATOR_ID, NOW);

    adapter.save(employer);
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
    adapter.save(Employer.create(EMAIL_DOMAIN, CREATOR_ID, NOW));

    assertThrows(DataIntegrityViolationException.class, () -> employerJpaRepository.flush());
  }

  private void flushAndClear() {
    entityManager.flush();
    entityManager.clear();
  }
}
