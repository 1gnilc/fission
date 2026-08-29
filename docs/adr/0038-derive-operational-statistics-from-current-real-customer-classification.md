# Derive Operational Statistics from Current Real Customer Classification

Classify every Customer with an Admin-managed Real Customer flag that defaults to true. The flag participates only in Admin Operational Statistics: every statistics query joins the current Customer row and excludes a Customer whose current classification is not real. Changing the flag therefore removes or restores that Customer's complete historical contribution without rewriting Customer, finance, referral, market, Ledger, or Payment records. Customer access, Referral Relationships, qualification, tier progression, rewards, and financial processing remain unchanged. Disabled real Customers retain their historical contribution, while Current Online Customers must also be enabled.

Use the successful Collection Payment Sub-Transaction as the Deposit facts for both Customer count and amount. Provider callbacks and Admin Deposit Completion participate equally, REPEAT payments contribute their exact amount, and Deposit Gift does not. A First Deposit Customer is a Customer whose earliest successful Collection Payment Sub-Transaction falls in the queried interval. Use final paid Withdrawal requested amount and its Paid Time for Withdrawal amount, and use Product Ledger EARNING creation facts for Work Earning amount.

Retain Current Online Presence in Redis with its accepted fifteen-minute TTL. Persist one Customer Activity Hour for each Customer and UTC hour in which the existing `CustomerPresenceService.touch` flow runs. The unique Customer/hour fact supports durable range distinct counts and hourly or daily trends without persisting duplicate activity events. It is append-only application evidence with creation time but no update or logical-deletion fields. Activity facts are retained indefinitely and begin at deployment; no pre-deployment activity history is invented.

Admin converts displayed local range inputs to UTC instants before querying. Operational Statistics and existing Admin time filters use inclusive start and end instants. Trend buckets align to natural hours or natural days in the selected display time zone, with only the first and last buckets clipped to the requested interval. The Statistics page limits hourly ranges to seven elapsed days and daily ranges to ninety local calendar days, fills missing buckets with zeroes, and computes distinct Customers independently for the whole interval and for each trend bucket. A Customer Activity Hour participates when its UTC-hour interval intersects the requested range or trend bucket; this makes the accepted hourly precision explicit for partial-hour inputs. Consequently, bucket counts are not additive interval totals.

Access to Operational Statistics requires the independent built-in `statistics:viewer` role. Admin has one `/dashboard` route: that role selects the Statistics Dashboard component and authorizes its APIs, while Admin Users without it receive the Default Dashboard component. The role has no separate menu or route, and `homePath` remains the sole default-home source.

---

status: accepted
---
