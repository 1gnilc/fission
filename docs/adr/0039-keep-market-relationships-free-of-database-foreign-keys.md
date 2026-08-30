---
status: accepted
---

# Keep Market relationships free of database foreign keys

Store Product Category, Earning Product, Customer, Customer Earning Product Order, and Customer Earning Product Ledger Entry relationships as indexed identifiers without database foreign keys. Accepted Market workflows validate referenced records and commit related writes in one transaction; lookup and unique indexes plus CHECK constraints remain in MySQL. This removes hidden parent-row locks that produced a verified shared-to-exclusive Customer lock upgrade deadlock before a Customer Balance Movement, and applies one persistence rule across all six Market relationships. The tradeoff is that direct database writes or generic persistence operations can create orphaned Market data, so repairs, imports, and new workflows must perform explicit relationship validation through the owning Market behavior.
