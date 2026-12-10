package eu.taldo.api.adapter.in.rest.vacancy;

import eu.taldo.api.adapter.in.rest.EndpointNotImplementedException;
import eu.taldo.api.adapter.in.rest.authentication.AuthenticatedUser;
import eu.taldo.api.adapter.in.rest.vacancy.mapper.request.ListRequestMapper;
import eu.taldo.api.adapter.in.rest.vacancy.mapper.request.VacancyCoreRequestMapper;
import eu.taldo.api.adapter.in.rest.vacancy.mapper.request.VacancyDescriptionRequestMapper;
import eu.taldo.api.adapter.in.rest.vacancy.mapper.request.VacancyUpdateRequestMapper;
import eu.taldo.api.adapter.in.rest.vacancy.mapper.response.VacancyDescriptionResponseMapper;
import eu.taldo.api.adapter.in.rest.vacancy.mapper.response.VacancyResponseMapper;
import eu.taldo.api.adapter.in.rest.vacancy.validation.VacancyDescriptionContentValidator;
import eu.taldo.api.adapter.in.rest.vacancy.validation.VacancyUpdateRequestValidator;
import eu.taldo.api.application.port.in.vacancy.CreateVacancyUseCase;
import eu.taldo.api.application.port.in.vacancy.GetVacancyUseCase;
import eu.taldo.api.application.port.in.vacancy.ListVacanciesUseCase;
import eu.taldo.api.application.port.in.vacancy.ManualVacancyDescriptionUseCase;
import eu.taldo.api.application.port.in.vacancy.TransitionVacancyUseCase;
import eu.taldo.api.application.port.in.vacancy.UpdateVacancyUseCase;
import eu.taldo.api.domain.vacancy.valueobject.VacancyTransition;
import eu.taldo.api.vacancy.adapter.in.rest.VacancyApi;
import eu.taldo.api.vacancy.adapter.in.web.contract.VacancyCategory;
import eu.taldo.api.vacancy.adapter.in.web.contract.VacancyCoreRequest;
import eu.taldo.api.vacancy.adapter.in.web.contract.VacancyDescriptionRequest;
import eu.taldo.api.vacancy.adapter.in.web.contract.VacancyDescriptionResponse;
import eu.taldo.api.vacancy.adapter.in.web.contract.VacancyListResponse;
import eu.taldo.api.vacancy.adapter.in.web.contract.VacancyResponse;
import eu.taldo.api.vacancy.adapter.in.web.contract.VacancyStatus;
import eu.taldo.api.vacancy.adapter.in.web.contract.VacancyTransitionRequest;
import eu.taldo.api.vacancy.adapter.in.web.contract.VacancyUpdateRequest;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/**
 * Only {@link #createVacancy}, {@link #getVacancy}, {@link #listVacancies}, {@link
 * #manualVacancyDescription}, {@link #transitionVacancy} and {@link #updateVacancy} are wired up so
 * far; the description-generation operations live in {@code
 * VacancyDescriptionGenerationController}. The generated {@link VacancyApi} has no default methods
 * ({@code skipDefaultInterface}), so every other operation throws {@link
 * EndpointNotImplementedException}, which responds with 501 Not Implemented.
 */
@Log4j2
@RestController
@RequiredArgsConstructor
public class VacancyController implements VacancyApi {
  private final VacancyCoreRequestMapper coreRequestMapper;
  private final VacancyResponseMapper responseMapper;
  private final CreateVacancyUseCase createVacancyUseCase;
  private final VacancyDescriptionContentValidator descriptionContentValidator;
  private final VacancyDescriptionRequestMapper descriptionRequestMapper;
  private final VacancyDescriptionResponseMapper descriptionResponseMapper;
  private final ManualVacancyDescriptionUseCase manualVacancyDescriptionUseCase;
  private final VacancyUpdateRequestValidator updateRequestValidator;
  private final VacancyUpdateRequestMapper updateRequestMapper;
  private final UpdateVacancyUseCase updateVacancyUseCase;
  private final ListRequestMapper listRequestMapper;
  private final ListVacanciesUseCase listVacanciesUseCase;
  private final GetVacancyUseCase getVacancyUseCase;
  private final TransitionVacancyUseCase transitionVacancyUseCase;

  @Override
  public ResponseEntity<VacancyResponse> createVacancy(VacancyCoreRequest vacancyCoreRequest) {
    log.info("Received creation request: {}", vacancyCoreRequest);
    var createCoreVacancyCommand =
        coreRequestMapper.toCommand(
            AuthenticatedUser.actingUser().employerId(), vacancyCoreRequest);
    var coreVacancy = createVacancyUseCase.createCoreVacancy(createCoreVacancyCommand);
    var response = responseMapper.toVacancyResponse(coreVacancy);
    return ResponseEntity.status(HttpStatus.CREATED).body(response);
  }

  @Override
  public ResponseEntity<Void> deleteVacancy(UUID id) {
    throw new EndpointNotImplementedException("deleteVacancy");
  }

  @Override
  public ResponseEntity<VacancyResponse> getVacancy(UUID id) {
    var vacancy = getVacancyUseCase.getVacancy(AuthenticatedUser.actingUser().employerId(), id);
    return ResponseEntity.ok(responseMapper.toVacancyResponse(vacancy));
  }

  @Override
  public ResponseEntity<VacancyListResponse> listVacancies(
      @Nullable String jobTitle,
      @Nullable List<VacancyStatus> status,
      @Nullable List<VacancyCategory> category,
      @Nullable LocalDate createdFrom,
      @Nullable LocalDate createdTo,
      @Nullable Integer openDaysMin,
      @Nullable Integer openDaysMax,
      @Nullable String contactPersonName,
      String sortBy,
      String sortDir,
      @Nullable String cursor,
      Integer limit) {
    var command =
        listRequestMapper.toCommand(
            AuthenticatedUser.actingUser(),
            jobTitle,
            status,
            category,
            createdFrom,
            createdTo,
            openDaysMin,
            openDaysMax,
            contactPersonName,
            sortBy,
            sortDir,
            cursor,
            limit);
    var page = listVacanciesUseCase.listVacancies(command);
    return ResponseEntity.ok(responseMapper.toVacancyListResponse(page));
  }

  @Override
  public ResponseEntity<VacancyDescriptionResponse> manualVacancyDescription(
      UUID id, VacancyDescriptionRequest vacancyDescriptionRequest) {
    descriptionContentValidator.validate(vacancyDescriptionRequest);
    var command =
        descriptionRequestMapper.toCommand(
            AuthenticatedUser.actingUser().employerId(), id, vacancyDescriptionRequest);
    var vacancy = manualVacancyDescriptionUseCase.setManualDescription(command);
    var response = descriptionResponseMapper.toResponse(vacancy.getDescription());
    return ResponseEntity.status(HttpStatus.CREATED).body(response);
  }

  @Override
  public ResponseEntity<VacancyResponse> transitionVacancy(
      UUID id, VacancyTransitionRequest vacancyTransitionRequest) {
    var transition = VacancyTransition.valueOf(vacancyTransitionRequest.getAction().name());
    var vacancy =
        transitionVacancyUseCase.transitionVacancy(
            AuthenticatedUser.actingUser().employerId(), id, transition);
    return ResponseEntity.ok(responseMapper.toVacancyResponse(vacancy));
  }

  @Override
  public ResponseEntity<VacancyResponse> updateVacancy(
      UUID id, VacancyUpdateRequest vacancyUpdateRequest) {
    updateRequestValidator.validate(vacancyUpdateRequest);
    var command =
        updateRequestMapper.toCommand(
            AuthenticatedUser.actingUser().employerId(), id, vacancyUpdateRequest);
    var vacancy = updateVacancyUseCase.updateVacancy(command);
    return ResponseEntity.ok(responseMapper.toVacancyResponse(vacancy));
  }
}
