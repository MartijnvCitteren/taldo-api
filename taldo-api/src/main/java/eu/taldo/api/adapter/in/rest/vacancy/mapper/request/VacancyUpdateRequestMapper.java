package eu.taldo.api.adapter.in.rest.vacancy.mapper.request;

import eu.taldo.api.application.port.in.vacancy.command.UpdateVacancyCommand;
import eu.taldo.api.domain.identity.valueobject.EmailAddress;
import eu.taldo.api.domain.vacancy.valueobject.HoursPerWeek;
import eu.taldo.api.domain.vacancy.valueobject.PhoneNumber;
import eu.taldo.api.domain.vacancy.valueobject.VacancyDescription;
import eu.taldo.api.vacancy.adapter.in.web.contract.CurrencyCode;
import eu.taldo.api.vacancy.adapter.in.web.contract.VacancyDescriptionRequest;
import eu.taldo.api.vacancy.adapter.in.web.contract.VacancyUpdateRequest;
import java.util.Currency;
import java.util.UUID;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

/**
 * Maps a change of a vacancy to an {@link UpdateVacancyCommand}. A section the request leaves out
 * stays {@code null} in the command, so the vacancy keeps it.
 */
@Mapper(
    componentModel = "spring",
    injectionStrategy = InjectionStrategy.CONSTRUCTOR,
    uses = {VacancyCategoryMapper.class, VacancyLocationMapper.class, WorkplaceTypeMapper.class},
    unmappedSourcePolicy = ReportingPolicy.IGNORE,
    unmappedTargetPolicy = ReportingPolicy.WARN)
public interface VacancyUpdateRequestMapper {

  @Mapping(target = "employerId", source = "employerId")
  @Mapping(target = "vacancyId", source = "id")
  @Mapping(target = "hoursPerWeek", source = "request")
  UpdateVacancyCommand toCommand(UUID employerId, UUID id, VacancyUpdateRequest request);

  /** Text the user sent is a {@code MANUAL} description, also when it started as an AI draft. */
  @Mapping(target = "source", constant = "MANUAL")
  VacancyDescription toDescription(VacancyDescriptionRequest description);

  /** The validator lets minimum and maximum through only together. */
  default HoursPerWeek toHoursPerWeek(VacancyUpdateRequest request) {
    if (request.getMinHoursPerWeek() == null) {
      return null;
    }
    return new HoursPerWeek(request.getMinHoursPerWeek(), request.getMaxHoursPerWeek());
  }

  default PhoneNumber toPhoneNumber(String phone) {
    return phone == null ? null : new PhoneNumber(phone);
  }

  default EmailAddress toEmailAddress(String email) {
    return email == null ? null : new EmailAddress(email);
  }

  default Currency toCurrency(CurrencyCode currencyCode) {
    return currencyCode == null ? null : Currency.getInstance(currencyCode.getValue());
  }
}
