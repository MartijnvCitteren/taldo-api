# Employer

The organisation a Taldo user works for and that hires through its vacancies. Identified by its e-mail domain: every
verified account with an address at that domain belongs to it. Onboarding (`POST /onboarding`, see
[identity](identity.md)) creates it; `GET /employer` returns it; its admin changes it with `PATCH /employer`. A
website sent in that change starts a **website profile**: an AI provider reads the website, and Taldo keeps a short
summary of what the employer does and how it communicates, as a suggestion for later vacancy texts (ADR 0011).

The code used to call it `Company`; "employer" says what it is in the domain and keeps "company" free for a broader
concept later. Only the `companyName` field of `GET /me` (Identity API) keeps the old name, so the frontend does not
break.

## Domain model

Two aggregates in `domain/employer`: `Employer` and `WebsiteProfile`. Users reference the employer by id only
(`User.employerId`).

| Field | Notes |
|-------|-------|
| `id` | UUIDv7. |
| `name` | Derived from the e-mail domain when the employer is created: the registrable label, capitalised (`acme.nl` and `sales.acme.co.uk` → "Acme"; `co`, `com`, `org`, `net`, `ac`, `gov`, `edu` before the top-level domain are skipped). The admin corrects it with `PATCH /employer`. |
| `description`, `address`, `registration`, `links` | Filled in by the admin; `null` until then. `Address`, `Registration` and `Links` are records in `valueobject/`. A `registration` or `links` without any value is stored as `null`, so clearing a section and never having had one look the same. |
| `version` | Optimistic locking: two concurrent changes cannot overwrite each other. |
| `emailDomain` | Lower case, unique. The key for "same employer". |
| `organizationId` | The employer's Keycloak organization; `null` until onboarding has linked it (`isLinkedToOrganization`). |
| `lastModifiedBy` | Required. The `app_user` id of whoever last created or changed the employer: the user who created it, the user whose onboarding linked the organization, or the admin who changed it. |

- `Employer.create` derives the name and records the first user as `lastModifiedBy`.
- `Employer.linkOrganization` stores the organization id and records who linked it.
- `Employer.change(EmployerChanges, changedBy, changedAt)` applies a partial change: a part that is `null` stays, a
  part that is given replaces the current one as a whole. It always records who changed it and when; the use case
  does not call it for a change without any part, so an empty `PATCH` leaves `lastModifiedAt` alone.
- `User.isEmployerAdmin()` (identity): the `OWNER` with employer access. Only they may change the employer.

`WebsiteProfile` is one per employer (`employerId` unique) and follows the employer's current website:

| Field | Notes |
|-------|-------|
| `website` | The website it was requested for. |
| `status` | `PENDING` → `READY` or `FAILED`; never changes again after that. |
| `failureReason` | `WEBSITE_UNREADABLE`, `INJECTION_SUSPECTED`, `CONTENT_REJECTED`, `PROVIDER_ERROR`, `INVALID_OUTPUT` or `TIMEOUT`. Internal: the API shows only `FAILED`. |
| `summary`, `toneOfVoice` | Only when `READY`. Process data: they describe the organisation, and the reading prompt leaves out individual people. |
| `model`, `promptVersion` | Which model and profile prompt wrote it (auditability). |
| `requestedAt`, `completedAt` | A profile still `PENDING` after 5 minutes (`PENDING_TIMEOUT`) counts as `FAILED`/`TIMEOUT`: on read, and when a late result arrives. |

`isOutdatedFor(website, now)`: the profile must be replaced when the website differs, or it failed or timed out. The
same website after `READY` or while still `PENDING` costs nothing.

## Application

- `GetEmployerUseCase` (`port/in/employer`, `GetEmployerService`): gets an employer that must exist, such as the
  acting user's. A missing one is our bug: `IllegalStateException`, `500`. Used by `GET /employer` and by `GET /me`
  for the employer's name.
- `EmployerRepository` (`port/out/employer`): `save`, `findById`, `findByEmailDomain`. Onboarding
  (`OnboardUserService`, identity module) finds or creates the employer of a domain through it. `save` flushes at
  once and throws `EmployerModifiedConcurrentlyException` on a version conflict. An `Employer` that was created in
  memory can be saved once; to save it again, load it first (the loaded copy carries the version).
- `UpdateEmployerUseCase` (`UpdateEmployerService`, one transaction): the acting user must exist and be the admin of
  that employer (`NotEmployerAdminException`, `403`). It applies the changes and saves. When `links` was sent, it
  follows the website: no website deletes the profile; a website without a profile, or with an outdated one,
  deletes the old profile, saves a new `PENDING` one and publishes `WebsiteProfileRequested`.
- `WebsiteProfileRequestedListener`: `@Async` + `@TransactionalEventListener(AFTER_COMMIT)`, like the vacancy
  description generation (ADR 0002): the `PATCH` never waits for the AI provider, and a rolled-back change never
  calls it.
- `CompleteWebsiteProfileUseCase` (`CompleteWebsiteProfileService`, no transaction: it waits on the provider) runs
  three steps, each behind its own port, and fails closed:
  1. `WebsiteReader.readText(website)`: the AI provider reads the website and returns notes. Taldo itself never
     fetches the website. `WebsiteUnreadableException` → `WEBSITE_UNREADABLE`; any other exception → `PROVIDER_ERROR`.
  2. `PromptInjectionDetector.screen(notes)`: a separate classifier call. Anything but `CLEAN` (also `NOT_SCREENED`,
     when the screening itself failed) → `INJECTION_SUSPECTED`, and the profile model never sees the notes.
  3. `WebsiteProfileGenerator.generate(notes)` → `Profiled` (summary, tone, model, prompt version) or `Rejected`
     with a reason.
  The profile was maybe replaced meanwhile (another website sent): it is then gone, or its version changed, and
  `WebsiteProfileRepository.save` throws `WebsiteProfileReplacedException`; the result is dropped with a log line.
- `FindWebsiteProfileUseCase` (`FindWebsiteProfileService`): the employer's profile, with a timed-out `PENDING` one
  reported as `FAILED` (in memory only).

## `GET /employer`

An employer endpoint: it needs `EMPLOYER_ACCESS`, so an account without an active user gets `403`.
`EmployerController` (`adapter/in/rest/employer`) reads the employer of the acting user
(`AuthenticatedUser.actingUser().employerId()`); the request never names an employer, so a user only ever reaches
their own.

`EmployerResponseMapper` maps the employer and its website profile (`websiteProfile`, `null` without a website;
`generatedAt` only when `READY`). The employer's id, organization id, version and `lastModifiedBy`, and the profile's
failure reason, model and prompt version, are internal and left out.

## `PATCH /employer`

Same access as `GET`, plus the admin check in the use case. `EmployerController.updateEmployer`:

1. `EmployerUpdateRequestValidator` (`validation/`) checks what the YAML cannot: `description` holds no markup and
   no control characters (`InvalidEmployerUpdateRequestException`, `400` naming the field). The other fields are
   bounded by the contract's patterns and lengths (bean validation on the generated model).
2. `EmployerUpdateRequestMapper` (`mapper/request/`, MapStruct) maps the request to `UpdateEmployerCommand` with the
   acting user's id and employer id; an omitted or `null` field becomes a `null` part of `EmployerChanges`.
3. The response is the employer as `GET` returns it. A new website's profile is still `PENDING` there; the client
   polls `GET /employer`.

`EmployerExceptionHandler`: `NotEmployerAdminException` → `403`, `EmployerModifiedConcurrentlyException` → `409`,
`InvalidEmployerUpdateRequestException` → `400`. Titles and details are in `shared.Constants`.

## Website profile: AI adapters

All in `adapter/out/ai/mistral` (ADR 0011). Three Mistral calls per profile:

| Port | Adapter | Call |
|------|---------|------|
| `WebsiteReader` | `MistralWebsiteReader` (`MistralWebsiteReaderConfig`) | Mistral's **Conversations API** (`POST /v1/conversations`) with its built-in `web_search` tool and `store: false`. Spring AI's Mistral client only speaks Chat Completions, so this adapter has its own `RestClient` (5 s connect, 60 s read timeout, no retries), with base URL, key and model from the `spring.ai.mistralai.*` properties. Prompt `website-reading/V1.0.0`. |
| `PromptInjectionDetector` | `MistralPromptInjectionDetector` | Chat Completions through Spring AI, temperature 0, 50 tokens, JSON schema `{containsAiInstructions}`. Any failure → `NOT_SCREENED`. Prompt `injection-screening/V1.0.0`. |
| `WebsiteProfileGenerator` | `MistralWebsiteProfileGenerator` | Chat Completions through Spring AI, no tools, temperature 0.3, JSON schema `{describesEmployer, summary, toneOfVoice}`. Prompt `website-profile/V1.0.0`. |

What the reader accepts from the provider:

- At least one `tool_reference` source on the website's domain (`www.` ignored, subdomains allowed); otherwise the
  notes did not come from the website → `WEBSITE_UNREADABLE`. The answer `WEBSITE_UNREADABLE` means the same.
- Control and invisible format characters are removed; the notes are capped at 4000 characters.
- A per-call canary (`MistralResponses.newCanary`) that shows up in the output means the instructions leaked.

Every prompt delimits untrusted text with `[[[…]]]` lines and strips those markers from the text first
(`PromptDelimiters`). `WebsiteProfileValidator` checks the profile like a vacancy draft (`TextContentRules`: no
markup, control characters), plus no links or e-mail addresses, and the contract's lengths (1000/500).

## Persistence

| Table | Entity | Notes |
|-------|--------|-------|
| `employer` | `EmployerJpaEntity` (`adapter/out/persistence/employer`) | `email_domain` unique. `last_modified_by` not null. `keycloak_organization_id` nullable and **not** unique: Keycloak keeps the ids unique. `version` with default `0`, so `ddl-auto: update` can add it to existing rows. `Address`, `Registration` and `Links` are embedded as columns (all nullable). All fields `@ProcessData`. |
| `employer_website_profile` | `WebsiteProfileJpaEntity` | `employer_id` unique (`uk_website_profile_employer`) and a foreign key (`fk_website_profile_employer`). `version` for optimistic locking. All fields `@ProcessData`. |

- `WebsiteProfileRepositoryAdapter.deleteByEmployerId` is a bulk JPQL delete: it runs at once, so the insert of the
  next profile does not hit the unique constraint (Hibernate would flush the insert before an `EntityManager`
  remove).
- `app_user.employer_id` and `vacancy_jpa_entity.employer_id` are foreign keys to `employer` (`fk_app_user_employer`,
  `fk_vacancy_employer`).
- `employer.last_modified_by` holds the user id without a foreign key, so deleting a user never fails on, or
  rewrites, the audit trail of an employer (ADR 0003, "Revisions").
- The rename from `company` changed the table, the `company_id` columns and their constraints and indexes.
  `ddl-auto: update` does not rename: it leaves the old `company` table and columns behind and cannot add the
  `NOT NULL` `employer_id` to tables with rows. A database from before the rename needs a reset.

## Contract

`taldo-contracts/.../EmployerApi.yml`, generated by its own `openapi-generator-maven-plugin` execution into
`eu.taldo.api.employer.adapter.in.rest` (`EmployerApi`) and `eu.taldo.api.employer.adapter.in.web.contract`. It is
configured like the identity execution (see [identity](identity.md#contract)): it reuses the vacancy
`ProblemDetails` and generates no supporting files, so the generated packages have no `@NullMarked`.

The generated `EmployerResponse` and `EmployerUpdateRequest` hold the nested `Address`, `Registration` and `Links`
models, which SpotBugs flags (`EI_EXPOSE_REP`); the generated employer package is excluded in
`config/spotbugs-exclude.xml`, like the vacancy one.

## Known gaps

- Mistral's `web_search` costs extra per call on top of tokens, and its search results come from a third-party
  search engine (the references name `brave`): where that runs is not verified against the EU-only rule (ADR 0011).
- Whether `mistral-small-latest` supports `web_search` in the Conversations API is not verified against the real
  API; the tests only cover the documented response shape.
- The reading call has no retries; a `429` or `5xx` fails the profile (`PROVIDER_ERROR`). Sending the website again
  starts a new one.
- No rate limit: every changed website, and every resend after `FAILED`, costs three AI calls.
- A website that only renders with JavaScript may be unreadable for the provider's search.
- The profile records the profile prompt's version, not the reading or screening prompt's.
- `address` and `registration` are classified as process data. For a sole proprietorship they can identify a
  person; revisit when anonymization of employers is designed.
