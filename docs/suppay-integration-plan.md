# Suppay Payment Provider Integration Plan

## Status

Incomplete and unavailable as of 2026-08-26. Implementation work exists on branch `codex/redesign-provider-payments`, but Suppay must not be enabled or used for real Collection or Transfer operations until its live Provider behavior is confirmed and this status is explicitly changed. See [`docs/channel/suppay/README.md`](channel/suppay/README.md).

## Confirmed Protocol Boundaries

- One Payment Channel `providerChannelCode` is the Suppay `payCode` used by both Collection and Transfer.
- Collection initiation succeeds when the signed and bound synchronous response has `code=SUCCESS` and `msg=success`; synchronous `tradeResult` is unused and may be null.
- A successful Collection Callback (`tradeResult=1`) guarantees that the full `orderAmount` was received. The same value is bound to both Collection Amount and Collected Amount after it matches the local Payment Transaction amount.
- Callback signatures are mandatory under ADR-0024.
- Collection Callback `orderAmount` keeps its decoded raw representation (including valid thousands separators) for signature verification and is normalized only afterward for numeric binding.
- Signing uses URL-decoded UTF-8 field values before Form encoding, ASCII field-name ordering, lower-case MD5 output, and case-insensitive hexadecimal verification.
- Collection initiation response signing preserves a present null/empty `tradeResult` as `tradeResult=`; other null/empty fields keep the normal exclusion rule.
- Transfer requests and Transfer Callbacks use the Transfer Secret. A Transfer initiation response uses the selected Payment Channel's currently configured Collection Secret directly; this Suppay-specific rule does not apply to requests, Callbacks, or other Providers. No additional Payment Transaction secret snapshot is stored, so a retry observes Collection Secret rotation.
- A Transfer initiation response containing the string `msg="null"` signs that literal non-empty value; it is distinct from JSON `null`.
- `sign` never participates in signing. Transfer Callback `message` is the only additional exclusion.
- Collection and Transfer order queries are unsupported and must fail before rate limiting or Provider I/O.
- Balance `querydate` uses UTC `yyyy-MM-dd HH:mm:ss`.
- Balance `balance` is Available Balance. Total Balance and Frozen Balance remain unknown.
- Suppay Provider Bank Codes come only from the committed Provider Bank Code model and are frozen into the Transfer Attempt Payment Transaction.

## Architecture

`SuppayPaymentChannelStrategy` implements `PaymentChannelStrategy` directly. It does not inherit `AbstractMchMd5PaymentChannelStrategy`, which remains the NekPay/WatchPay protocol-family template.

Protocol-neutral execution is shared by composition:

```text
PaymentChannelStrategy
├── AbstractMchMd5PaymentChannelStrategy
│   ├── NekPayPaymentChannelStrategy
│   └── WatchPayPaymentChannelStrategy
└── SuppayPaymentChannelStrategy
    ├── ProviderInitiationExchange
    ├── ProviderCallbackExecutor
    ├── PaymentProviderHttpClient
    ├── MchMd5Signer
    └── Payment Sub-Transaction Application
```

The existing Abstract must not gain Suppay-specific flags, synthetic field aliases before verification, or widened protocol hooks.

## Implementation Sequence

### 1. Protect and extract shared execution

- Add characterization tests for current NekPay/WatchPay initiation audit and Callback finalization behavior.
- Extract `ProviderInitiationExchange` to preserve Request-before-I/O and Response-before-parse ordering.
- Extract `ProviderCallbackExecutor` to preserve bounded capture, one Callback Log append, and one ACK attempt.
- Make the existing Abstract delegate to these components without changing its protocol fields or outcome semantics.
- Run all NekPay/WatchPay strategy tests before adding Suppay.

### 2. Implement Suppay strategy

- Add `strategy/provider/suppay/SuppayPaymentChannelStrategy` and its isolated behavior tests.
- Implement Collection request, signed response validation, merchant/order/amount/payCode binding, Checkout URL result mapping, and full-amount success Callback.
- Implement Transfer request with snapshotted Provider Bank Code, payee-name validation, signed response binding, accepted status `tradeResult=0`, and success/failure Callback mapping.
- Require POST Form Callback transport, reject JSON/text, and accept missing Content-Type only for complete single-valued Form fields.
- Treat pre-I/O validation as NotSent. Treat transport, non-2xx, invalid JSON, signature/binding failures, `code=FAIL`, and unknown Transfer initiation states as Uncertain. A signed and bound Collection response whose `msg` is not `success` is Rejected; synchronous Collection `tradeResult` is ignored.

### 3. Query and balance contracts

- Make Transfer order query default to Unsupported, symmetric with Collection query, or have Suppay throw immediately with identical behavior.
- Implement Suppay balance request signing with current Query Endpoint/Secret and UTC `querydate`.
- Verify `code`, `sign`, `mch_id`, and `balance`.
- Return `totalAmount=null`, `frozenAmount=null`, and `availableAmount=balance`; persist only Available Balance.
- Update Admin API types and presentation so unavailable Total/Frozen values render localized “Unknown”.

### 4. Provider and bank operations

- Remove the temporary Admin Payment Channel filter that hides Suppay once the Strategy bean exists.
- Preserve the existing Payment Channel Drawer width customization.
- Generate an Admin atomic-import JSON artifact from the 61-row Suppay bank table using `provider=suppay`.
- Do not seed or infer Provider Bank Codes. A Payment Bank without a Suppay mapping is incompatible with Suppay Transfer Channels.

### 5. Domain documentation

- Add Suppay to the Payment Provider supported values.
- Update Collection Outcome wording for Suppay.
- Record that Suppay successful Collection Callback `orderAmount` is the confirmed full Collected Amount.
- Keep Provider Bank Code architecture owned by ADR-0034; no new ADR is required for the protocol adapter.

## Verification

- Verify all eight documented Suppay request/response/Callback signature vectors as fixed literals.
- Test exact request fields, absence of `sign_type/signType`, URL encoding order, upper-case signature verification, Callback `message` exclusion, and payee-name validation before I/O.
- Test merchant, local order, Provider order, payCode, amount, and Callback path binding failures.
- Test Callback APPLIED, DUPLICATE, CONFLICT, INVALID, processing failure, log failure, and single ACK behavior.
- Test both order queries are Unsupported before rate limiting and HTTP.
- Test balance exposes and persists only Available Balance.
- Run Suppay, NekPay, WatchPay, Payment Query, Payment Channel, Withdrawal Transfer, Provider Bank Code, and Admin targeted tests.
- Run repository formatter/static checks, `mvn -f apps/server/pom.xml test`, `pnpm test`, and `pnpm verify:server` when Docker is available.
- All Provider interactions remain mocked; implementation verification must not call the real Suppay service.

## Delivery Constraints

- Preserve unrelated working-tree changes, including `docs/channel/shpay/` and the Payment Channel Drawer width change.
- Do not add real production credentials.
- Leave changes uncommitted and do not push unless explicitly requested.
