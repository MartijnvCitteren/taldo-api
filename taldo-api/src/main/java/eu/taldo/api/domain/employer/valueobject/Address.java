package eu.taldo.api.domain.employer.valueobject;

/**
 * The employer's visiting address. The REST adapter has checked every part against the contract.
 *
 * @param region state, province or county; {@code null} for countries that do not use it
 * @param country ISO 3166-1 alpha-2 code
 */
public record Address(
    String street,
    String houseNumber,
    String postalCode,
    String city,
    String region,
    String country) {}
