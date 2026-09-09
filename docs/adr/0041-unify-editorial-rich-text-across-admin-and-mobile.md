---
status: accepted
---

# Unify editorial rich text across Admin and Mobile

News, Announcements, and About Us Content share one supported rich-text contract across Admin authoring, Server persistence, and Mobile presentation. Preserve HTML as the stored representation and retain Tiptap as the editor engine. The requested text-size control and custom text colors are available in the installed Tiptap extensions; the observed missing controls, duplicate palette entries, rejected editor output, and inconsistent presentation arise at the integration boundaries and do not justify migrating stored content to another engine or format.

Share framework-independent body styles between Admin editing and preview and a Mobile-owned rich-text presentation component. Each content page owns its surrounding layout, while the common body rules own typography and preserve explicit author-selected text sizes and colors. This extends the editorial content flow without importing Vben editor or application UI infrastructure into Mobile, preserving [ADR-0013](0013-keep-mobile-independent-from-admin-application-infrastructure.md).

The shared body styles explicitly restore the heading hierarchy, list markers and indentation, paragraph spacing, quotations, code presentation, and separators that application-wide resets otherwise remove or flatten. Author-selected size, color, highlighting, alignment, and inline emphasis remain content-owned; a default style for a nested bold, link, or quotation element must not replace those explicit choices. The body has a stable typography baseline independent of Admin shell font-size preferences, preserves authored line breaks and paragraph structure, and adapts through available width and wrapping rather than rewriting authored font sizes.

Render the saved content without a separate beautification or theme-conversion pass. Explicit content formatting takes precedence; the common body stylesheet supplies only the defaults and structural presentation absent from the stored HTML. Do not recolor authored text, replace authored font sizes, flatten headings, or remove content to fit a Mobile theme. Page surfaces remain outside the body contract, and this change introduces no independent rich-text background selector or automatic color adjustment.

News, Announcement, and About Us entry points use the same body rendering component. They retain their page headings, covers, dialogs, padding, and scrolling containers, while removing competing descendant typography rules. Managed and external body images use the same responsive sizing: small images retain their size and oversized images shrink proportionally to the content width. Long code lines scroll within their code block, and ordinary long text wraps within the body instead of widening the page.

Authors may select a preset text size or enter a custom pixel value, and may choose a preset text color or enter a custom color. Font family retains the default typography. These authored sizes and colors belong to the content, independently of the surrounding Admin or Mobile interface theme.

Ordinary body links support HTTP, HTTPS, mailto, and tel. Preserve an explicitly supplied protocol; an address without a protocol continues to default to HTTPS in the editor. Editing and Server validation use the same supported link contract.

Editorial bodies support both Managed Images and External Content Images. A Managed Image persists its Image Object Key, with its display URL derived for presentation; an External Content Image persists its original external URL and is loaded directly from that source by the browser. External images are not downloaded, proxied, or converted into Managed Images. This is a bounded exception to [ADR-0019](0019-manage-images-by-s3-object-key.md) for external images inside editorial bodies; Managed Images and dedicated image fields such as avatars, covers, Banners, and Product images retain their Image Object Key contract.

Server validation remains authoritative for supported markup and each image source. Editor controls and paste handling produce content that satisfies that same contract, including combinations of text size and color, valid image dimensions, and bodies containing only supported images. Saving, reopening in Admin, and presenting in Mobile preserve the supported formatting and image source. Unsupported input is not silently persisted or stripped to appear successful.

Replacing the editor engine would require reimplementing Managed Image integration and verifying existing HTML round trips, while leaving the separate Server and presentation contracts to resolve. Keeping separate page styles would retain the demonstrated disagreement among the three Mobile content entry points. A shared body contract accepts coordinated changes across the editor, Server, and presentation owners in exchange for consistent authored content.
