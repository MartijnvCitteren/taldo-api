package eu.taldo.api.application.service.employer;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import eu.taldo.api.application.port.out.employer.EmployerRepository;
import eu.taldo.api.testSupport.IdentityFactory;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GetEmployerServiceTest {

  @Mock private EmployerRepository employerRepository;

  @InjectMocks private GetEmployerService service;

  @Test
  @DisplayName("given an employer that does not exist, when getting it then it fails")
  void givenEmployerThatDoesNotExistWhenGettingItThenItFails() {
    var employerId = IdentityFactory.employer().getId();
    when(employerRepository.findById(employerId)).thenReturn(Optional.empty());

    assertThrows(IllegalStateException.class, () -> service.getEmployer(employerId));
  }
}
