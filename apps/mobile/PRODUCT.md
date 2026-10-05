# Quality Integration Mobile

Quality Integration is Fission’s Customer-facing Mobile application. It presents editorial content and the existing account, market, referral and finance workflows through Home, Market, Team, Funds and Account. The canonical business vocabulary and contracts are owned by [Customer Platform CONTEXT.md](CONTEXT.md), reached through the [root context index](../../CONTEXT.md); this document does not redefine that model.

The approved production identity is Lamina, selected direction 05, while retaining the existing “qi.” mark, Quality Integration name, the user’s native system font preference and real application data. The interface primarily supports operating tasks; long editorial content uses a reading presentation. [DESIGN.md](DESIGN.md) captures the implemented visual system. [AGENTS.md](AGENTS.md) remains the owner of implementation rules, including Vant as the only UI component library.

Existing workflows, including Security, remain intact. The same NavBar serves principal and back-navigation pages, with their existing page-specific back behavior. Bank selection now appears as a Popup on the binding page; the same route’s `bank=select` query lets browser Back close the selection without dropping the form. Search, pagination and cancellation remain available.

Dark is the initial theme; light and system preferences remain supported and persisted. Interface copy continues through the existing Mobile localization pipeline. The layout supports 320px phones and a centered 430px canvas on wider viewports. Editorial author formatting remains authoritative. The compact shared masthead, inset labeled dock and flatter supporting rows keep each page’s main operation visible; Home combines real Banner imagery with overlapping services, while Funds and Account consolidate financial information and actions. Team keeps its invitation strip and open statistics together. These compositions retain the selected Lamina style while replacing the earlier stack of raised panels.

Messages remains removed.

## Compute Wallet

Funds keeps the account identity header above a prominent cash balance and two left-aligned cumulative totals. Its account actions form two rows: Deposit / Withdraw first, then Bank account / Balance details. A dedicated Compute Wallet entry remains below the account panel, with its balance, an Open wallet action and the same cool cyan photon-core artwork used on `/fund/compute-wallet`. The entry keeps its text on the left and artwork on the right. The operation-first wallet page keeps balance and Store / Take out actions in the first viewport, followed by compact earning metrics, expandable settlement details and filterable records with expandable details. Pull to refresh updates the wallet and records. The amount sheet follows Market’s Transfer out presentation: transfer direction, available balance, an amount field with All, and Cancel / action buttons. Continuing opens a separate six-digit payment-password dialog and numeric keypad following Withdrawal’s interaction; completing the PIN submits the transfer. The page retains Lamina’s native system typography and centered Mobile canvas. Business vocabulary and settlement contracts remain owned by [Compute Wallet](CONTEXT.md#compute-wallet).

## Lottery · Prize Orbit

Lottery adopts the approved direction 02, Prize Orbit, within the existing Lamina visual system. The activity title and its Home and Account entries share the Lottery label and open `/lottery`; invitation, prizes and rules, and history use `/lottery/invite`, `/lottery/rewards` and `/lottery/history`. Results for the Customer’s own numbers use `/lottery/entries/:number`. The approved English copy lives in the existing localization resources, with all four supported locales retained.

Rounds are identified by their Admin-configured Round Code. Participation and completion follow the stored Progress Status: a scheduled draw time may pass while a round remains open, and only settled rounds have final results. Their displayed start and draw times use the Work Setting time zone, including published results and personal history. The current round’s prize guide opens a selected prize’s details rather than running a draw; the same guide appears above the full rewards catalog. Prizes and rules remain directly accessible from the header. The first three prize tiers and the latest published round’s first three winner records appear before personal numbers, with an option to show all published winners. A fixed invitation action follows the page’s task. When no round is available, Home presents the next-round notice, a history action and any publishable previous winners. Personal history remains available without an invitation prompt, and result-page footers lead back to entries when no round is available. Home links to the Customer’s published result when a new round is available. History separates all, pending, won and non-winning entries; result details show the Customer’s own number and automatic payment outcome without a claim action. These pages use real round, published-result and entry data under the existing [Lottery contracts](CONTEXT.md#lottery).

Lottery invitations use the Customer’s real Invitation Code, registration link and matching QR code, with copy actions and an invitation-card preview. Current-round progress comes from that Customer’s entries in the current round, independently of Team’s lifetime referral qualification count. The existing general referral invitation workflow remains available. No fictional prototype records, placeholder invitation URLs or review controls are adopted into production.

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

Mobile static imagery includes the three generated Gold/Platinum/Diamond badges, the reused Invitation robot background and the decorative [Compute Wallet photon core](src/assets/images/compute-core.png). Badge exports are 512 × 512px WebP; the Invitation background is 1200 × 800px; `compute-core.png` is 600 × 600px and is shared by the Funds entry and Compute Wallet header. The Lamina asset replacement’s source prompts, generated originals, exports and replacement manifests are retained in the project’s `.tmp/lamina-assets-20260921` work directory rather than shipped as operational Mobile assets.

Tier detail now groups the existing rates, thresholds, progress and requirements around the selected badge identity. Loading corrections keep the initial Home fetch separate from pull refresh, preserve Team overview during level changes and keep bank search results within a stable popup. Their data, validation and cancellation contracts remain owned by the existing workflows.

Service now uses a compact qi. brand header, Vant line icons and open support guidance. Announcements use one popup shell around unchanged authored rich text. A thin EmptyState wrapper preserves Vant Empty behavior while replacing default illustrations with consistent line icons. Finance status tabs keep their full names with horizontal navigation; Invitation details use separate full-width copy rows, and bank names can wrap. These refinements retain the selected Lamina direction and existing operational images.
