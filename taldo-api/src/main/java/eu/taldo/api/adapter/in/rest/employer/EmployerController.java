package eu.taldo.api.adapter.in.rest.employer;

import eu.taldo.api.adapter.in.rest.authentication.AuthenticatedUser;
import eu.taldo.api.adapter.in.rest.employer.mapper.EmployerResponseMapper;
import eu.taldo.api.adapter.in.rest.employer.mapper.request.EmployerUpdateRequestMapper;
import eu.taldo.api.adapter.in.rest.employer.validation.EmployerUpdateRequestValidator;
import eu.taldo.api.application.port.in.employer.FindWebsiteProfileUseCase;
import eu.taldo.api.application.port.in.employer.GetEmployerUseCase;
import eu.taldo.api.application.port.in.employer.UpdateEmployerUseCase;
import eu.taldo.api.domain.employer.Employer;
import eu.taldo.api.employer.adapter.in.rest.EmployerApi;
import eu.taldo.api.employer.adapter.in.web.contract.EmployerResponse;
import eu.taldo.api.employer.adapter.in.web.contract.EmployerUpdateRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/**
 * The logged-in user's employer ({@code /employer}). The employer comes from the acting user, never
 * from the request, so a user only ever reaches their own. Both operations answer with the employer
 * and its website profile.
 */
@RestController
@RequiredArgsConstructor
public class EmployerController implements EmployerApi {
  private final GetEmployerUseCase getEmployerUseCase;
  private final UpdateEmployerUseCase updateEmployerUseCase;
  private final FindWebsiteProfileUseCase findWebsiteProfileUseCase;
  private final EmployerUpdateRequestValidator updateRequestValidator;
  private final EmployerUpdateRequestMapper updateRequestMapper;
  private final EmployerResponseMapper employerResponseMapper;

  @Override
  public ResponseEntity<EmployerResponse> getEmployer() {
    var employer = getEmployerUseCase.getEmployer(AuthenticatedUser.actingUser().employerId());
    return ResponseEntity.ok(toResponse(employer));
  }

  @Override
  public ResponseEntity<EmployerResponse> updateEmployer(
      EmployerUpdateRequest employerUpdateRequest) {
    updateRequestValidator.validate(employerUpdateRequest);
    var actingUser = AuthenticatedUser.actingUser();
    var command =
        updateRequestMapper.toCommand(
            actingUser.userId(), actingUser.employerId(), employerUpdateRequest);
    var employer = updateEmployerUseCase.updateEmployer(command);
    return ResponseEntity.ok(toResponse(employer));
  }

  private EmployerResponse toResponse(Employer employer) {
    var websiteProfile =
        findWebsiteProfileUseCase.findWebsiteProfile(employer.getId()).orElse(null);
    return employerResponseMapper.toResponse(employer, websiteProfile);
  }
}
