package eu.taldo.api.adapter.in.rest.identity;

import eu.taldo.api.adapter.in.rest.EndpointNotImplementedException;
import eu.taldo.api.adapter.in.rest.authentication.AuthenticatedUser;
import eu.taldo.api.adapter.in.rest.identity.mapper.response.EmployerResponseMapper;
import eu.taldo.api.application.port.in.identity.GetCompanyUseCase;
import eu.taldo.api.employer.adapter.in.rest.EmployerApi;
import eu.taldo.api.employer.adapter.in.web.contract.EmployerResponse;
import eu.taldo.api.employer.adapter.in.web.contract.EmployerUpdateRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/**
 * The logged-in user's employer ({@code /employer}): what the code still calls the {@code Company}.
 * The employer comes from the acting user, never from the request, so a user only ever reaches
 * their own. {@link #updateEmployer} is not built yet and responds with 501 Not Implemented.
 */
@RestController
@RequiredArgsConstructor
public class EmployerController implements EmployerApi {
  private final GetCompanyUseCase getCompanyUseCase;
  private final EmployerResponseMapper employerResponseMapper;

  @Override
  public ResponseEntity<EmployerResponse> getEmployer() {
    var company = getCompanyUseCase.getCompany(AuthenticatedUser.actingUser().companyId());
    return ResponseEntity.ok(employerResponseMapper.toResponse(company));
  }

  @Override
  public ResponseEntity<EmployerResponse> updateEmployer(
      EmployerUpdateRequest employerUpdateRequest) {
    throw new EndpointNotImplementedException("updateEmployer");
  }
}
