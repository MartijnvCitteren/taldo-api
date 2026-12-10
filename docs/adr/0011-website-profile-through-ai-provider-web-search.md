# ADR 0011 — Website profile through the AI provider's web search, with an injection guard

- **Status:** Accepted
- **Date:** 2026-12-10

## Context

Epic 3 feeds employer information into generated vacancy texts. When an employer's admin enters the homepage
(`PATCH /employer`, `links.website`), Taldo should learn what the employer does (services, customers) and how its
website communicates (tone of voice), without the user having to type it.

Constraints:

- **The website is untrusted input.** Anyone can put text on a website that is aimed at an AI model ("ignore your
  instructions and …"). That text must not steer the model that writes the profile, and must not reach later vacancy
  texts.
- **AI advises, a human decides** (`CLAUDE.md`). The profile is a suggestion; it never overwrites what the employer
  wrote (`description`).
- **No scraping of our own.** The maintainer's decision: Taldo does not fetch websites. Reading the web is left to
  the AI provider's agentic tooling, so Taldo has no crawler, HTML parser or outbound-request policy (SSRF) to
  maintain.
- **European LLM** (Mistral), low recurring cost, and the `PATCH` must not wait for the website.

## Decision

1. **Asynchronous after commit**, like ADR 0002: `PATCH` stores a `PENDING` `WebsiteProfile` and publishes an event;
   an `@Async` `AFTER_COMMIT` listener completes it. The profile is a separate aggregate and a separate, read-only
   field (`websiteProfile`) on the employer response, with status `PENDING`, `READY` or `FAILED`.
2. **Mistral reads the website**: one call to Mistral's Conversations API with its built-in `web_search` tool
   (`store: false`). Spring AI 2.1's Mistral client only supports Chat Completions, so the adapter
   (`MistralWebsiteReader`) calls the endpoint with its own `RestClient`. The answer is notes (facts and a few
   verbatim passages for the tone), not a profile.
3. **The notes are checked before any model writes from them**, failing closed at every step:
   - Deterministic: at least one cited source lies on the website's own domain (otherwise the notes came from
     elsewhere or from memory); control and invisible characters are removed; the length is capped; a per-call canary
     in the output counts as a leak.
   - A **separate guard call**: a classifier prompt at temperature 0 with a one-field JSON schema
     (`containsAiInstructions`). The reading prompt asks Mistral to copy text aimed at an AI verbatim into its notes,
     so the guard sees it. Anything but a clean verdict, including a failed screening, fails the profile.
4. **The profile model has no tools** and only sees screened notes inside `[[[…]]]` delimiters. Its output is bound
   by a JSON schema with a refusal flag (`describesEmployer`) and validated like a vacancy draft (no markup, no
   links, no e-mail addresses, lengths).

## Alternatives considered

- **Our own scraper (fetch the page, extract text) feeding the model.** Built first, then removed at the
  maintainer's request: it makes Taldo responsible for crawling, SSRF protection, redirects, size limits and HTML
  parsing, which the provider's tooling already does.
- **One call that reads the website and writes the profile.** Cheaper (one call instead of three), but the model that
  reads untrusted text would also write the output, with no checkpoint in between.
- **Spring AI `DecisionModel` / guardrails or `SafeGuardAdvisor`.** Spring AI 2.1 has no Mistral implementation of
  `DecisionModel`, and `SafeGuardAdvisor` only matches keywords. A plain chat call with a schema does the same job.
- **Guard on the output instead of the input.** Would let injected text steer the profile model first and then try
  to recognise the damage. Screening the input keeps the writing model away from it; the output is validated anyway.
- **Mistral's moderation API.** Classifies harmful content, not instructions aimed at a model.

## Consequences

- Three Mistral calls per new or changed website, plus Mistral's charge per web search. Sending the same website again
  is free unless the last profile failed.
- **EU data flow is not settled.** The search behind `web_search` runs at a third-party search engine (references
  name `brave`). Only the website address and Mistral's queries leave Mistral, no personal data, but the EU-only rule
  for hosting and data needs the maintainer's check before production.
- Taldo depends on Mistral's web search: a JavaScript-only website, or a search that cannot find the site, fails the
  profile (`WEBSITE_UNREADABLE`); the employer can still write the description themselves.
- Switching provider means a new `WebsiteReader` adapter; the ports and the guard do not change.
