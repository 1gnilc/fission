---
status: accepted
---

# Model content-owned value rows without independent lifecycle fields

Treat About Us, News, and Announcement Variant rows and Announcement Recipient membership rows as Content-owned values rather than independently managed persistent resources. Their generated IDs are storage details that never cross the owning boundary; the Content transaction physically replaces or removes them, and no API enables, deletes, restores, or audits an individual row.

These rows omit `del`, `createTime`, and `updateTime`. Logical deletion would conflict with locale and membership uniqueness across repeated replacement, while child timestamps would duplicate lifecycle facts owned by their parent resource. If a child row later gains independent identity or lifecycle operations, record that new lifecycle decision and model the fields it requires.
