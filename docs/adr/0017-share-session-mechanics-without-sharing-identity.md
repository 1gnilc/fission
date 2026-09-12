# Share session mechanics without sharing identity

Admin and Customer session managers share opaque-token issuance and atomic Redis token-pair operations, with separate token prefixes and namespaces. Each authentication entry recognizes its own identity domain.

Refresh replaces the paired access token while retaining the refresh token and its remaining lifetime; only one concurrent refresh of an old pair succeeds. Logout atomically removes the refresh token and its current access token. Separate logins create separate sessions.

Sharing these mechanics removes duplicated concurrency-sensitive behavior while keeping identity and session policies independent. The implementation lives in `com.gnilc.fission.session`.
