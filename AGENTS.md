# Working With Fission

Choose implementation and verification methods using your judgment. Challenge outdated code, documentation, and proposed designs, explain better alternatives, and keep implementation within the requested scope. Explain the impact of changes to business behavior or published contracts.

## Project And References

- Fission is a pnpm/Turborepo workspace with Admin and Mobile Vue applications and a Spring Boot/Maven Server.
- The root instructions apply repository-wide; module `AGENTS.md` files contain local additions. Keep these files in English and explain work to the user in Chinese.
- [CONTEXT.md](CONTEXT.md) introduces the business model. The [ADR index](docs/adr/README.md) records current decisions and historical alternatives. Consult relevant material as needed; neither existing code nor documentation is beyond reconsideration.

## Code Preferences

- Prefer responsibility-based names and cohesive features. Business names describe the feature; `Admin` remains appropriate for the actual administrator identity.
- Vue components use `<script setup lang="ts">`. Prefer inferred TypeScript types inside typed boundaries.
- For new or changed semantic classes in Fission-owned Vue UI, use kebab-case BEM: `block`, `block__element`, `block--modifier`. Existing upstream classes and utility or third-party tokens keep their conventions.
- Keep user-facing text in the owning localization resources. Comments explain non-obvious reasons.
- Write Fission-owned explanatory comments and database `COMMENT` text in Chinese, retaining necessary technical terms and identifiers. Document every business type and field with Javadoc/JSDoc.
- Keep simple field descriptions brief; explain units, precision, time zones, null semantics, and snapshots where relevant.
- Document inherited fields at their declaration, and synchronize related comments and database `COMMENT` text when business contracts change.
- Workspace dependency versions come from the root catalog; formatting and lint configuration own mechanical style.

## Contracts And Error Handling

- Before adding guards, defaults, compatibility branches, or exception handling, inspect the declared contract, data producer, callers, and existing error handling. Address established requirements rather than speculative failure cases.
- Validate untrusted input at the owning boundary. Use established internal contracts without repeating validation at every layer; retain authorization, resource ownership, state transition, concurrency, and idempotency checks with the business owner.
- Use defaults only when the contract permits absence and defines their meaning. Preserve invalid data, dependency failures, and failed operations as failures instead of converting them into zero, empty values, or other normal business results.
- Catch exceptions to recover state, translate failures, handle a protocol, or present an explicit failure state; otherwise propagate them to the existing handler. Preserve the cause when translating exceptions, prefer `finally` for cleanup alone, and reuse existing failure types and response contracts. Shared request error feedback does not handle or justify swallowing local programming errors.
- Reject missing or invalid required configuration at startup or feature activation without weak defaults. Apply trimming, case conversion, or format normalization only when the field or protocol contract requires it; preserve secrets and business strings as defined by their contracts.
- Degrade only for an established requirement, with an observable failure state and a recovery path. Keep absent data, loading failure, not-yet-loaded data, and uncertain outcomes distinct; a payment timeout does not establish payment failure.

## Development

- `pnpm dev` starts the full stack, selects available ports, and connects frontend proxies. Leave existing services running; use transient port overrides for individual launches.
- Verification is proportional to the change. `pnpm test` covers workspace, Mobile, and fast Server tests; `pnpm verify` adds Server infrastructure tests and full-stack browser tests. Other focused commands are in `package.json`.
- Report what was actually checked and any unresolved limitations.
- Issues and PRDs live in GitHub Issues, accessed through `gh`; [triage labels](docs/agents/triage-labels.md) describe the project-specific workflow.

## Delivery

- Leave changes uncommitted until the user requests a commit. Use `pnpm run commit` for commits.
- Push and PR creation or updates require an explicit remote-delivery request. Deliver through a PR, defaulting its base to `main`; never push directly to the target branch.
