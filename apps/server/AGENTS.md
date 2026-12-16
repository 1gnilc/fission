# Server instructions

## Access boundaries

- Keep application adapters under `com.gnilc.fission.*` and the reusable `gnilc-auth` modules application-neutral.
- Keep authentication, authorization, and denial handling separate. Pass only authorization facts into `AccessContext`. Keep runtime objects in adapters or denial handlers.
- Scope permission providers to the applicable access environment. Use the session manager for the controller's identity domain and keep token handling there.

## API and persistence

- Keep DAOs and BOs out of HTTP handler signatures. Delegate persistence through services. Use request DTOs and response VOs.
- Preserve existing HTTP methods unless a contract change is requested. Default new handlers to POST with a JSON request DTO. Support GET and POST for provider callbacks.
- Use `R.code` for business results and the HTTP transport for response status.
- Use Lombok `@Data` for DTOs and VOs. Reserve `@Value` for immutable internal carriers. Avoid Java records for POJOs and transport types.
- Give persisted and JSON-facing enums explicit, stable protocol values and parsers independent of Java constant names.
- When a full update must clear a nullable BO field, use MyBatis-Plus `FieldStrategy.ALWAYS` on that field.

## Verification

Before writing, changing, reviewing, or running Server tests, read the [test evidence guide](../../docs/test/testing-guide.md) and [test strategy](../../docs/test/test-strategy.md).
