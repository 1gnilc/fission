# Repository Agent Instructions

## Instruction Scope

- This file contains rules shared by the whole repository.
- Before changing a subtree, check for a nearer `AGENTS.md`; local instructions add to or override this file for that subtree.
- `AGENTS.md` is this repository's only agent-instruction discovery filename, and `CONTEXT.md` is its only domain-context filename. Standards and guides linked from an applicable `AGENTS.md` remain authoritative within their stated scope; do not duplicate them in tool-specific discovery files.
- Keep one `AGENTS.md` and one `CONTEXT.md` per independently managed large module. Do not add finer-grained files unless that subtree has genuinely independent ownership and rules.
- The plain `AGENTS.md` and `CONTEXT.md` files are the only authoritative versions. Do not add localized mirrors such as `AGENTS_zh-CN.md` or `CONTEXT_zh-CN.md`; translate explanations in the working conversation when needed.
- Agent hosts that do not discover `AGENTS.md` automatically must be configured or prompted to read the applicable files.
- Add or expand a prose execution rule only when its current evidence, single stable owner, and behavioral failure signal are explicit. When a second legitimate exception appears, narrow or retire the rule instead of accumulating exception clauses.
- See [`docs/agents/instruction-files.md`](docs/agents/instruction-files.md) for discovery, precedence, and rule-ownership guidance.

## Domain Documentation

- Before changing domain behavior or terminology, read the root [`CONTEXT.md`](CONTEXT.md), then every context that owns the affected behavior and the relevant ADRs.
- Before adding or changing an Admin-facing API, Permission, Menu, Button Menu access code, page, Setting group, or managed workflow, follow the [`Role Design`](docs/role/role-design.md) and account for every affected access target before implementation.
- Use the [`Shared Server Vocabulary`](apps/server/CONTEXT.md) for backend access, Managed Image, Setting, and request-boundary language shared across business contexts.
- Use [`apps/admin/CONTEXT.md`](apps/admin/CONTEXT.md) for operator-facing administration. Also read the Customer Platform context when Admin manages Customer, content, finance, market, or referral behavior.
- Use [`apps/mobile/CONTEXT.md`](apps/mobile/CONTEXT.md) for Customer Platform identity, content, finance, market, and referral language, including backend implementations of those workflows.
- Module `CONTEXT.md` files are glossaries only; the root `CONTEXT.md` is their index and relationship map. Put implementation constraints in `AGENTS.md` and durable architectural decisions in ADRs.
- All ADRs live in the root [`docs/adr/`](docs/adr/), including decisions scoped to a single module.
- See [`docs/agents/domain.md`](docs/agents/domain.md).

## Code Design And Style

For data-type, naming, and responsibility design or refactoring in `apps/admin`, `apps/mobile`, and `apps/server`, follow the confirmed [Refactoring Standards](docs/refactoring/standards.md).

### Minimal Implementation

- Implement only confirmed current requirements. Do not add fields, APIs, classes, configuration, states, or compatibility paths for hypothetical future use.
- Do not introduce an abstraction unless it removes real duplication, reduces meaningful complexity, or enforces an established module boundary.
- Reuse an existing component, framework API, or module capability when it already owns the required behavior.
- Keep changes scoped to the requested behavior. Do not mix unrelated refactors into feature work.

#### Evidence-Gated Scope

- Gate every design branch, clarification question, test case, state, fallback, and implementation item behind evidence of a current project need. Valid evidence is an explicit user requirement, an accepted Issue/specification/ADR/domain contract, a current code path demonstrated to violate an existing contract, a failing test, or an observed incident or data condition. A theoretical possibility, generic best practice, or something that might be useful later is not evidence.
- When that evidence is absent, exclude the scenario from the design instead of asking the user to decide how it should behave. Do not create user-visible states, warnings, recovery flows, compatibility paths, abstractions, or maintenance work for unsupported scenarios. An impossible-state assertion or diagnostic log may remain an internal implementation detail when it protects an existing invariant.
- Example: Redis or MySQL being unavailable, or an operator manually deleting or corrupting MySQL data, is an external operational condition rather than behavior the current project can define away. Unless a current requirement, accepted operational contract, failing test, or observed incident explicitly requires recovery, do not design or ask about degraded modes, backup stores, automatic repair, synthetic states, Admin warnings, retry queues, or continued operation for those conditions. Preserve the established visible failure, transaction rollback, resource cleanup, and diagnostic logging behavior; scope recovery work separately when it is actually required.

#### Test Evidence Gate

- Gate every new or changed test, and every test cited as delivery evidence, with four questions: **Contract** identifies the observable behavior, invariant, failure mode, protocol, or infrastructure semantic; **Failure** identifies a realistic regression that would make the test fail while the code still compiles or the application still starts; **Evidence** explains why this is the lightest sufficient test layer; **Authority** checks whether another test already proves the fact more authoritatively.
- Test real behavior rather than mirroring production classes or methods. Add a lower-level or higher-level test for the same contract only when it contributes distinct evidence such as exhaustive branches, deterministic fault injection, cross-component wiring, or real infrastructure semantics.
- Keep the subject under test real. A mock, spy, or stub must not supply the behavior, validation, error classification, or return value that the test claims to verify.
- Use mocks only to provide facts or failures owned by collaborators outside the subject. The real subject must consume that input and produce the asserted decision, transformation, cleanup, rollback, or observable interaction.
- Treat an exception produced by a mocked collaborator as evidence only of the caller's propagation, mapping, cleanup, or transport behavior. In a Controller test, a mocked Service exception proves transport mapping only; prove a Service-owned negative rule with either a focused test using the real Service or an integration/API test that traverses it.
- For a test claimed as evidence of a bug fix, first run the same focused command against the buggy state when possible. If replay is not viable, make one targeted mutation that breaks the repaired guard, branch, mapping, or state transition. Record `buggy or mutated -> FAIL` and `candidate -> PASS`; a test that stays green does not prove the repair.
- When no correct seam can reach the real defect, record that limitation instead of substituting a self-fulfilling mock test. Test counts, coverage percentages, layer checklists, and an all-green suite are not substitutes for evidence.

### Replacement And Cleanup

- When a new implementation replaces an old one, remove the old class, method, component, route, type, configuration, and tests. Do not maintain parallel implementations without an explicit compatibility requirement.
- When renaming a concept, update its filenames, exports, references, routes, types, messages, tests, and generated declarations. Do not mix old and new terminology.
- Remove temporary scripts, diagnostic code, transition configuration, commented-out code, and unused implementations before completing the task.
- Do not keep aliases, dual-format readers, or legacy entry points unless a current compatibility requirement explicitly needs them.
- Search for all references after deleting or renaming code and verify that no stale path remains.

### Single Source Of Truth

- Give each concept one canonical name, one authoritative type or definition, one configuration source, and one primary execution path.
- Centralize constants, enums, defaults, supported-value collections, and shared rules at their owning boundary; import them elsewhere instead of redeclaring them.
- Store state at the source closest to the fact. Do not mirror the same state across components, stores, routes, caches, or persistence without a synchronization requirement.
- Do not duplicate configuration across source code, environment files, launch scripts, IDE settings, and documentation.
- Derive presentation data at the appropriate output boundary instead of persisting it beside its canonical source value.

### Naming

- Name classes, methods, variables, and components after their responsibility or behavior, not an incidental implementation detail.
- Use clear verbs for operations, such as `validate`, `create`, `remove`, and `resolve`.
- Avoid redundant type words in names when the parameter or return type already communicates them.
- Name injected dependencies by their precise role: retain `Dao`, `Mapper`, `Client`, or `Store` suffixes for concrete adapters; reserve plural aliases for actual collections, multiplexers, or established unambiguous domain capabilities. A deep module dependency may use a concise domain capability name when it does not conceal a concrete adapter.
- Prefer stable domain or protocol terms over vendor, framework, or infrastructure brand names in project-owned public interfaces.
- Use abbreviations only when the repository already uses the same canonical form.

### TypeScript And Vue

- Type state, service, and API boundaries once and let callers infer them. Avoid `any`, double assertions, unjustified non-null assertions, and repeated call-site generics that hide an owning-model defect.
- Use `<script setup lang="ts">` for Vue components and the framework's supported lifecycle. A wrapper must preserve every prop, attribute, event, and slot it does not deliberately own.
- Use `async`/`await` for sequential TypeScript workflows and clear error propagation. Use Promise combinators such as `Promise.all` or `Promise.allSettled` when operations are intentionally concurrent; do not serialize independent work merely to avoid a Promise combinator.
- Give icon-only and custom interactive controls accessible names and native-equivalent keyboard behavior, and keep user-facing text in the owning localization resources.
- BEM applies only to new or changed semantic CSS classes in project-owned Vue code:
  - **Project-owned Vue code** means all files under `apps/mobile/src/**`; the Admin business feature paths `apps/admin/src/views/content/**`, `apps/admin/src/views/customer/**`, `apps/admin/src/views/finance/**`, `apps/admin/src/views/market/**`, `apps/admin/src/views/setting/**`, `apps/admin/src/views/setting-log/**`, and `apps/admin/src/views/system/**`; and any new Vue component or semantic class that a Fission change introduces outside those paths. Existing classes under `apps/admin/src/views/_core/**`, `apps/admin/src/views/dashboard/**`, `packages/**`, `internal/**`, and `scripts/**` remain upstream-managed and are not renamed solely for BEM compliance.
  - **New or changed** means the current task adds the class token, renames it, changes its selector, or changes the template/style relationship that it represents. Editing the same file, template, script, or nearby styles without changing that class does not bring the existing class into scope.
  - **Semantic CSS class** means a manually named class backed by project-owned CSS that represents a component block, element, or modifier. Tailwind and other utility tokens, framework-generated classes, third-party class contracts, consumer-supplied class props, and untouched upstream classes are outside this definition.
  - **Required form** is kebab-case BEM: `block`, `block__element`, or `block--modifier`. Use utilities only for one-off layout or sizing that has no meaningful semantic class.

### Module Boundaries

- Place code in the module that owns the responsibility; do not copy state or implementation across modules merely for caller convenience.
- Keep UI entry points focused on interaction and presentation. Put reusable business rules in the owning service or domain boundary.
- Keep controllers and page components thin. They should parse or present data and delegate substantive workflows.
- Generic utilities must not depend on a concrete page, route, store, or UI component.
- Collaborate across modules through explicit public interfaces rather than importing another module's internal implementation.
- Similar behavior alone does not justify a shared dependency. Extract only behavior that is stable and genuinely independent of its callers.

### Control Flow And Errors

- Restore loading, locking, and other temporary state with `finally` when cleanup must happen on every outcome.
- Catch only errors that the current layer can handle. Propagate errors that require a higher-level decision.
- Do not use empty catches, silent fallbacks, or default-success behavior that conceals failure.
- Use the owning framework's validation, submission, persistence, and lifecycle flow rather than manually composing duplicate steps at each caller.
- Handle transaction boundaries, idempotency, and failure ordering in the layer that owns data consistency.

### Sensitive Information

- Keep passwords, credentials, session tokens, signatures, raw internal errors, and rejected sensitive input out of URLs, user responses, ordinary logs, and state that does not need them.
- Submit an optional password or secret update only when the user explicitly enters a new value in the current interaction. Do not trim or echo it, and do not reuse a previously loaded or cached value.

### Comments And Documentation

- Write comments only for constraints, reasons, or tradeoffs that are not evident from the code. Do not narrate straightforward statements.
- Do not preserve deleted implementations in comments.
- Put execution rules in `AGENTS.md`, domain terminology in `CONTEXT.md`, and durable architectural decisions in ADRs.
- Do not implement agent, editor, IDE, or local workflow requirements as application runtime behavior.

### Completion Criteria

- Inspect adjacent code and search for an existing capability before adding a new implementation.
- After replacing or renaming code, verify that the complete old reference chain has been removed.
- Run the owning module's formatter, static analysis, type checks, and tests in proportion to the change.
- Use `pnpm test` for the standard repository test entry covering workspace Vitest, Mobile, and fast Server tests. Use `pnpm verify` for the complete verification stage covering the Testcontainers-backed Server suite and full-stack browser tests; use `pnpm verify:server` only when Server verification is needed independently.
- Do not make checks pass by disabling rules, ignoring errors, or widening type escapes.
- Ensure the final diff contains no unrelated refactor, temporary artifact, generated noise, or accidental configuration rollback.

## Issue Tracker

- Issues and PRDs are tracked in GitHub Issues through `gh`. See [`docs/agents/issue-tracker.md`](docs/agents/issue-tracker.md).
- Use the canonical triage labels documented in [`docs/agents/triage-labels.md`](docs/agents/triage-labels.md).

## Agent Development Ports

- Use `pnpm dev` for a full-stack development launch. The repository launcher reads each owning starting port, selects the first available port at or above it, passes process-scoped overrides to the three services, propagates the selected Server port to both frontend proxies, and reports the actual URLs.
- Treat the owning configuration as the starting port: `VITE_PORT` in Admin `.env.development`, `VITE_APP_PORT` in Mobile `.env.development`, and `server.port` in Server `application.yml`.
- Immediately before starting a service, inspect the starting port and then each successive integer port until the first available port is found. Never terminate an existing process merely to free a port.
- Start the service on the selected port through a transient launch override, such as Vite's `--port` option or Spring Boot's process-scoped `SERVER_PORT`; do not edit application configuration to record the temporary choice. Report the actual port used.
- When using `pnpm dev:admin`, `pnpm dev:mobile`, or `pnpm dev:server` individually, apply these rules manually and propagate the selected backend port with process-scoped overrides: Admin uses `E2E_API_TARGET=http://localhost:<port>`, while Mobile uses `VITE_APP_PROXY_TARGET_PORT=<port>`. If another consumer has no such override, report the unresolved proxy mismatch instead of terminating the original listener or editing application configuration.

## Git And Delivery

- Leave changes uncommitted unless the user explicitly requests a commit.
- When a commit is requested, use `pnpm run commit`; never invoke `git commit` directly.
- Do not push or create or update a pull request unless the user explicitly requests remote delivery.
- Remote delivery must use a pull request. Never push directly to `main` or another target branch; default the PR base to `main` unless the user specifies otherwise.
- Never commit credentials. Git's `skip-worktree` flag is a local working-tree hint, not a delivery or security boundary.
