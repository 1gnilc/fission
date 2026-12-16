# Agent setup

Start with the [repository instructions](../../AGENTS.md). Check which module instructions the host has loaded, especially when a task spans several modules.

## Codex

Codex discovers instructions along the path to its starting directory. A session started at the repository root needs to read each affected module's instructions before editing it.

See [Custom instructions with AGENTS.md](https://learn.chatgpt.com/docs/agent-configuration/agents-md).

## Other hosts

For hosts that do not discover `AGENTS.md`, configure the host or prompt it to read the root file and applicable module files in that order. For example, a task in Admin uses [root instructions](../../AGENTS.md) followed by [Admin instructions](../../apps/admin/AGENTS.md).

See [Claude Code memory](https://code.claude.com/docs/en/memory#agentsmd) for Claude Code's discovery rules.
