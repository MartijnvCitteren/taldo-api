package eu.taldo.api.adapter.in.rest.vacancy.mapper.response;

import eu.taldo.api.adapter.in.rest.vacancy.mapper.OffsetCursor;
import eu.taldo.api.adapter.in.rest.vacancy.mapper.request.HoursPerWeekMapper;
import eu.taldo.api.application.port.in.vacancy.query.VacancyPage;
import eu.taldo.api.domain.vacancy.Vacancy;
import eu.taldo.api.domain.vacancy.valueobject.ContactPerson;
import eu.taldo.api.vacancy.adapter.in.web.contract.CurrencyCode;
import eu.taldo.api.vacancy.adapter.in.web.contract.VacancyListResponse;
import eu.taldo.api.vacancy.adapter.in.web.contract.VacancyResponse;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.Currency;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(
    componentModel = "spring",
    uses = {HoursPerWeekMapper.class, OffsetCursor.class},
    unmappedSourcePolicy = ReportingPolicy.IGNORE,
    unmappedTargetPolicy = ReportingPolicy.WARN)
public interface VacancyResponseMapper {

  @Mapping(target = "minHoursPerWeek", source = "hoursPerWeek.minHours")
  @Mapping(target = "maxHoursPerWeek", source = "hoursPerWeek.maxHours")
  // Not in the domain model yet.
  @Mapping(target = "publishedAt", ignore = true)
  @Mapping(target = "deletedAt", ignore = true)
  VacancyResponse toVacancyResponse(Vacancy vacancy);

  @Mapping(target = "items", source = "vacancies")
  @Mapping(target = "nextCursor", source = "nextOffset", qualifiedByName = "toCursor")
  VacancyListResponse toVacancyListResponse(VacancyPage page);

  @Mapping(target = "phone", source = "phone.value")
  @Mapping(target = "email", source = "email.value")
  eu.taldo.api.vacancy.adapter.in.web.contract.ContactPerson toContactPersonResponse(
      ContactPerson contactPerson);

  default CurrencyCode toCurrencyCode(Currency currency) {
    return currency == null ? null : CurrencyCode.fromValue(currency.getCurrencyCode());
  }

  default OffsetDateTime map(LocalDateTime localDateTime) {
    return localDateTime == null ? null : localDateTime.atOffset(java.time.ZoneOffset.UTC);
  }
}
