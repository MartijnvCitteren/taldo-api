package eu.taldo.api.domain.identity.valueobject;

/**
 * A user's place in their employer. Derived when the user is created, never chosen: the first user
 * of an employer becomes its {@code OWNER}, everyone after that a {@code MEMBER}.
 */
public enum Membership {
  OWNER,
  MEMBER
}
