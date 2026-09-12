# Admin Development

Admin uses Vben and Element Plus. Prefer the existing form, Drawer, Grid, and request capabilities when working in this UI; `#/adapter/form` is the form integration entry.

- Navigation comes from the Server and resolves components through the existing `views/**/*.vue` page map. Menu access codes control visibility; API Permissions enforce access.
- Runtime/session APIs live in `src/api/core`; management-resource APIs live in `src/api/system`.
- The shared request client owns common error presentation and locale handling.
- [Role Design](../../docs/role/role-design.md) describes the current role catalog and where its grants are maintained.
