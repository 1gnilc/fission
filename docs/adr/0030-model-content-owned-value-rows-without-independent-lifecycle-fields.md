# Model content-owned value rows without independent lifecycle fields

Treat About Us Variant rows and Announcement Recipient membership rows as Content-owned values rather than independently managed persistent resources. Their generated IDs are storage details that never cross the owning boundary; the Content transaction physically replaces or removes them, and no API enables, deletes, restores, or audits an individual row.

These rows implement `Serializable` but deliberately omit `del`, `createTime`, and `updateTime`, as a narrow content-module override of backend rule `MOD-001`. Adding logical deletion would conflict with locale and membership uniqueness across repeated replacement, while child timestamps would duplicate lifecycle facts owned by the Announcement or add an otherwise meaningless About Us root solely for auditing. If a child row later gains independent identity or lifecycle operations, it must adopt `MOD-001` in full and this exception no longer applies.
