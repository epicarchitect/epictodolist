# UI/UX and edge-case audit

Use for the UI/UX static + visual track of `release-audit`. The app has no designer; judge against
objective usability rules, the project's own design system, and rendered screenshots. Baseline:
`.agents/skills/design/SKILL.md` and `.agents/skills/design/references/mobile-checklist.md`; this file is the release-QA
checklist on top of it.

Project UI facts:
- Android-only, XML Views + AppCompat (no Compose, no Material3 dependency). Six themes in
  `res/values/themes.xml`: `DefaultTheme`, `IronTheme`, `PeachTheme`, `WoodyTheme`, `NightTheme`,
  `PinkTheme`, switched by `ThemeMaster`; theme attrs: `colorPrimary`, `colorPrimaryDark`,
  `colorAccent`, `colorSecondary`, `colorFrame`, `colorFrameBackground`,
  `colorPrimaryDarkRipple`; semantic colors: `colorDone`, `colorEdit`, `colorCopy`, `colorDelete`,
  `colorStrength`, `colorIntellect`, `colorCreation`, `colorHealth`.
- Styles/dimens: `res/values/styles*.xml`, `dimens.xml` (`margin` 8dp, `small_margin` 4dp,
  `big_margin` 16dp, `border_radius` 8dp, `dialog_margin` 25dp), `values-sw600dp/dimens.xml`
  (`dialog_margin` 160dp); `TitleTextView` bold/uppercase 2 lines; `TextView` 14sp; `SecondaryTextView`
  12sp; `Button` minHeight 48dp, 12sp uppercase; `ImageViewButton` 48dp; `ListItemContent` 3 lines.
  Do not demand a redesign of existing styles; check consistency in changed UI and across themes.
- Screen framework: `MainActivity` root containers (`hero_top_bar_container`, `nav_container`,
  `navigation_container`, `dialog_container`, `message_container`, `creator_container`) plus
  `LoadingFragment`; sections are `UIFragment`s inside `FrameLayout`s; dialogs derive from
  `Dialog`/`MakerDialog` with a scrim, framed `border_layout`, `title_bar`/`title_bar_with_done`;
  `FragmentStackMaster` handles back.
- Insets/edge-to-edge: `MainActivity` enables edge-to-edge and applies system bar + cutout insets to
  root/side padding and dialog/message/creator containers; `Dialog.updateSideInsets` adjusts
  full-height children horizontal margins; `HeroMakerDialog` and `CreatorLearnDialog` apply their
  own insets; `CurrentTasksFragment`/`TaskListWidget` use navigation insets in `IconNavigationFragment`.
  Check new screens/dialogs against this pattern.
- Config changes: manifest declares many `configChanges` and `MainActivity.onConfigurationChanged`
  re-applies app font scale/insets; orientation/font changes are handled in place. `stateHidden` and
  `adjustNothing` are set on the window, so keyboard/scroll behavior needs explicit verification.
- Font scale: app has its own slider in Settings (`FontMaster.FONT_SCALES` = 1.0, 1.1, 1.2, 1.3)
  saved in prefs; `MainActivity.attachBaseContext` overrides `configuration.fontScale` with that
  saved value (system `font_scale` is ignored by the app). Verify 1.0/1.1/1.2/1.3 in-app; project
  AGENTS also names 1.0/1.3/1.5/2.0 — testing 1.5/2.0 requires forcing the saved app preference on a
  debug build or marking it UNVERIFIED; never claim 1.5/2.0 from a system setting alone.
- Locales: EN (`res/values`), RU (`res/values-ru`), IT (`res/values-it`); `locales_config.xml`
  declares en/ru/it. Check key/placeholder/plural parity and visual expansion in all three.
- No TalkBack/screen-reader support requirement is documented in this project's AGENTS.md; layouts
  use `contentDescription` for many controls and `@null` for decorative ones. Check visible labels,
  touch targets, selected/checked states, and contrast; do not require a Compose `NoContentDescription`
  policy.
- Screen map for scenario selection:
  - First run: tutorial dialogs (`CreatorLearnDialog`: message + question buttons + `Got it`), hero
    creation (`Creating a hero`, name input, gender, appearance parts tabs, analytics consent
    checkbox + link, `Continue`), after-hero tutorial, current-tasks tutorial.
  - Bottom nav: `Tasks` (`Current tasks`, `Repeatable tasks`, `Completed tasks`), `Skills`
    (`Skills`, `Challenges`, `Achievements`), `Hero` (`Hero`, `Inventory`, `Creator`).
  - `Current tasks`: update offer banner, reminder permission banner, task list with swipe
    edit/done (right side) and delete (left side), empty message `There are no current tasks.`,
    `+` button (`Add task` content description), task details dialog, task maker (content, skill
    spinner, difficulty spinner, optional notifications / locked notifications feature), task dialog
    with reward info.
  - `Repeatable tasks`: locked feature (`LockedProductFragment` + `Unlock`) or list of repeatable
    tasks (next date, swipe edit/copy/delete, drag reorder), maker with recurrence chip/picker,
    autocreate time picker, `notCreateIfExists`, validation error `Select recurrence`.
  - `Completed tasks`: list, details, copy/delete, empty state.
  - `Skills`: skills list (swipe edit/delete, drag reorder), skill dialog (progress/level/attribute/
    completed count), skill maker (title, icon picker, attribute spinner), empty state.
  - `Challenges`: locked feature or list (status/days left, fail/start buttons, swipe edit/delete,
    drag reorder), challenge dialog, maker (title, days input, icon, add tasks via task maker,
    validation `Enter a number of days greater than zero and add at least one task.`), active
    challenge structure locked.
  - `Achievements`: list, achievement dialog, empty/achieved states.
  - `Hero`: hero header (edit, settings gear, name, avatar, headdress/music buttons), hero top bar
    (level/progress/coins/crystals, get-crystals rewarded ad button when ready), inside Hero:
    `Attributes` (four stats + locked/unlocked attribute graph pie chart), `Progress graph`
    (chart mode, date spinners with years 2019–2025, build graph button, daily progress line chart),
    `Statistics` (text summary). Hero edit (`HeroMakerDialog` edit mode with paid edit dialog),
    settings overlay (prompt nav, new task notification, analytics consent, personalized ads
    consent, forget/miss tutorial, export/import/restore backup, reminder permissions, privacy
    policy, remove hero double confirmation, font size slider + example), music settings dialog.
  - `Inventory`: hero preview, active slots (weapon/costume/location/theme), top text tabs
    `Features`/`Themes`/`Costumes`/`Weapons`/`Locations`, product grid/list with progress/price,
    `ProductDialog` (unlock part with coins/crystals, try on, activate/remove), `LockedProductFragment`,
    insufficient currency messages (`Not enough coins`, `Not enough crystals`) and rewarded-video
    consent prompts (`Watch video for 100 coins?`, `Watch a video for 5 crystals?`).
  - `Creator`: creator avatar, speech/answer area, ask/hide questions, `Rate the creator` (Play/
    RuStore review depending on flavor/availability), `Support Creator` (hidden while billing
    disabled), privacy policy, GitHub, `Other Creator Apps` linking to Break Bad Habits, questions
    overlay.
  - `Settings` (see above) and `CreatorRateAppDialog` reminder-offer flow.
  - `Widget`: `TaskListWidget` locked state (`You have not unlocked this widget!` + `Unlock`),
    unlocked empty (`There are no tasks.`) or task list; metadata
    `res/xml/task_list_widget_metadata.xml` (`previewImage` mipmap, update period).
  - Global: `MessageFragment` toast-like messages, `ConfirmDialog`, update-available banner,
    reminder permission banner/hint dialog, rewarded video consent dialog, no-internet message.

## Static UI review

Scan changed UI files for:
- Hardcoded colors (`#...` in layouts/drawables/Kotlin) outside theme colors; raw dp/sp values
  where a style/dimen/theme attr exists; ad-hoc text sizes instead of existing styles.
- Spacing/padding values inconsistent with neighboring components or the 4/8/16dp rhythm; list
  every hardcoded `dp`/`sp` literal in changed UI files as context, then flag only real
  inconsistency/alignment risk (do not treat every literal as a bug).
- Fixed widths/heights that break at large font/narrow widths; text clipped/ellipsized
  unexpectedly (`android:lines` without ellipsize/scroll, fixed-height `EditText`, `Button` text
  broken by uppercase + 12sp); RU/IT expansion; `fontScale` changes.
- Touch targets below 48dp, tiny clickable icons/parent hit area smaller than visual (note the
  current list `+` uses 45dp; flag only changed controls or a concrete change-related risk);
  icon-only controls without a visible label/contentDescription.
- Insets/edge-to-edge: missing `WindowInsetsCompat` handling for bars, cutout, keyboard; content
  under system bars or bottom action covered by navigation bar/IME; hardcoded status-bar padding;
  dialog side insets after rotation/resize.
- State coverage: loading/empty/error/offline/disabled/locked-feature/insufficient-currency/
  saving/success; missing confirmation for destructive actions; missing error next to field; dead
  ends; update offer/reminder banner visibility; rewarded-video consent/offline states.
- Forms: keyboard type/IME action, focus order, validation timing, error placement, preserving
  draft on rotation/process death (`configChanges` keeps views alive, but process death/Dialog
  reconstruction must be checked), no accidental dismiss losing data.
- Lists/grids: `RecyclerView` stable keys/adapters (`SwipeRVFragment`, `RVFragment`), swipe vs
  scroll conflict, drag-reorder edges (`DragHelper`), scroll position retention, top/bottom padding
  under nav bar/FAB.
- Accessibility/conventions: visible textual labels, touch targets, selected/checked state on
  custom controls (day chips, recurrence chips, font slider), color not the sole indicator,
  contrast across all six themes.
- Copy: meaning, grammar, consistency, units, action naming, EN/RU/IT parity; no truncation risk;
  errors explain what to do; rewarded ads/inventory transparent (reward, price, consent, cancel).
- Adaptive: `values-sw600dp` dialog margins, weights, phone/tablet/fold layout, landscape does not
  waste/break layout, no orientation/device branch; widget sizes/resize behavior.

## State and offer eligibility (mandatory for changed UI)

Before calling a state PASS, build an internal **state × element visibility matrix** for the whole
screen, including unchanged components that share the state with changed UI:

- Rows: first-run/tutorial, empty, populated, loading/error where reachable, locked/unlocked
  feature, insufficient/sufficient currency, rewarded ad ready/not-ready/offline, update available/
  not available, permission granted/denied, achieved/not achieved.
- Columns: primary content and actions plus every conditional banner, offer, upsell and secondary
  CTA. Record each element's visibility predicate and the product reason it belongs in that state.
- Read the predicates of all sibling offers/banners (update offer, permission banner, locked
  feature, product offers), even when their files are unchanged or rename-only. Read
  nearby source/resource comments as well: an explicit statement of intentional behavior is the
  product reason, not an implementation-derived assumption.
- A component-level review cannot establish that its host screen makes sense.

Derive `expected` from a user goal, an existing product rule or a deliberate consistency decision.
Explicit product-intent comments in source/resources and commit rationale count as such a decision;
when the rendered behavior matches the comment, mark the case against that expectation and do not
reopen it. Never derive expected behavior merely by copying what the implementation renders. If the
only reason for an element's presence is "the new code puts it there", product intent is unverified
and the case cannot be PASS. Do not manufacture a layout finding while leaving the applicability
question unanswered: first decide whether the element belongs in the state, using any documented
intent, then assess its geometry if it stays.

For `Current tasks`, explicitly compare empty vs populated and permission-banner shown/dismissed;
for hero/statistics and progress graph compare no completed tasks vs populated; for inventory
compare locked/unlocked and insufficient currency; for settings compare consent toggles and
destructive remove-hero confirmation steps. Include every conditional block in the same matrix.

For every changed conditional surface, execute at least one **state-contrast case** (for example,
empty versus populated, locked versus unlocked, offline versus online). Capture both states,
enumerate expected present **and absent** elements, and use UI-tree negative assertions where
possible. A screenshot that proves the new element is visible does not by itself prove that it
should be visible; documented product intent supplies the missing rationale. The evidence verifier
must challenge this matrix and reject PASS claims based solely on implementation-derived
expectations.

## Visual review of screenshots (mandatory for runtime)

For every changed screen/state, open the PNG with `ReadMediaFile` and judge:

1. **Hierarchy and composition** — one clear focal point/primary action; grouping and alignment
   (shared left/right edges); consistent content padding across screens; no floating orphan
   elements; date/time pickers, dialogs visually attached to context.
2. **Spacing and rhythm** — consistent gaps inside a section and between sections; edge padding not
   doubled; button heights/radii consistent; chips/inputs align; no cramped or excessive whitespace;
   text baselines align; icon optical size matches text.
3. **Clipping/overlap** — no text clipped/truncated mid-word/ellipsized unexpectedly, no overlap
   with icons/cards/system bars/IME/cutout, no off-screen primary action; long RU/IT strings and
   large font (app slider max and forced scale if checked) still readable and reachable. A
   resource/source comment may explicitly document an intentional visual trade-off; accept matching
   behavior instead of reopening the decision.
4. **State and feedback** — selected/disabled/loading states visibly distinct; errors visible next
   to the field or via clear message; empty state gives one clear next action; save/delete feedback;
   buttons disabled while saving; destructive actions separated/confirmed. Compare all visible
   banners/offers with the state × element matrix; flag orphaned promotional content and
   unjustified differences between sibling branches.
5. **Keyboard** — active field visible above keyboard, not covered by IME; primary action reachable
   (scrollable or pinned above IME); dialog content scrolls with keyboard; back hides keyboard
   before navigating; no layout jump hiding context.
6. **Adaptive layouts** — phone portrait/landscape, tablet, fold inner display: content uses width
   sensibly (max reading width, grids adjust), no stretched single-column form across 2688px, no
   clipped controls at fold/landscape; system nav/cutout safe; `values-sw600dp` dialog margins.
7. **Platform conventions / polish** — AppCompat widgets, ripple/selection, back behavior, top bar
   consistent, dialog scrim, corner radii from resources, widget preview/theme, no debug
   placeholders/lorem/TODO.
8. **Completeness vs expected state** — check for missing elements (field label, error text, CTA,
   close/back, selected indicator, loading/disabled cue) and extra/unrequested elements (stray
   spacers, duplicated labels, debug overlays). Compare borders/shapes (stroke widths, radii,
   elevation/drawables), icon identity/size/alignment, and exact surface/text colors against the
   theme attrs. If a previous release/run screenshot of the same screen/state exists in
   `build/release-audit` or user-provided references, compare side by side and report only real
   regressions. Ignore dynamic content (status-bar clock, network/battery icons, animation frame)
   unless it is app-rendered; capture screenshots at the same state for fair comparison.

Screenshot naming: `NN-screen-state-device-ext.png`, e.g.
`03-task-maker-keyboard-pixel-landscape-ru-font130.png`. Keep important states (empty, error,
keyboard, max font/forced scale, tablet, landscape, locked/unlocked, offline).

## Edge-case checklist (risk-based on changed flows)

Select the applicable checks using
`.agents/skills/android-emulator-qa/references/runtime-emulator.md` and record them in
`evidence.json.coverage`.
The project's required UI baselines remain mandatory for changed UI; unrelated dimensions do not
need coverage rows, while a consciously excluded related dimension needs `N/A` with a reason.

- **fontScale** app slider 1.0/1.1/1.2/1.3 on phone; verify system font_scale override behavior;
  1.3/1.5/2.0 via forced pref if used; check all changed screens/buttons/chips/dialogs.
- **Orientation** portrait ↔ landscape; content not clipped, state/scroll/selection/focus/top bar
  preserved (config changes handled in place); dialogs after rotation.
- **Keyboard**: every text input (task content, hero name, skill title, challenge title/days,
  numeric days): IME type, field + primary CTA visible, scroll to focused field, back closes IME
  first, dialog behavior, no submit-on-Enter bug.
- **Locales** EN ↔ RU ↔ IT (app locale): all changed strings present, no clipping, dates/plurals/
  units, RU/IT expansion; system locale change; `values`/`values-ru`/`values-it` parity.
- **Devices/windows**: Pixel_7_Concept, Pixel_Tablet, Foldable_4-3_inner_display; fold posture if
  simulatable; split-screen/narrow window (`wm size`/`$DEV resize 720x1280`), cutout, gesture +
  3-button navigation; widget sizes.
- **Scroll/state**: long lists (many tasks/skills/challenges/products), top/bottom padding, pull to
  end, scroll retained after opening details/dialogs/settings and returning, after rotation and font
  change; drag-reorder at edges; swipe vs scroll.
- **Lifecycle**: background/foreground, screen off/on, process death while on a nested screen
  (dialog stack restoration), activity recreation ("Don't keep activities"), widget action cold/
  warm, view/dialog leak after repeated open/close.
- **Inputs/boundaries**: empty task content, long text, challenge days 0/negative/non-numeric + no
  tasks, missing recurrence, hero `creator` name shortcut, import format v4/legacy/newer/malformed/
  duplicate, backup rotation 3, product unlock part/insufficient funds, double tap save/unlock/complete,
  rapid back during animation/save, delete confirmation cancel/confirm.
- **States/cancellation**: empty lists, locked features, insufficient currency, rewarded-video
  consent/offline/no-internet, update offer available/unavailable, permission banner/dialog,
  loading, cancelled SAF file picker, denied notification permission — no stuck loading/dead end.
- **Date/time**: midnight/day rollover for challenges/repeatable tasks/completed-today, month with
  28/29/30/31 days, leap year, years 2019–2025 graph bounds, timezone/date change while app open,
  alarm scheduling/notification times.

## Deliverable

Findings with screenshot path/UI dump report, screen + state + device, expected vs actual,
severity, and minimal fix direction. Mark checks not performed as UNVERIFIED with reason. Do not
report a visual issue from code alone as if you saw it; say "static risk, needs screenshot".
