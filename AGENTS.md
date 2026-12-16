# Repository agent instructions

## Scope and authority

- Before editing a subtree, check for a nearer `AGENTS.md`. Its rules supplement these instructions and take precedence within that subtree. Follow linked guides within their stated scope.
- **Code is authoritative for current behavior.** Trace the relevant implementation when documentation disagrees and correct stale descriptions. Use confirmed requirements to decide what to change and tests to verify it.
- Before changing domain behavior or terminology, read the [context index](CONTEXT.md) and each glossary that owns the affected terms. Follow the [glossary guide](docs/agents/domain.md) when editing vocabulary.
- Before changing Admin APIs, Permissions, Menus, Button Menu access codes, pages, Setting groups, or managed workflows, follow [Role design](docs/role/role-design.md). Account for every affected access target before implementation.
- Keep one `AGENTS.md` for engineering instructions and one `CONTEXT.md` for vocabulary at the root and per independently managed large module. Use these filenames exclusively. Translate in conversation and avoid localized or tool-specific copies. See [agent setup](docs/agents/instruction-files.md).
- Add a rule only when it has current evidence, a single owner, and an observable failure. Narrow or retire it when a second legitimate exception appears.

## Scope of work

- Base design choices, questions, tests, and implementation on an explicit requirement, accepted issue or specification, demonstrated contract violation, failing test, or observed incident or data condition.
- Exclude speculative features, failure modes, recovery paths, and compatibility layers. Preserve established failure reporting, rollback, and cleanup.
- Inspect adjacent code and reuse existing capabilities. Add abstractions only to remove real duplication, reduce complexity, or enforce a module boundary.
- Replace superseded implementations completely unless compatibility is required. Update names across files, exports, routes, types, messages, tests, and generated declarations. Search for stale references.
- Keep changes scoped. Remove temporary artifacts, diagnostic code, and commented-out implementations. Keep editor and agent workflows out of runtime code.

## Code and data ownership

- Keep one canonical name, definition, configuration source, and execution path per concept. Import shared rules, constants, and defaults from their owner.
- Keep state at its source. Derive display values at presentation time. Duplicate state only when synchronization is required.
- Use public interfaces across modules. Keep reusable business rules in the owning service and generic utilities independent of pages, stores, and UI components.
- Delegate workflows from controllers and pages. Use the framework's validation, submission, persistence, and lifecycle mechanisms.
- Keep transactions, idempotency, and failure ordering with the data owner. Restore temporary state in `finally`. Catch errors only where they can be handled and propagate other failures.
- Name operations with precise verbs and use domain or protocol terms in public interfaces. Use established abbreviations only. Keep `Dao`, `Mapper`, `Client`, and `Store` suffixes for concrete adapters. Reserve plural aliases for collections and established aggregate capabilities.
- Comment only on constraints or reasons the code cannot express clearly.

## TypeScript and Vue

- Type state, service, and API boundaries once. Let callers infer types. Avoid `any`, double assertions, unjustified non-null assertions, and repeated call-site generics.
- Use `<script setup lang="ts">`. Forward every prop, attribute, event, and slot a wrapper does not own.
- Use `async` and `await` for sequential work and Promise combinators for intentional concurrency.
- Give custom and icon-only controls accessible names and native-equivalent keyboard behavior. Keep user-facing text in localization resources.
- Use kebab-case BEM for semantic classes you add, rename, or change through selectors or template bindings. Use `block`, `block__element`, or `block--modifier`.
  - Apply this to `apps/mobile/src/**`, Admin views under `apps/admin/src/views/{content,customer,finance,market,setting,setting-log,system}/**`, and new project-owned Vue components or semantic classes elsewhere.
  - Leave untouched classes and upstream code alone. Exclude framework, third-party, and consumer-supplied classes. Use utilities for one-off layout or sizing.

## Sensitive information

- Keep credentials, tokens, signatures, raw internal errors, and rejected sensitive input out of URLs, responses, ordinary logs, and unnecessary state.
- Submit optional password or secret changes only when the user enters a new value in the current interaction. Never trim, echo, or reuse a loaded or cached secret.

## Test evidence gate

- For every test added, changed, or cited, identify the observable contract, a realistic regression it catches, the lightest sufficient test layer, and any stronger existing evidence.
- Exercise the real subject. Mock only external facts and failures. A mock's exception proves the caller's handling of that error. Test the rule that produces it through its real owner.
- Add another test layer only for distinct evidence, such as cross-component wiring, fault injection, or infrastructure semantics.
- For a bug fix, run the same focused check on the buggy and repaired states. If replay is impractical, mutate the repaired branch to reproduce the failure. Record `buggy or mutated -> FAIL` and `candidate -> PASS`. Report any gap if the defect cannot be reached.

## Verification

- Run formatting, static analysis, type checks, and tests in proportion to the change. Preserve checks and type safety. Inspect the final diff for unrelated edits, generated noise, and configuration changes.
- Use `pnpm test` for workspace, Mobile, and fast Server tests. Use `pnpm verify` for full verification including Testcontainers and browser tests, or `pnpm verify:server` for Server verification alone.

## Development ports

- Use `pnpm dev` for a full-stack launch. Report the actual service URLs.
- For individual launches, start at Admin `VITE_PORT` or Mobile `VITE_APP_PORT` in the app's `.env.development`, or Server `server.port` in `application.yml`. Immediately before launch, check consecutive ports and use the first free one.
- Pass temporary overrides through `--port` or `SERVER_PORT`. Leave existing listeners and configuration files intact.
- Point Admin at `E2E_API_TARGET=http://localhost:<port>` and Mobile at `VITE_APP_PROXY_TARGET_PORT=<port>` using the selected Server port. Report any unresolved proxy mismatch.

## Issues and delivery

- Manage issues and PRDs through [GitHub Issues](docs/agents/issue-tracker.md) with the [repository triage labels](docs/agents/triage-labels.md).
- Leave changes uncommitted unless explicitly requested. Use `pnpm run commit` for requested commits. Never invoke `git commit` directly or commit credentials. `skip-worktree` offers no protection against delivery.
- Push or create or update a pull request only on explicit request. Deliver through a pull request targeting `main` unless the user specifies another base. Never push directly to a target branch.
