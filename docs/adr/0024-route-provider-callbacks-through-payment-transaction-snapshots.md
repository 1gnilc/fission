---
status: accepted
---

# Route Provider callbacks through Payment Transaction snapshots

Give every Collection Callback URL and Transfer Callback URL the local Payment Transaction Number as a path parameter. Treat that parameter as untrusted lookup input: validate its format, load the local Payment Transaction, require that its Payment Operation matches the callback endpoint, and select the Payment Channel Strategy from the immutable Payment Channel Snapshot's Payment Provider.

Strategy selection happens before callback verification. After selection, pass the original `HttpServletRequest` and `HttpServletResponse` to the Strategy without pre-reading or assuming a transport format. The Strategy owns query, form, body, or stream extraction; verifies the signature with the operation-specific snapshot secret; validates the callback merchant transaction reference against the path Payment Transaction Number; and only then invokes the corresponding Collection Callback Processor or Transfer Callback Processor.

Do not select a Strategy from Callback Payload fields or from Provider Channel Code alone. Callback Payload cannot be verified until its Strategy is known, while Provider Channel Code is unique only together with Payment Provider. Collection Initiation resolves an explicit Payment Channel ID; Transfer Initiation resolves the current enabled Payment Channel through the immutable Payment Provider and Provider Channel Code snapshotted in the Withdrawal. In both cases, Payment Provider remains the sole Strategy Registry key.
