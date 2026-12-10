package eu.taldo.api.adapter.out.persistence.identity.mapper;

import eu.taldo.api.adapter.out.persistence.identity.UserJpaEntity;
import eu.taldo.api.domain.identity.User;
import eu.taldo.api.domain.identity.valueobject.EmailAddress;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

/** Maps between the {@code User} aggregate and {@code UserJpaEntity}. */
@Mapper(
    componentModel = "spring",
    unmappedSourcePolicy = ReportingPolicy.IGNORE,
    unmappedTargetPolicy = ReportingPolicy.WARN)
public interface UserJpaMapper {

  /**
   * Maps the user without its employer: {@code UserRepositoryAdapter} wires it as a reference to
   * its row.
   */
  @Mapping(target = "email", source = "email.value")
  @Mapping(target = "employer", ignore = true)
  UserJpaEntity toJpaEntity(User user);

  @Mapping(target = "employerId", source = "employer.id")
  User toDomain(UserJpaEntity entity);

  default EmailAddress toEmailAddress(String email) {
    return email == null ? null : new EmailAddress(email);
  }
}
