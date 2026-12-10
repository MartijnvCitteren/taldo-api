package eu.taldo.api.adapter.out.persistence.identity;

import static eu.taldo.api.testSupport.IdentityFactory.EMAIL;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.taldo.api.adapter.out.persistence.employer.EmployerRepositoryAdapter;
import eu.taldo.api.adapter.out.persistence.employer.mapper.EmployerJpaMapperImpl;
import eu.taldo.api.adapter.out.persistence.identity.mapper.UserJpaMapperImpl;
import eu.taldo.api.domain.identity.valueobject.EmailAddress;
import eu.taldo.api.testSupport.IdentityFactory;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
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
@Import({
  UserRepositoryAdapter.class,
  UserJpaMapperImpl.class,
  EmployerRepositoryAdapter.class,
  EmployerJpaMapperImpl.class
})
class UserRepositoryAdapterTest {
  @Autowired private UserRepositoryAdapter adapter;
  @Autowired private EmployerRepositoryAdapter employerAdapter;
  @Autowired private UserJpaRepository userJpaRepository;
  @Autowired private TestEntityManager entityManager;

  private UUID employerId;

  @BeforeEach
  void setUp() {
    var employer = IdentityFactory.employer();
    employerAdapter.save(employer);
    employerId = employer.getId();
  }

  @Test
  @DisplayName("given a user, when saved and found by e-mail then every field round-trips")
  void givenUserWhenSavedAndFoundByEmailThenEveryFieldRoundTrips() {
    var user = IdentityFactory.owner(employerId);

    adapter.save(user);
    flushAndClear();
    var reloaded = adapter.findByEmail(new EmailAddress(EMAIL)).orElseThrow();

    assertEquals(user.getId(), reloaded.getId());
    assertEquals(user.getFirstName(), reloaded.getFirstName());
    assertEquals(user.getLastName(), reloaded.getLastName());
    assertEquals(user.getEmail(), reloaded.getEmail());
    assertEquals(user.getJobRole(), reloaded.getJobRole());
    assertEquals(employerId, reloaded.getEmployerId());
    assertEquals(user.getMembership(), reloaded.getMembership());
    assertEquals(user.getStatus(), reloaded.getStatus());
    assertEquals(user.getSubject(), reloaded.getSubject());
    assertEquals(user.isOrganizationMember(), reloaded.isOrganizationMember());
  }

  @Test
  @DisplayName(
      "given an owner marked as organization member, when saved again and found by subject then"
          + " the membership is stored")
  void givenOwnerMarkedAsOrganizationMemberWhenSavedAgainAndFoundBySubjectThenMembershipIsStored() {
    var user = IdentityFactory.owner(employerId);
    adapter.save(user);
    flushAndClear();
    user.markOrganizationMember(IdentityFactory.NOW);

    adapter.save(user);
    flushAndClear();

    var reloaded = adapter.findBySubject(user.getSubject()).orElseThrow();
    assertEquals(user, reloaded);
    assertTrue(reloaded.isOrganizationMember());
  }

  @Test
  @DisplayName("given an unknown subject, when found then empty")
  void givenUnknownSubjectWhenFoundThenEmpty() {
    adapter.save(IdentityFactory.owner(employerId));
    flushAndClear();

    assertTrue(adapter.findBySubject(UUID.randomUUID().toString()).isEmpty());
  }

  @Test
  @DisplayName("given a saved user, when another user with the same e-mail is saved then rejected")
  void givenSavedUserWhenAnotherUserWithSameEmailIsSavedThenRejected() {
    adapter.save(IdentityFactory.owner(employerId));
    flushAndClear();
    adapter.save(IdentityFactory.member(employerId));

    assertThrows(DataIntegrityViolationException.class, () -> userJpaRepository.flush());
  }

  @Test
  @DisplayName(
      "given a user of an employer that does not exist, when saved then the foreign key rejects it")
  void givenUserOfEmployerThatDoesNotExistWhenSavedThenTheForeignKeyRejectsIt() {
    adapter.save(IdentityFactory.owner(UUID.randomUUID()));

    assertThrows(DataIntegrityViolationException.class, () -> userJpaRepository.flush());
  }

  private void flushAndClear() {
    entityManager.flush();
    entityManager.clear();
  }
}
