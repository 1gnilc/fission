# Server Development

Server uses Spring Boot, MyBatis-Plus, and Lombok. Prefer `@Data` for mutable DTOs/VOs and `@Value` for internal immutable carriers.

- Application APIs conventionally use POST with JSON DTOs; published endpoints retain their methods, including Provider callbacks that accept GET and POST.
- `R.code` is a JSON business code, independent of HTTP status.
- Stored and exposed enums use explicit protocol values so Java renaming does not alter persisted or JSON values.
- MyBatis-Plus normally skips null fields in updates. Fields cleared by a full update use `FieldStrategy.ALWAYS`.
- `gnilc-auth` is application-neutral; Fission-specific identity and access adapters live under `com.gnilc.fission`.
- Database `COMMENT` changes belong in current-schema DDL and a new existing-database migration. Preserve historical migrations and verify both paths against isolated MySQL; deployment order is documented in [migrations](deploy/migrations/README.md).
- [Server test infrastructure](../../docs/test/test-strategy.md) explains Maven lanes and disposable MySQL/Redis services.
