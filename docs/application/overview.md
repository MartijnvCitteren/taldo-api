# Application overview

How the taldo-backend works today. Start here before changing code; read the aggregate page for the area you touch.
This describes what is on `main` — plans and roadmap live in `.claude/CLAUDE.md`, decisions in `docs/adr/`.

## Modules

| Module | Role |
|--------|------|
| `taldo-contracts` | OpenAPI specs, the source of truth for the HTTP API: `VacancyApi.yml`, `IdentityApi.yml` and `EmployerApi.yml`. Consumed by the frontend team. |
| `taldo-bff` | The backend-for-frontend (ADR 0009): the browser's login and server-side session; see [bff](bff.md). |
| `taldo-api` | The Spring Boot application. Generates the API interfaces and models from each contract at build time, one generator execution per contract (`eu.taldo.api.vacancy.adapter…`, `eu.taldo.api.identity.adapter…`,
`eu.taldo.api.employer.adapter…`). The vacancy contract gets one interface per OpenAPI tag (`VacancyApi`, `GenerationApi`). |

Hand-written code is grouped per business module (ADR 0008), each holding one or more aggregates:

| Module | Aggregates and their pages |
|--------|----------------------------|
| `vacancy` | [vacancy](vacancy.md) (the vacancy and its manual description) and, in the `generation` sub-package, [generation](generation.md) (AI-drafted vacancy descriptions) |
| `identity` | [identity](identity.md) (user: onboarding, profile and access to employer data) |
| `employer` | [employer](employer.md) (the organisation a user works for and that hires through its vacancies) |

## Request flow

A request passes through the hexagon in one direction; each arrow is an explicit mapping, no type crosses a layer it
does not belong to.

```
HTTP ─▶ Security filter chain (valid bearer token required; employer endpoints also need an active Taldo user)
          ▼
        Controller (implements generated *Api interface)
          │  1. bean validation on the generated contract model (@Valid from the spec)
          │  2. adapter-level content validation (e.g. no raw HTML)
          │  3. request mapper: contract model ─▶ command (application/port/in/<module>/command)
          ▼
        Use case (application/service/<module>, implements a port/in interface)
          │  loads/creates the domain object, calls domain behaviour, saves via a port/out interface
          ▼
        Repository adapter (adapter/out/persistence, implements port/out)
          │  JPA mapper: domain ─▶ JPA entity, Spring Data repository
          ▼
        PostgreSQL (H2 in tests)
```

The response goes back up the same way: domain object ─▶ response mapper ─▶ generated contract model.

## Layers and what lives where

- **Domain** (`eu.taldo.api.domain`): plain Java, no framework or JSpecify. Aggregates guard their own invariants
  with `Objects.requireNonNull` in builders and checks in value-object constructors. Timestamps are passed in; the
  domain never reads a clock. IDs are UUIDv7 (`UuidV7Generator`), time-ordered so they index well.
- **Application** (`eu.taldo.api.application`): one service per use case. Services and ports are grouped per
  module (`service/<module>`, `port/in/<module>`, `port/out/<module>`, with a module's sub-packages such as
  `service/vacancy/generation`); exceptions that ports throw live in `application.exception`. Inbound ports are
  use-case interfaces with command records (`port/in/<module>/command`);
  outbound ports are repository and provider interfaces. Every package has a `package-info.java` with `@NullMarked`:
  it does not cover subpackages, and NullAway skips a package without it. `@Transactional` is only allowed here.
- **Inbound REST adapter** (`adapter.in.rest`): controllers implement the generated `*Api` interfaces. MapStruct
  mappers per direction (`mapper/request`, `mapper/response`); validators for contract rules the YAML cannot express
  (`validation`, e.g. the no-markup rule for vacancy text).
- **Inbound scheduling adapter** (`adapter.in.scheduling`): `@Scheduled` jobs that only trigger a use case, like a
  controller does for HTTP.
- **Outbound AI adapter** (`adapter.out.ai`): LLM providers behind an application port; Spring AI is only used here.
- **Outbound identity-provider adapter** (`adapter.out.keycloak`): Keycloak's Admin REST API behind the
  `IdentityProvider` port, see [identity](identity.md).
- **Outbound persistence adapter** (`adapter.out.persistence`): JPA entities separate from domain objects, MapStruct
  mappers in between. `BaseJpaEntity` carries the audit columns, filled by Spring Data JPA auditing.
- **Shared** (`eu.taldo.api.shared`): config (`Clock`, CORS, async, scheduling, security filter chain), `BaseException`, the GDPR annotations, `Constants` and `TextContentRules` (the no-markup,
  no-control-character rules for vacancy text, shared by request validators and the check on AI drafts).

## Cross-cutting behaviour

- **Errors** are RFC 9457 Problem Details (`application/problem+json`), shape defined in the contract. Per-aggregate
  `@RestControllerAdvice` classes run at highest precedence; `GlobalExceptionHandler` (lowest precedence) handles
  bean-validation failures and unreadable bodies (malformed JSON, a value outside an enum: `400`), a body with a
  `Content-Type` the operation does not accept (`415`, with the accepted types in the `Accept` header), and is the
  catch-all for anything else as a 500 without internal details. Validation errors name the field but never echo the
  rejected value, so personal data does not end up in responses or logs. Handlers only map: each response has its own
  exception, so no handler inspects an exception to choose a status.
- **GDPR**: every persisted field is marked `@PersonalData` or `@ProcessData` (enforced by `ArchitectureTest`), so
  anonymization can wipe personal data and keep process data.
- **Time**: a `Clock` bean (`ClockConfig`, Europe/Amsterdam) is injected wherever "now" is needed.
- **Asynchronous work**: `@Async` (enabled in `AsyncConfig`) runs on Spring Boot's application task executor, which
  uses virtual threads (`spring.threads.virtual.enabled`, which also puts Tomcat on virtual threads). Background work is
  started from `@TransactionalEventListener(AFTER_COMMIT)` listeners, so it only starts once the data it needs is
  committed; see `generation.md`. Integration tests swap in an executor that runs each task on its own thread and
  waits for it, so the work has finished when the request returns and no transaction of the request leaks into it.
- **Scheduled jobs**: enabled in `SchedulingConfig` unless `taldo.scheduling.enabled=false` (the test profile). Every
  instance runs every job, so jobs must be idempotent. The only job is the generation retention clean-up.
- **Outbound HTTP**: `spring.http.clients.*` sets a 5 s connect and 15 s read timeout on the JDK HTTP client for every
  `RestClient` built from Spring Boot's builder. Users: the Mistral adapter and the Keycloak adapter (both its Admin
  API client and its token client); give a new integration its own settings if these do not fit, as the website
  reader does (60 s read timeout: the provider searches and reads the website within that one call).
- **AI**: Mistral through Spring AI, chat model only (embedding, moderation and OCR auto-configuration are switched off
  with `spring.ai.model.*: none`). Retries are configured explicitly (`spring.ai.retry.*`, 3 attempts, 429 and 5xx
  only); the Spring AI default retries for minutes. Calls to the provider are a recurring cost per generation. The
  website profile also uses Mistral's Conversations API with its `web_search` tool, through its own `RestClient`:
  Taldo never fetches a website itself (ADR 0011). Untrusted text reaches a model only inside `[[[…]]]` delimiters,
  and website text passes a separate injection-screening call before a model writes from it. Tests replace Mistral
  with WireMock (`MistralStub`), never with a mock of our own port.
- **CORS**: allowed origins come from `taldo.cors.allowed-origins` (`CORS_ALLOWED_ORIGINS`); empty means no CORS
  mapping at all.
- **Security**: one `SecurityFilterChain` (`SecurityConfig`). The backend is an OAuth2 resource server for Keycloak's
  access tokens (ADR 0006): signature, issuer, expiry and audience (`taldo-api`) are checked with the realm's public
  keys, fetched on the first request and cached. A token issued for another audience is treated like a forged one.
  Every endpoint requires a valid token (ADR 0006, revision 2026-11-21): no token or an invalid one is `401`.
  `AccountAuthenticationConverter` (`adapter/in/rest`) looks up the token's `sub` in `app_user` on every request
  (`FindActingUserUseCase`, one indexed lookup) and grants the authority `EMPLOYER_ACCESS` only to an `ACTIVE` user.
  `/onboarding` and `/me` need just the token; every other path needs `EMPLOYER_ACCESS`, so a new endpoint is closed to
  accounts without employer access by default, and such an account gets `403`. Rights never come from the token: the
  realm's roles are not read. `401` and `403` are problem responses with fixed texts, written
  by `GlobalExceptionHandler`: the entry point and access-denied handler only pass the exception to Spring MVC's `HandlerExceptionResolver`, so no problem response is built in the filter chain. Error dispatches are permitted, so a request that fails
  before a controller keeps its `500`. CSRF,
  form login, HTTP basic and logout are disabled, sessions are stateless, and CORS defers to `WebConfig`. Spring
  Security adds its default response headers (e.g. `X-Content-Type-Options: nosniff`).
  `SecurityConfig` only loads in a servlet web application, so a test that starts the context without a web
  environment (`WebEnvironment.NONE`, e.g. the Mistral adapter test) still starts.
- **Scheduling**: `@EnableScheduling` (`SchedulingConfig`). Every instance runs every job, so a job must be safe to
  run on several instances at once. Today there is one job: the generation clean-up (see
  [generation](generation.md)).

## Configuration and running locally

- Context path `/api/v1`, port 8090.
- Environment: `MISTRAL_API_KEY` is required; the application does not start without it. It is the only AI secret.
- Keycloak (ADR 0006): `KEYCLOAK_ISSUER_URI` (the issuer in the tokens, default
  `${KEYCLOAK_BASE_URL}/realms/${KEYCLOAK_REALM}`; set it when the public URL differs), `KEYCLOAK_BASE_URL` (Keycloak
  as the backend reaches it) and `KEYCLOAK_CLIENT_SECRET` (the
  `taldo-backend` service account) are required outside the `local` profile, which defaults them to the Docker
  Compose values. `KEYCLOAK_REALM` (default `taldo`) and `KEYCLOAK_CLIENT_ID` (default `taldo-backend`) are
  optional. The secret only comes from the environment; rotate it on suspicion, because the service account can
  change every user of the realm.
- `taldo.generation.retention` (default `PT32H`) and `taldo.generation.purge-interval` (default `PT1H`) control the
  generation clean-up.
- Profiles: none in a hosted environment, where the base configuration reads the datasource from
  `SPRING_DATASOURCE_*` and logs at `INFO` (see [deployment](deployment.md) for the image and a hosted database);
  `local` (PostgreSQL from `docker-compose.yaml`, SQL logging, `DEBUG` logs, CORS for the Vite dev server on
  `localhost:5173`); `test` (in-memory H2). Spring Boot detects the driver and Hibernate the dialect.
- **Local stack** (`docker compose up`, no manual steps):

  | Service | Port | Role |
  |---------|------|------|
  | `postgres` (+ one-shot `postgres-init`) | 5433 | PostgreSQL 17, the newest major version Scaleway's managed database offers (ADR 0007). Databases `taldo_db` (the application, `local` profile), `keycloak_db` and `taldo_bff_db` (the BFF's sessions), all UTF-8. User `postgres`, password `Super_secret-123` (local only). Host port 5433 because a PostgreSQL installed on the host often holds 5432. |
  | `keycloak` | 8080 | Identity provider (ADR 0006), admin console with `admin`/`admin`. Realm `taldo` with clients `taldo-web` (confidential, the BFF) and `taldo-backend`, imported from `docker/keycloak/taldo-realm.json`, whose environment-specific values (redirect URIs, SMTP) are placeholders with the local values as defaults. The backend calls its Admin API as `taldo-backend`. A hosted environment runs its own image instead, see [deployment](deployment.md#keycloak). |
  | `keycloak-config` (one-shot) | – | Applies the realm settings the import cannot express (`docker/keycloak/configure-realm.sh`), including the token and session lifetimes from `KEYCLOAK_ACCESS_TOKEN_LIFESPAN_SECONDS` (default 600), `KEYCLOAK_SSO_SESSION_IDLE_SECONDS` (default 86400) and `KEYCLOAK_SSO_SESSION_MAX_SECONDS` (default 129600). Creates the public client `taldo-test` (local only) from `docker/keycloak/taldo-test-client.json`, or updates it from that file when it exists. |
  | `mailpit` | 8025 | Catches the mails Keycloak sends; web UI on `http://localhost:8025`. |
  | `taldo-api`, `taldo-bff` (profile `apps` only) | 8090, 8081 | The applications as their images, built from the jars in `target/` (`./mvnw package && docker compose --profile apps up --build`): a check of the images before they are pushed, see [deployment](deployment.md#running-the-images-locally). |

  Keycloak imports the realm on its first start only. After changing the realm file, delete the realm in the admin
  console and restart Keycloak, or reset everything with `docker compose down -v`. Its e-mail pattern must match
  `identity/public-email-domains.txt`; `KeycloakRealmTest` fails and prints the new pattern when it does not.
  `KeycloakRealmAccessTokenTest` checks that the frontend's client keeps personal data out of the access token and puts
  the audience the backend accepts in it (see [identity](identity.md#access-token)).
- **Calling taldo-api by hand** (Postman, `curl`): get a token from `taldo-test` with the password grant and call
  `http://localhost:8090/api/v1` directly, without the BFF:

  ```
  curl -d grant_type=password -d client_id=taldo-test -d username=<e-mail> -d password=<password> \
    http://localhost:8080/realms/taldo/protocol/openid-connect/token
  ```

  The token only carries `sub`; the user and employer come from `app_user`, so a request needs no ids. The account
  must exist and be verified first (register on the Keycloak login page, confirm the mail in Mailpit), and employer
  endpoints need `POST /onboarding` once. The token lasts 10 minutes.
- **Schema management is `ddl-auto: update`**: Hibernate changes the schema from the entities on startup. There are no
  migrations. Any entity change is therefore a schema change and is flagged by `guardrail-diff` (`schema-change`).
  `update` never alters existing columns: a new `NOT NULL` column on a table with rows (such as `vacancy.language`) or a
  changed column length needs a database reset locally.

## Known gaps

Open issues an agent should know about before building on top of them. Remove an entry in the PR that fixes it.

- Javadoc and code comments refer to ADR 0004 and ADR 0005, which are not in `docs/adr/`.
- Responses read the stored `LocalDateTime` audit timestamps as UTC (`VacancyResponseMapper`,
  `EmployerResponseMapper`), but Spring Data JPA auditing fills them from the JVM's default time zone, and the domain
  from the Europe/Amsterdam `Clock`. They are only right on a JVM that runs in UTC.
- `BaseJpaEntity.lastModifiedBy` (an `app_user` id) is filled only for employers, by onboarding. For vacancies it
  stays empty: there is no `AuditorAware` yet; the acting user is known on every employer endpoint, but not wired into
  auditing (#103).
- Tests run on H2, not PostgreSQL: behaviour only PostgreSQL has (e.g. several `NULL`s in a unique column) is not
  tested. Testcontainers is a deferred guardrail (ADR 0001).
