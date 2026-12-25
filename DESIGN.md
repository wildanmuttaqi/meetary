# Meetary Design Direction

## Design Read
Reading this as: Editorial meeting recorder and structured minutes app ("Meetary") for professionals who capture and review meeting notes on Android, in a Warm Paper & Ink editorial notebook visual language, dial **ENERGY 2 / RHYTHM 2 / MOTION 2**.

## Dials
- **ENERGY: 2 (Balanced)** - Quiet editorial paper presence during reading, with focused terracotta energy strictly at capture moments.
- **RHYTHM: 2 (Consistent with intentional breaks)** - Notebook rule-separated archive rows contrast against the full-bleed acoustic console during recording and the structured folio layout on meeting detail.
- **MOTION: 2 (Purposeful transitions)** - Live acoustic bars during capture, subtle recording indicator pulse, smooth state transitions (`AnimatedContent`), and spring check states on action items. Respects system reduced-motion settings.

## Color Tokens & One-Line Reasons (R-29, R-31)

### Light Mode (Warm Paper & Ink)
- `Paper` `#F9F6F0`: Warm ivory paper surface reduces glare during long meeting review sessions.
- `Sheet` `#FFFDF9`: Elevated folio sheet cleanly separates grouped controls from the page canvas without heavy shadows.
- `SheetTinted` `#EFE9DE`: Archival linen recess groups secondary metadata and chunk status rows quietly.
- `Ink` `#1C1917`: Deep charcoal ink provides 16.1:1 contrast against warm paper for effortless legibility.
- `InkMuted` `#57524C`: Warm stone secondary text maintains ~7.0:1 contrast (well above WCAG AA 4.5:1) for dates and labels.
- `Rule` `#DBD3C6`: Notebook hairline divider creates editorial structure without boxed card clutter.
- `SlateInk` `#2F4858`: Core secondary tone marks decisions, completed tasks, and editorial metadata with 8.7:1 contrast.
- `Terracotta` `#B83B2A`: Single deliberate accent reserved for recording controls, active capture dots, and primary capture CTAs (5.6:1 contrast with white text).

### Dark Mode (Warm Charcoal & Parchment)
- `PaperDark` `#151311`: Warm charcoal base avoids cold pure black and generic dark-tech blue-slate defaults.
- `SheetDark` `#1F1C19`: Raised warm espresso surface maintains clear hierarchy in dim meeting rooms.
- `SheetTintedDark` `#2A2622`: Recessed surface variant isolates chunk status and utility rows.
- `InkDark` `#F2EDE4`: Warm parchment primary ink holds ~15.8:1 contrast against dark charcoal.
- `InkMutedDark` `#B8B0A4`: Warm ash secondary ink holds ~7.8:1 contrast against elevated sheets.
- `RuleDark` `#3A342E`: Visible hairline separator preserves notebook rhythm in dark mode.
- `SlateInkDark` `#8FB3C9`: Lifted slate tone preserves 7.6:1 readability on dark surfaces.
- `TerracottaDark` `#E26350`: Lifted brick terracotta keeps 6.2:1 contrast with dark ink labels in dark mode.

## Typography & Reasons (R-06, R-31)
- **Headlines & Meeting Titles**: `FontFamily.Serif` - Establishes printed notebook authority and distinguishes editorial content from generic sans-only utility apps.
- **Body & UI Controls**: `FontFamily.SansSerif` - Clean mobile legibility at 15-16sp with generous 23-24sp line height for dense meeting minutes.
- **Timers & Chunk Indices**: `FontFamily.Monospace` with `tnum` - Prevents horizontal jitter while elapsed recording time and chunk counters tick live.

## Identity Motif & Shapes (R-11)
- **Motif**: Serif "M" monogram paired with a terracotta recording dot, echoed by horizontal hairline rules across archive and folio sections.
- **Border Radius Hierarchy**: `12.dp` for editorial sheets and grouped sections, `8.dp` for text fields and status tags, `24.dp` pill strictly for the primary recording CTA so capture stands apart from rectilinear reading surfaces.
