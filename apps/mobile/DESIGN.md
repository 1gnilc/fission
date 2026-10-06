---
name: 'Quality Integration · Lamina'
description: 'The production Mobile visual system: readable customer operations within cool translucent layers.'
colors:
  edge: 'color-mix(in srgb, var(--color-border) 38%, transparent)'
  recessed: 'color-mix(in srgb, var(--color-surface) 42%, var(--color-canvas))'
  dark-primary: '#b7dee0'
  dark-primary-active: '#a6ced1'
  dark-on-primary: '#172d32'
  dark-canvas: '#0b171d'
  dark-nav: '#112731f5'
  dark-surface: '#314f5df2'
  dark-surface-solid: '#314f5d'
  dark-surface-soft: '#35586a'
  dark-field: '#132d39'
  dark-text: '#ecf6f7'
  dark-text-2: '#c3d5db'
  dark-text-3: '#b1c5ce'
  dark-border: '#678995'
  dark-success: '#b7e3cc'
  dark-warning: '#e2c996'
  dark-danger: '#efb5b0'
  dark-overlay: '#050d13b8'
  light-primary: '#365b62'
  light-primary-active: '#284a50'
  light-on-primary: '#fff'
  light-canvas: '#e9ecec'
  light-nav: '#f5fbf9ed'
  light-surface: '#fcffffce'
  light-surface-solid: '#f4f9f8'
  light-surface-soft: '#e0ebe8'
  light-field: '#e6efed'
  light-text: '#203137'
  light-text-2: '#51636a'
  light-text-3: '#596b72'
  light-border: '#b5c9c9'
  light-success: '#26674d'
  light-warning: '#805b24'
  light-danger: '#9c4844'
  light-overlay: '#0b171d80'
  dark-tier-gold: '#e8c882'
  dark-tier-platinum: '#d9e2e9'
  dark-tier-diamond: '#b3e2f7'
  light-tier-gold: '#855c1d'
  light-tier-platinum: '#546874'
  light-tier-diamond: '#286a8c'
typography:
  body:
    fontFamily: "system-ui, -apple-system, blinkmacsystemfont, 'Segoe UI', sans-serif"
    fontSize: '14px'
    lineHeight: 1.5
  page-title:
    fontFamily: "system-ui, -apple-system, blinkmacsystemfont, 'Segoe UI', sans-serif"
    fontSize: '29px'
    fontWeight: 600
    lineHeight: 1.3
    letterSpacing: '-0.03em'
  section-title:
    fontFamily: "system-ui, -apple-system, blinkmacsystemfont, 'Segoe UI', sans-serif"
    fontSize: '20px'
    fontWeight: 550
    lineHeight: 1.3
  product-title:
    fontFamily: "system-ui, -apple-system, blinkmacsystemfont, 'Segoe UI', sans-serif"
    fontSize: '18px'
    fontWeight: 550
    lineHeight: 1.3
  product-amount:
    fontFamily: "system-ui, -apple-system, blinkmacsystemfont, 'Segoe UI', sans-serif"
    fontSize: 'clamp(24px, 7vw, 30px)'
    fontWeight: 500
    lineHeight: 1.2
    letterSpacing: '-0.025em'
  balance:
    fontFamily: "system-ui, -apple-system, blinkmacsystemfont, 'Segoe UI', sans-serif"
    fontSize: 'clamp(30px, 10vw, 46px)'
    fontWeight: 500
    lineHeight: 1.3
    letterSpacing: '-0.025em'
  label:
    fontFamily: "system-ui, -apple-system, blinkmacsystemfont, 'Segoe UI', sans-serif"
    fontSize: '12px'
    lineHeight: 1.5
rounded:
  button: '10px'
  field: '10px'
  card: '16px'
  icon: '12px'
  popup: '23px'
  round: '999px'
  badge: '5px'
  dock: '22px'
  dock-icon: '11px'
spacing:
  xs: '4px'
  sm: '8px'
  md: '12px'
  lg: '16px'
  xl: '24px'
  section: '20px'
  page-inset: '18px'
  narrow-page-inset: '16px'
components:
  button-primary:
    backgroundColor: '{colors.dark-primary}'
    textColor: '{colors.dark-on-primary}'
    rounded: '{rounded.button}'
    height: '46px'
  button-primary-active:
    backgroundColor: '{colors.dark-primary-active}'
  button-plain:
    backgroundColor: 'transparent'
    textColor: '{colors.dark-primary}'
    rounded: '{rounded.button}'
    height: '46px'
  amount-field:
    backgroundColor: '{colors.dark-field}'
    textColor: '{colors.dark-text}'
    rounded: '{rounded.field}'
    padding: '0 14px'
    height: '52px'
  nav-bottom:
    backgroundColor: '{colors.dark-nav}'
    textColor: '{colors.dark-text-2}'
    height: '64px'
    rounded: '{rounded.dock}'
  product-index:
    textColor: '{colors.dark-text-2}'
    padding: '0 10px 0 0'
  raised-panel:
    backgroundColor: '{colors.dark-surface}'
    textColor: '{colors.dark-text}'
    rounded: '{rounded.card}'
    padding: '22px'
  level-tab-active:
    backgroundColor: '{colors.dark-primary}'
    textColor: '{colors.dark-on-primary}'
    rounded: '{rounded.badge}'
    padding: '4px 3px'
  home-media:
    backgroundColor: '{colors.recessed}'
    width: '100%'
  empty-state-icon:
    backgroundColor: '{colors.recessed}'
    textColor: '{colors.dark-text-2}'
    rounded: '{rounded.card}'
    size: '64px'
  announcement-shell:
    backgroundColor: '{colors.dark-surface-solid}'
    textColor: '{colors.dark-text}'
    rounded: '{rounded.popup}'
    width: '394px'
  masthead-tool:
    textColor: '{colors.dark-text}'
    backgroundColor: 'transparent'
    rounded: '{rounded.round}'
    size: '44px'
  lottery-prize-wheel:
    textColor: '{colors.dark-text}'
    rounded: '50%'
    size: '236px'
---

# Design System: Quality Integration · Lamina

## Overview

**Creative North Star: "Clear information within translucent layers"**

Lamina carries the existing Quality Integration identity into the production Mobile application. Cool teal neutrals, native system typography, restrained line icons and selective translucent layers frame readable balances, actions and account information. The existing “qi.” mark and brand name remain in the shared navigation.

The selected direction 05 now uses compact navigation, a dominant functional surface and open supporting information. Raised surfaces group related operations; identity, statistics and record rows can sit directly on the canvas. Home’s full-width square Banner uses the real image directly, with overlapping services. The visual system retains its palette and material character while the composition moves away from the rejected stack of heavy panels. Long editorial pages retain a reading presentation.

**Key Characteristics:**

- Cool dark and light palettes with paired action foregrounds.
- Selective raised surfaces, recessed groups and open supporting rows.
- Compact mastheads and an inset, labeled five-destination dock.
- Native system typography throughout body copy and Vant controls.

This captures finished production styles. Sources are [shared tokens](src/styles/tokens.css), [theme palettes](src/styles/themes.css), [base typography](src/styles/base.css), [Vant mapping](src/styles/vant.css), [page layout](src/styles/page.css) and the components below. [PRODUCT.md](PRODUCT.md) records product context; [AGENTS.md](AGENTS.md) owns implementation instructions. Frontmatter records observed tokens; runtime CSS owns their implementation.

## Colors

### Primary

Mist teal supplies the dark theme’s action emphasis; deep teal supplies the light theme’s. Each uses its paired on-primary foreground. Primary-active supplies pressed Vant buttons. Theme-prefixed frontmatter names retain the runtime role; the default dark component examples resolve to light roles through the production variables.

### Status

Soft green marks success, warm sand marks warning and referral-tier emphasis, and muted coral marks errors or destructive actions. Informational emphasis shares primary. Status treatments retain their underlying business meaning. The separate tier-gold, tier-platinum and tier-diamond roles express referral-tier identity in each theme.

### Neutral

Canvas and navigation establish depth. Surface supplies selectively raised panels; surface-solid backs dense dialogs and sheets; surface-soft carries secondary emphasis. Field is a separate input backing. Text, text-2 and text-3 distinguish primary information from supporting copy. Border remains available for stronger dividers. Edge derives a quieter divider from border; recessed mixes surface with canvas for grouped supporting content. These two shared formulas follow the active theme and preserve their actual CSS color-mix definitions in frontmatter.

Alpha-bearing colors retain their transparency; their contrast depends on the backing surface. Light mode retains the dark toast surface with white feedback text.

## Typography

Display, body and labels use the frontmatter’s native system stack, following the user’s system-font preference. Base body styling and Vant’s `--van-base-font` both resolve to `--font-sans`, so controls and body copy use the same system face. The application does not load custom font assets or use a remote font service.

Principal page titles use the page-title role without generic introductory paragraphs. Section titles are usually the section-title role; Home News uses a slightly larger heading (21px). Market titles sit above responsive prices. Funds reserves the largest numeric role for its balance; Account gives its balance a distinct emphasis (36px), with smaller supporting totals. Team’s open metrics use tabular numerals (27px) and align each paired amount to a common baseline when labels wrap.

Complete labels and long amounts can wrap without widening the canvas. Body copy retains comfortable leading. [RichTextBody](src/components/content/rich-text-body.vue) preserves author-provided editorial formatting.

## Layout

The canvas is centered at a maximum width of 430px and supports a minimum viewport of 320px. Standard page insets, narrow insets and section spacing are recorded in frontmatter. Below 360px, page insets contract and dock labels reduce from 12px to 11px. At 600px and above, the same mobile canvas gains a page shadow.

Principal and back-navigation headers share a compact height (60px), plus the top safe area where applicable. Principal tools use 44px square targets inside a quiet rounded group. The floating dock uses the frontmatter height with 12px side insets and a bottom offset of 12px plus the bottom safe area. [Basic layout](src/layouts/basic.vue) reserves the dock height, bottom inset, another 16px and the safe area so content can scroll clear of it.

Lottery’s secondary pages use the same NavBar and canvas with a fixed action bar at the bottom. Their content reserves 132px plus the bottom safe area; the bar uses the navigation backing, a quiet top edge and a primary Vant button at least 48px high. The bar stays within the mobile canvas, with the safe area included below the action.

Principal-page compositions are specific to their tasks:

- Home presents a full-width 1:1 Banner region, restoring the selected prototype’s image-led proportion. The image uses contain, followed by overlapping services, compact invitation rows and flat News rows.
- Market groups product identity, contained art, price, action and earning metrics into one information card. Product art is 104 × 130px, reducing to 96 × 120px below 360px.
- Team begins with a compact invitation code/link strip, followed by open paired statistics, slim tier progress and level controls.
- Funds retains its account identity header above a full-width dominant balance and two left-aligned cumulative totals. Its actions use a two-column grid: Deposit / Withdraw in the first row, Bank account / Balance details in the second. A separate Compute Wallet entry follows that panel, before the records.
- Account uses open identity, one integrated financial summary/action surface, flat service rows and semantic Gold, Platinum and Diamond badge images for the existing tier links.
- Authentication uses a compact brand/header and one continuous form with a clear submit action. Login and registration remain separate existing flows, without a single-option tab treatment.

Home News thumbnails are 80 × 80px; the News list uses 88 × 88px. Detail views show the full cover. Banner presentation retains the complete image without an application headline. Optional source dimensions and byte budgets remain in PRODUCT.md; the recommended square Banner source now matches its 1:1 display region.

## Elevation & Depth

Depth combines the existing page gradient, tonal separation and selective panel shadows. Dark panels use a fine inset highlight; light panels use softer ambient elevation. Home’s service group and the dock use a 22px backdrop blur; the masthead uses 18px. Open identity, statistics and supporting rows avoid adding another raised surface for each value. Edge and recessed provide quieter separation within this material language. Dense dialogs and sheets retain surface-solid. Exact page/panel shadows live in the sidecar; theme CSS owns the gradients.

Home uses its existing Banner once in a full-width square region. It has no duplicated blurred image extension; the service surface’s backdrop blur remains part of the material treatment. The sidecar’s eight-step color ramps are illustrative metadata, not additional production palette tokens.

The shared transition duration is 180ms for quiet color and press feedback; Vant keeps its own component transitions. Reduced-motion treatment removes smooth scrolling and reduces animation/transition durations to 0.01ms. The application has no scroll-pinning choreography.

## Shapes

The frontmatter records cards and dialogs, smaller buttons and fields, icon tiles, round utility controls and top-rounded sheets. The dock has its own softer outer corner and compact active-icon backing. Account avatars remain circular. Product indices use a quiet trailing divider rather than a boxed badge. Team tabs and qualification badges retain compact shapes tied to actual states. Dividers organize groups without enclosing every item.

## Components

### Buttons

Vant supplies ordinary primary and plain buttons. Primary pairs primary/on-primary and uses primary-active when pressed. The frontmatter records the default height and rounding; individual forms retain their existing sizing, including the Login submit action (52px) and registration action (50px). Market uses the same visual family with a success-colored working state. Loading, disabled and submission behavior remains in the owning workflow.

### Inputs / Fields

Vant fields use the field backing with theme-owned text, placeholders and errors. Authentication fields form one continuous group without the white internal divider strip. Six-digit payment-password cells retain visible, unclipped borders. Binding forms retain focused settings groups. The Market amount field has a bordered surface; focus changes its border and adds a soft halo. Global keyboard focus uses a visible 2px outline and 3px offset, with local offsets for compact controls.

### Navigation

The shared [NavBar](src/components/nav-bar/index.vue) serves principal branding/tools and secondary titles/back controls. The locale control uses a monochrome globe; interface language is not represented by a national flag. The [tabbar](src/components/tabbar/index.vue) presents all five labeled destinations within the inset dock. The selected line icon uses primary/on-primary; inactive labels use secondary text. The Vant masthead uses z-index 100 and the dock uses 90, keeping scrolling Home services beneath the fixed header. Existing back behavior, fallbacks and Vant interactions remain intact.

### Cards / Containers

The Home service group and consolidated Account financial surface carry the raised material. Funds uses a recessed account panel with a quiet edge border and no panel shadow. Its padding is 16px vertically and 20px horizontally, reducing to 14px vertically and 16px horizontally below 360px. Summary and action spacing keeps the panel compact while giving identity, balances and controls distinct breathing room. The primary Deposit and secondary Withdraw actions are at least 46px high; the transparent Bank account and Balance details actions beneath them are at least 44px high. The outlined Compute Wallet entry remains separate below the account panel. Account identity and Team statistics remain open. Recessed groups connect supporting content; dividers and hierarchy organize record and service rows. Empty-state captions retain readable secondary text, including full opacity in dark mode. Opaque sheets provide a stable foreground for longer forms and selections.

### Chips / Tabs

Team level tabs divide the available width evenly inside a recessed track. Active tabs use the primary pair and panel shadow; qualification badges remain attached to actual state. Product index labels sit alongside product titles with a fine divider. Finance record tabs retain full status names at intrinsic width and use Vant horizontal navigation instead of ellipsizing business labels.

### Home Media and Services

The full-width media region has a 1:1 aspect ratio and contains the existing Banner image without cropping. It has no capped height, duplicate image layer or blurred background extension. Four services sit in a selectively raised group with a modest overlap; no fabricated headline overlays the image. This composition belongs to Home, rather than prescribing imagery for every page.

### Bank Selection Popup

Bank selection remains a bottom Vant Popup on the binding page. Query-driven visibility lets browser Back close selection while preserving the form. The popup retains its 88dvh height during loading. Search keeps previous rows visible until replacement results arrive; rows from a different query cannot be selected, and append loading waits for the current query. Search, pagination and cancellation retain their existing behavior. Long bank names wrap while icon and selection columns remain stable. The popup adds no leaf route.

### Compute Wallet / Photon Core

The [Compute Wallet](src/views/fund/compute-wallet/index.vue) uses a cool cyan photon core within Lamina’s existing system-font and 430px canvas. Its decorative 600 × 600px PNG sits beside compact introductory copy, above the dominant tabular balance. A quiet cyan edge and local radial light distinguish the account surface; light mode uses a deeper teal accent. The balance scales from 36px to 48px, with a smaller treatment for long amounts. Store and Take out sit immediately below in paired buttons at least 50px high. Their action strip uses CSS sticky positioning below the NavBar, including the top safe area. Open metrics place Current daily rate on the left and estimated daily earnings on the right in equal columns with shared label and value rows, aligning the values when translated labels wrap. Both primary values use tabular numerals (25px) and align to a shared baseline; a fine vertical divider separates the columns. Estimated earnings stay on one line, reducing to clamp(14px, 4.2vw, 18px) when the localized formatted amount exceeds 12 characters. Lifetime earnings occupy a quieter full-width row below, with an 18px value and a fine top divider. The rate retains its 44px tier control. Native disclosure rows reveal settlement guidance and record details. The record filters use a recessed Vant tab track with a solid selected segment.

The [Funds entry](src/views/fund/index.vue) is a separate outlined surface below the account panel, with the wallet name, current balance and Open wallet action on the left and a 150px decorative core on the right. Below 360px, the core reduces to 112px to preserve the text space. The whole entry is a link. This position and left-text/right-art arrangement are preserved while the surrounding Funds layout is refined. Both uses treat the artwork as decoration, keeping text and actions independent of the image. These compositions and the local cyan treatment belong to Compute Wallet rather than replacing the global palette or numeric scale.

On the Compute Wallet page, the amount sheet follows Market’s Transfer out hierarchy: direction, an inset available-balance row, a bordered 52px amount field with a currency prefix and All action, then paired Cancel and submit buttons. Payment verification follows Withdrawal in a separate Vant dialog with six masked cells and a numeric keypad. Pull refresh replaces a dedicated refresh control. GSAP supplies the core’s 1.2-second entrance and a gentle 5px floating motion over 3.4 seconds in each direction; the record heading gains opacity and moves into place as it enters view. Reduced-motion preference skips these animations and removes local transitions while preserving the sticky action strip. No scroll pinning is used.

The [Earning tiers sheet](src/views/fund/compute-wallet/components/earning-tier-sheet.vue) is a compact, opaque Vant bottom Popup using surface-solid, native system typography and the active theme’s primary color for the current-row check. A 44px close control sits beside the 22px heading. A compact wallet-balance line precedes a two-column table, with complete balance intervals on the left and daily rates on the right. Balance amounts use tabular numerals (14px), range text uses 14px and rates use 16px. The current row has a quiet primary tint, a check, a localized assistive label and aria-current. The close control has a localized accessible name and visible keyboard focus.

Content height is capped at 80dvh or 680px. The range list scrolls independently with sticky column labels, and opening brings the current row into view. Inclusive upper amounts are calculated exactly as the next minimum minus 0.01, matching the wallet’s two-decimal amounts and thresholds; the highest tier displays From its minimum. This is a range-display treatment within the existing earning contract. The sheet uses Vant’s existing popup behavior and motion preferences. These local treatments preserve Lamina’s existing tokens.

### Referral Tiers and Invitation

Gold, Platinum and Diamond use generated static WebP badges with distinct gold-metal, platinum-metal and diamond material cues. Their shared image mapping is owned by [the referral-tier model](src/views/team/referral-tier/model.ts), so Account and tier detail show the same identities. Theme-specific tier color tokens pair readable metallic or icy accents with the active background; these identify tiers rather than success/error status.

Tier detail presents a three-option selector, badge identity, paired rate/threshold metrics, an ordered progress list and the existing requirements. Rates, thresholds, current tier and qualification progress still come from the existing API. The detail badge is 88px, reduced to 72px below 360px. Account’s Company profile entry uses a building icon.

Invitation reuses the selected prototype’s robot scene as an optimized static background, with a quiet edge and a 0.22 image opacity beneath readable content. Invitation code and link occupy separate full-width rows, each with an independent 44px copy target. The code stays complete; the link preview may ellipsize while its full value is copied. About Us reduces outer padding to 10px horizontally, or 8px below 360px, while retaining authored rich-text formatting.

### Lottery / Prize Orbit

The adopted [prize wheel](src/views/lottery/components/prize-wheel.vue), shared by the Lottery home and full rewards page, is a compact, circular guide to the current round’s ten tiers. Alternating surface and field sectors, two fine rings and a navigation-colored inset establish the orbit. Each prize has a 44px native button, with labels kept upright around the circle; hover uses recessed backing and keyboard focus has a visible 2px outline. Pressed targets retain their position on the orbit rather than inheriting the global button translation. The central prize link uses the primary/on-primary pair and a Vant gift icon. Selecting a tier opens an opaque [Vant prize sheet](src/views/lottery/components/prize-sheet.vue); the wheel does not spin or select a winner.

The home hero uses a centered 26px heading with the approved English sentence break. Compact draw facts pair a clock icon with the date and GMT offset in the configured Work Setting time zone, before any upcoming-round notice. Home prize previews emphasize amounts beside circular tier indices; the full catalog uses plain two-digit indices, gift or ticket icons and a larger leading-prize row. Published winners remain open rows separated by quiet edges.

The invitation page places a 144px QR inside a 238px recessed orbit, followed by separate code and link copy rows with 44px targets. Outline copy icons identify copy actions in the rows and fixed action bar. Its invitation card uses a Vant bottom Popup; both Lottery sheets have a native 44px close button with a localized accessible name.

Current numbers use compact recessed tickets with a dashed divider and a 68px status stub. History keeps the approved two-line English title, transparent Vant status tabs with a broad underline, and open records along a timeline marked with dots. Prize amounts and entry numbers use tabular numerals. Each result places a prominent number above a receipt ordered as qualification, draw time and result, followed by prize and payment for a win. Receipt labels occupy 70px; the winning amount uses warning color and payment confirmation uses success color. A reused robot invitation guide and centered Back to my entries action follow the receipt. These treatments reuse the existing theme roles, system typography, radii and Vant interactions without changing Lamina’s global visual world.

The inactive Lottery home uses a centered 64px clock icon, a 25px headline and a full-width history action before any published winners. It has no wheel or invitation action. A compact result strip joins the active round to the Customer’s most recent published outcome.

### Service

Service uses a compact qi. brand header and one group of support destinations, followed by open hours and guidance text. Vant’s service-o, smile-comment-o and guide-o line icons distinguish direct support, the bot and the channel. Their 27px icons sit in 44px recessed frames; unavailable destinations keep the existing disabled presentation. No replacement image assets are introduced.

### Announcements

[NoticeDialog](src/views/components/notice/index.vue) uses one opaque Vant Popup shell with the popup radius. Its header contains a line announcement mark, a 44px close target and a readable title on a separate row. The body scrolls independently between that header and a fixed footer with a 46px confirmation button. Width is 394px, capped at viewport width minus 36px; height is capped at 680px or viewport height minus 24px. RichTextBody retains authored formatting. Closing and confirming keep the same existing acknowledgement behavior.

### Empty / Error States

[EmptyState](src/components/empty-state/index.vue) is a thin wrapper around Vant Empty. It forwards attributes and retains the image/action slots, changing the default illustration to a themed line icon. Empty, error and search presentations use a 32px icon in a 64px recessed frame with card rounding, secondary-text copy and the existing action area. The wrapper preserves Vant’s capability and each page’s actual state and retry behavior.

### Loading Presentation

Home separates the first data fetch from the user’s pull-refresh gesture, keeping the pull-refresh model false during initial loading. Banner and News retain their own local states. Team separates overview loading from member-level loading; switching levels keeps overview information mounted and stores each level’s rows in the page instance. The bank Popup preserves its height and previous results during search. These are local presentation and request-state changes, without global KeepAlive or persistent secret forms.

## Do's and Don'ts

### Do:

- Do use the paired foreground and surface roles from the active theme.
- Do keep principal and secondary pages within the same mobile canvas.
- Do use open rows and metrics to support the page’s dominant operation.
- Do preserve complete labels, numeric alignment and author-provided rich-text formatting.
- Do retain the full real Banner image and the existing Quality Integration identity.

### Don't:

- Don’t restore the rejected stack of raised panels around every piece of information.
- Don’t transplant unapproved prototype copy, unrelated ambient artwork, mock content or the review sidebar into production.
- Don’t use translucency where it compromises dense text or input contrast.
- Don’t replace Vant workflows with a second component system or introduce unrelated workflows.
