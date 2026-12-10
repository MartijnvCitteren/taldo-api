package eu.taldo.api.application.port.out.employer;

import eu.taldo.api.domain.employer.Employer;
import java.util.Optional;
import java.util.UUID;

public interface EmployerRepository {
  void save(Employer employer);

  /**
   * Finds the employer an e-mail domain belongs to.
   *
   * @param emailDomain the e-mail domain in lower case
   */
  Optional<Employer> findByEmailDomain(String emailDomain);

  Optional<Employer> findById(UUID id);
}
