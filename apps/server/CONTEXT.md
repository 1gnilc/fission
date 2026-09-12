# Shared Server Concepts

The Server implements the [Admin System](../admin/CONTEXT.md) and [Customer Platform](../mobile/CONTEXT.md). These terms are shared by both.

**Managed Image**: An uploaded image confirmed as available for application use.

**Image Object Key**: A Managed Image's stable storage identity, retained by business resources independently of its presentation URL. The storage decision is in [ADR-0019](../../docs/adr/0019-manage-images-by-s3-object-key.md).

**Setting**: A runtime business rule identified by a fixed name, distinct from deployment configuration or a temporary feature flag.

**Setting Log**: The historical evidence of one Setting change, including its old and new values, administrator, and time.

**Public Access Permission**: An RBAC permission available without a role binding, including to anonymous access; it does not grant navigation visibility.

**Client Business String**: A submitted business value whose exact representation matters, including the distinction between null, empty, and whitespace-only input. Numeric values have their own field contracts; see [ADR-0022](../../docs/adr/0022-validate-client-business-strings-without-normalization.md).
