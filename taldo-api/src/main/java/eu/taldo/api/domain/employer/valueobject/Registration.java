package eu.taldo.api.domain.employer.valueobject;

/**
 * The employer's official registration numbers, each optional.
 *
 * @param chamberOfCommerceNumber the 8-digit Dutch KVK number
 * @param vatNumber the EU VAT identification number
 */
public record Registration(String chamberOfCommerceNumber, String vatNumber) {

  /** Whether neither number is given: how a user clears the registration ({@code {}}). */
  public boolean isEmpty() {
    return chamberOfCommerceNumber == null && vatNumber == null;
  }
}
