---
status: superseded by ADR-0031
---

# Resolve the Current Announcement by scope

Classify each Announcement by an Announcement Scope of `ALL_CUSTOMERS` or `SPECIFIC_CUSTOMERS`, permit at most one enabled Announcement for each scope, and resolve a matching Targeted Announcement before the All-Customer Announcement. The Server performs this resolution through one public Current Announcement request using only an optional trusted Customer Session: anonymous access can resolve only the All-Customer Announcement, Mobile never submits a Customer ID, and scope precedence remains atomic and authoritative at the content boundary.
