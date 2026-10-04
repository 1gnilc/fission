---
status: accepted
---

# Identify merchant-only Payment Channels by Merchant ID

Allpay identifies its integration through the `account` merchant identity and defines neither operation channel codes nor an App ID. Use Payment Provider plus Merchant ID as the unique identity for Allpay Payment Channels, enforced by service validation and a database constraint. Leave both operation channel codes and App ID absent rather than duplicating Merchant ID into an artificial routing code. Merchant ID remains editable through the existing Payment Channel management capability; initiated transactions retain their immutable snapshots.

This extends ADR-0046 with the merchant-only configuration demonstrated by Allpay. App-based and fixed-code Providers keep their existing configuration and uniqueness rules. Shared initiation carriers permit absent routing identities, while each Provider validates the fields its protocol requires. No new Admin access targets or Role grants are introduced.
