---
status: accepted
---

# Route Provider callbacks through Payment Transaction snapshots

Give every Collection Callback URL and Transfer Callback URL the local Payment Transaction Number as a path parameter. Treat that parameter as untrusted lookup input: validate its format, load the local Payment Transaction, require that its Payment Operation matches the callback endpoint, and select the Payment Channel Strategy from the immutable Payment Channel Snapshot's Payment Provider.

Strategy selection happens before callback verification. After selection, pass the original `HttpServletRequest` and `HttpServletResponse` to the Strategy without pre-reading or assuming a transport format. The Strategy owns query, form, body, or stream extraction; verifies the signature with the operation-specific snapshot secret; validates the callback merchant transaction reference against the path Payment Transaction Number; and only then invokes the corresponding Collection Callback Processor or Transfer Callback Processor.

Expose each Provider callback route through both GET and POST because Provider transports may send query parameters or form/body data. This is an explicit exception to the application's POST-only handler convention. Both methods have separate public permission records, while the Controller delegates the untouched Servlet exchange through the same operation-specific Router.

Keep Collection Callback routing and Transfer Callback routing as separate application flows. Each has its own Controller and Router; do not merge them behind a shared Dispatcher, Payment Operation branch, or callback-type switch. A shared Route Resolver may validate the path Payment Transaction Number, load the Payment Transaction Snapshot, require the expected Payment Operation, and select the Strategy by the trusted Payment Provider. It must not read Callback Payload, construct operation-specific Callback Contexts, invoke a Strategy, or write Provider-specific acknowledgements.

Before Strategy selection, the routing modules own generic rejection responses for invalid, unavailable, or unsupported routes. Once a Strategy is invoked, it exclusively owns `HttpServletResponse`, including protocol validation failures, processing failures, Callback Log failures, and the Provider acknowledgement. An outer module must not catch a Strategy failure and attempt a second response.

Callback Contexts use operation-specific Callback Configs containing only Merchant ID and Secret. They do not reuse Initiation Configs or require Provider Channel Code and Endpoint. They also carry the trusted Payment Transaction ID so the Strategy can append the Provider Callback Log without querying the Payment Transaction again.

Do not select a Strategy from Callback Payload fields or from Provider Channel Code alone. Callback Payload cannot be verified until its Strategy is known, while configured channel codes are scoped by Provider and operation and do not identify an immutable transaction. Collection Initiation resolves an explicit Payment Channel ID, and Payment Provider remains the sole Strategy Registry key. [ADR-0046](0046-separate-collection-and-transfer-channel-codes.md) defines the separate operation configuration codes while retaining one selected code per transaction snapshot.

ADR-0027 supersedes this ADR's former Transfer Initiation channel-resolution rule: each Transfer Attempt now freezes the Payment Channel explicitly selected by Admin instead of resolving one through Payment Provider and Provider Channel Code snapshotted in the Withdrawal. The Callback Snapshot routing decisions in this ADR remain accepted.

ADR-0035 supersedes this ADR's operation-specific Callback Processor seam with Payment Sub-Transaction application. Routing, snapshot validation, raw Servlet exchange ownership, and Strategy-owned acknowledgements remain accepted.
