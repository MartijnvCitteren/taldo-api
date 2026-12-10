package eu.taldo.api.testSupport;

import static eu.taldo.api.testSupport.KeycloakStub.accessToken;
import static io.restassured.RestAssured.given;

import io.restassured.specification.RequestSpecification;

/**
 * The accounts of the seeded employers {@code acme.nl} and {@code initech.nl} ({@code
 * sql/identity-acme.sql}) and requests sent as them, with an access token signed by the stub realm
 * ({@link KeycloakStub}).
 */
public final class SeededAccounts {
  public static final String SEED = "/sql/identity-acme.sql";

  /** Anna de Vries, founder and owner of Acme: an active user with access to employer data. */
  public static final String OWNER_SUBJECT = "5b9c3f0e-0000-4000-8000-00000000a003";

  /** Piet Jansen, a colleague who waits for the owner's approval: no access to employer data. */
  public static final String PENDING_MEMBER_SUBJECT = "5b9c3f0e-0000-4000-8000-00000000a005";

  /** Sanne Bakker, an active member of Acme: reads the employer, but is not its admin. */
  public static final String ACTIVE_MEMBER_SUBJECT = "5b9c3f0e-0000-4000-8000-00000000a007";

  /** Bram Visser, founder and owner of Initech: an active user of another employer than Acme. */
  public static final String INITECH_OWNER_SUBJECT = "5b9c3f0e-0000-4000-8000-00000000b003";

  private SeededAccounts() {}

  /** A request sent as Acme's owner. */
  public static RequestSpecification asAcmeOwner() {
    return given().auth().oauth2(accessToken(OWNER_SUBJECT));
  }

  /** A request sent as an active member of Acme who is not its admin. */
  public static RequestSpecification asAcmeMember() {
    return given().auth().oauth2(accessToken(ACTIVE_MEMBER_SUBJECT));
  }

  /** A request sent as Initech's owner. */
  public static RequestSpecification asInitechOwner() {
    return given().auth().oauth2(accessToken(INITECH_OWNER_SUBJECT));
  }
}
