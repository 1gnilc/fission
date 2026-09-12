# Separate Customer and Admin identities

Customers and Admin Users have distinct account records, endpoints, token formats, Redis sessions, and default roles. Customer login does not grant administrator identity or default access.

Both account types reference separate subjects in one global RBAC domain. Any explicitly bound role is an authoritative grant, independent of the token's identity domain. Identity separation therefore avoids separate role universes or token-based path filtering while preserving independent session contracts.
