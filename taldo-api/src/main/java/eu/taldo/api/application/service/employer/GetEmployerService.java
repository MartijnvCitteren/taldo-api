package eu.taldo.api.application.service.employer;

import eu.taldo.api.application.port.in.employer.GetEmployerUseCase;
import eu.taldo.api.application.port.out.employer.EmployerRepository;
import eu.taldo.api.domain.employer.Employer;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class GetEmployerService implements GetEmployerUseCase {
  private final EmployerRepository employerRepository;

  @Override
  public Employer getEmployer(UUID employerId) {
    return employerRepository
        .findById(employerId)
        .orElseThrow(() -> new IllegalStateException("Employer " + employerId + " does not exist"));
  }
}
