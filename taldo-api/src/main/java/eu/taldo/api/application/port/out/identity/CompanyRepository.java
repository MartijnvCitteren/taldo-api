package eu.taldo.api.application.port.out.identity;

import eu.taldo.api.domain.company.Company;
import java.util.Optional;
import java.util.UUID;

public interface CompanyRepository {
  void save(Company company);

  /**
   * Finds the company an e-mail domain belongs to.
   *
   * @param emailDomain the e-mail domain in lower case
   */
  Optional<Company> findByEmailDomain(String emailDomain);

  Optional<Company> findById(UUID id);
}
