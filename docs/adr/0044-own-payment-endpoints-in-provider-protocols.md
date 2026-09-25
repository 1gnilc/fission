---
status: accepted
---

# Own Payment Endpoints in Provider protocols

The integrated Payment Providers define their operation addresses as protocol facts. Make the Provider implementation the single owner of these addresses instead of requiring Admin to copy them into every Payment Channel. Remove editable operation URLs from Payment Channel forms, APIs, and persistence; retain Merchant ID, Provider App ID or the Collection and Transfer Channel Codes, credentials, title, priority, and enablement as merchant configuration. Do not infer an unsupported operation from another Provider's URL pattern.

Continue freezing the resolved initiation Endpoint in each Payment Transaction. It records the destination used by that attempt and remains authoritative for a retry; existing transaction snapshots are not rewritten when channel configuration columns are removed. Query operations use the Provider-owned address selected for that operation. Existing callback routing, signature verification, financial state transitions, and query rate limits remain in their owning flows.

Retain every existing operation-specific secret. A supported query is configured only when its own secret is present; never infer a secret from another operation. Query availability follows the presence of its secret without a separate enable switch or API flag. Leaving a secret input empty preserves an existing secret; on creation it leaves that optional query unconfigured. This replaces ADR-0043's configurable-endpoint requirement while retaining its enabled-channel priority order, one synchronization source per Provider, and no fallback to another source after failure.

Admin access stays within the existing Payment Channel management module and its create/update targets. There are no new Permissions, Menus, or Role grants.
