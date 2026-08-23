---
status: accepted
---

# Model content-owned value rows without independent lifecycle fields

Treat About Us, News, and Announcement Variant rows and Announcement Recipient membership rows as Content-owned values rather than independently managed persistent resources. Their generated IDs are storage details that never cross the owning boundary; the Content transaction physically replaces or removes them, and no API enables, deletes, restores, or audits an individual row.

These rows deliberately omit `del`, `createTime`, and `updateTime`, as a narrow lifecycle-field override of backend rule [`MOD-001`](../../.coding/backend/standard/rules.md); this decision does not define their other structural requirements. Logical deletion would conflict with locale and membership uniqueness across repeated replacement, while child timestamps would duplicate lifecycle facts owned by their parent resource. If a child row later gains independent identity or lifecycle operations, it must adopt `MOD-001` in full and this exception no longer applies.
