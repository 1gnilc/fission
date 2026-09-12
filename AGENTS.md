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
- Workspace dependency versions come from the root catalog; formatting and lint configuration own mechanical style.

## Development

- `pnpm dev` starts the full stack, selects available ports, and connects frontend proxies. Leave existing services running; use transient port overrides for individual launches.
- Verification is proportional to the change. `pnpm test` covers workspace, Mobile, and fast Server tests; `pnpm verify` adds Server infrastructure tests and full-stack browser tests. Other focused commands are in `package.json`.
- Report what was actually checked and any unresolved limitations.
- Issues and PRDs live in GitHub Issues, accessed through `gh`; [triage labels](docs/agents/triage-labels.md) describe the project-specific workflow.

## Delivery

- Leave changes uncommitted until the user requests a commit. Use `pnpm run commit` for commits.
- Push and PR creation or updates require an explicit remote-delivery request. Deliver through a PR, defaulting its base to `main`; never push directly to the target branch.
