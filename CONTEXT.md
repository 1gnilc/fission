# Context Index

Fission organizes its shared language into two business contexts plus vocabulary shared by their Server implementation. This index routes vocabulary ownership; a code path may implement behavior owned by more than one business context.

## Business Contexts

- [Admin System](apps/admin/CONTEXT.md): owns operator-facing identity, access, content, Customer, finance, market, and Setting administration vocabulary.
- [Customer Platform](apps/mobile/CONTEXT.md): owns Customer identity and the content, finance, market, and referral model delivered through Mobile and administered through Admin.

## Shared Vocabulary

- [Shared Server](apps/server/CONTEXT.md): owns backend access, Managed Image, Setting, and request-boundary terms used across the business contexts. It is not a separate business context.

## Decision Guides

- [Admin Management Role Design Tree](docs/role/admin-management-role-design-tree.md): routes every new or changed Admin API, Permission, Menu, access code, or managed feature into an existing module, a confirmed module split, or a Custom Role before implementation.

## Relationships

- **Shared Server -> Admin System and Customer Platform**: the Server authoritatively enforces application APIs and business invariants while each business context owns its domain language.
- **Admin System -> Customer Platform**: Admin manages selected Customer Platform resources and operations without making an Admin User a Customer or bypassing Server enforcement.
- **Customer Platform and Admin System**: Customers and Admin Users are distinct identities and do not share an application session contract.
- **Editorial content flow**: Admin authors content, the Server resolves applicable localized content, and Mobile presents it to Customers.
- **Dynamic internationalization -> business resources**: messages supply optional display text and never own the menus or other resources that reference their Message Keys.
