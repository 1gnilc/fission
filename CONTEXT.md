# Fission Context

Fission provides a Customer platform for editorial content, deposits and withdrawals, earning products, and referral rewards. Admin operates these resources; the Server owns their business processing.

| Area | Business context |
| --- | --- |
| Admin identities, roles, navigation, and operator capabilities | [Admin System](apps/admin/CONTEXT.md) |
| Customer identity, content, finance, market, and referrals | [Customer Platform](apps/mobile/CONTEXT.md) |
| Shared image and Setting concepts | [Shared Server](apps/server/CONTEXT.md) |

Customer and Admin identities have separate sessions but participate in the same RBAC system. Admin management does not turn an administrator into a Customer.

The Customer Platform glossary describes business behavior implemented across all three applications. File location does not restrict a business concept to one client. Significant design choices and their reasons are in the [ADR index](docs/adr/README.md).
