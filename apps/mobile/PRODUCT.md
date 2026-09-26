# Quality Integration Mobile

Quality Integration is Fission’s Customer-facing Mobile application. It presents editorial content and the existing account, market, referral and finance workflows through Home, Market, Team, Funds and Account. The canonical business vocabulary and contracts are owned by [Customer Platform CONTEXT.md](CONTEXT.md), reached through the [root context index](../../CONTEXT.md); this document does not redefine that model.

The approved production identity is Lamina, selected direction 05, while retaining the existing “qi.” mark, Quality Integration name, the user’s native system font preference and real application data. The interface primarily supports operating tasks; long editorial content uses a reading presentation. [DESIGN.md](DESIGN.md) captures the implemented visual system. [AGENTS.md](AGENTS.md) remains the owner of implementation rules, including Vant as the only UI component library.

The production redesign retains the existing leaf routes and the existing workflows, including Security. The same NavBar serves principal and back-navigation pages, with their existing page-specific back behavior. Bank selection now appears as a Popup on the binding page; the same route’s `bank=select` query lets browser Back close the selection without dropping the form. Search, pagination and cancellation remain available.

Dark is the initial theme; light and system preferences remain supported and persisted. Interface copy continues through the existing Mobile localization pipeline. The layout supports 320px phones and a centered 430px canvas on wider viewports. Editorial author formatting remains authoritative. The compact shared masthead, inset labeled dock and flatter supporting rows keep each page’s main operation visible; Home combines real Banner imagery with overlapping services, while Funds and Account consolidate financial information and actions. Team keeps its invitation strip and open statistics together. These compositions retain the selected Lamina style while replacing the earlier stack of raised panels.

Home’s Invitation draw and Account’s Lottery entries open the same live Lottery surface. The current round shows its prizes, draw time, participation count and the Customer’s numbers; the shared winner list and separate personal history follow the Customer Platform Lottery contracts. Referral invitation sharing remains its own existing workflow. Messages remains removed.

## Content image guidance

These are optional Admin authoring hints, not upload validation or an image conversion service. Existing JPEG, PNG and WebP support and the 3 MiB limit remain unchanged.

| Resource | Recommended source | Suggested WebP budget | Mobile presentation |
| --- | --- | --- | --- |
| Banner | 960 × 960px | Ideally under 180 KB | Full image contained in a full-width 1:1 media area. The existing square Banner supplies the image directly, without a duplicated blurred background or application headline. |
| News cover | 960 × 720px | Ideally under 100 KB | Centered square thumbnails: 80 × 80px on Home and 88 × 88px in the News list; full image in detail. Keep the main subject centered. |
| Product | 480 × 600px | Ideally under 60 KB | Full product contained in a 104 × 130px slot (96 × 120px below 360px), with space around the subject. |

The production experience uses real services and data; static prototype fixtures, its review sidebar and demo interactions are not part of the product.

## Current image ownership

The latest approved asset replacement supplies 23 backend-managed images: four Banner images, four News covers, ten Product/Device images and five About Us images. The robotics, 5G, smart-city and high-technology imagery follows Lamina; operational URLs continue to come from the backend. Existing non-image catalog fields and authored About Us text/formatting are preserved.

Only the three generated Gold/Platinum/Diamond badges and the reused Invitation robot background are Mobile static assets. Badge exports are 512 × 512px WebP; the Invitation background is 1200 × 800px. Source prompts, generated originals, exports and replacement manifests are retained in the project’s `.tmp/lamina-assets-20260921` work directory rather than shipped as operational Mobile assets.

Tier detail now groups the existing rates, thresholds, progress and requirements around the selected badge identity. Loading corrections keep the initial Home fetch separate from pull refresh, preserve Team overview during level changes and keep bank search results within a stable popup. Their data, validation and cancellation contracts remain owned by the existing workflows.

Service now uses a compact qi. brand header, Vant line icons and open support guidance. Announcements use one popup shell around unchanged authored rich text. A thin EmptyState wrapper preserves Vant Empty behavior while replacing default illustrations with consistent line icons. Finance status tabs keep their full names with horizontal navigation; Invitation details use separate full-width copy rows, and bank names can wrap. These refinements retain the selected Lamina direction and existing operational images.
