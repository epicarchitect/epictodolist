# Mobile design and QA checklist

Use this checklist for every screen, flow, onboarding step, inventory unlock, rewarded-video
dialog, or widget. Skip items that do not apply and say why.

## 0. Concept work (design or redesign only)

- [ ] Research was done before proposing concepts.
- [ ] Five distinct concepts were proposed, not five color variants.
- [ ] Each concept has a name, one-line idea, pros/cons, and a reference note.
- [ ] Concepts were rendered as HTML mockups in a phone-sized frame, with the same content and the
  app's theme tokens.
- [ ] Concepts were compared in a real browser render.
- [ ] The user chose a concept before implementation started.
- [ ] Small UI fixes that did not change the concept skipped this step.

## 1. Brief and audience

- [ ] The screen has one primary job and one primary action.
- [ ] The audience and context are stated: one hand, on the go, in bed, at the gym.
- [ ] The platform is stated: Android (app is Android-only).
- [ ] Real content and placeholder content are separated.
- [ ] Existing constraints are named: navigation, theme attributes, coin/crystal economy, locale
  set (EN/RU/IT), accessibility, no new UI framework dependencies.

## 2. Layout and ergonomics

- [ ] Primary actions are reachable with a thumb on a large phone.
- [ ] Critical actions are not reachable only from a top corner.
- [ ] Touch targets are at least 48×48 dp on Android (`Button` minHeight 48dp, `ImageViewButton`
  48dp).
- [ ] Spacing follows the existing 4/8/16dp dimensions (`@dimen/small_margin`, `@dimen/margin`,
  `@dimen/big_margin`), not arbitrary values.
- [ ] Safe areas cover the status bar, cutouts, navigation bar, and gesture navigation using the
  app's `WindowInsetsCompat` pattern.
- [ ] The keyboard does not cover the active field or the primary action; forms/dialogs are
  scrollable where needed.
- [ ] Content is readable at narrow widths and does not rely on fixed widths.
- [ ] Destructive actions are visually and spatially separated from frequent taps and confirmed
  (`ConfirmDialog`).

## 3. Typography and color

- [ ] Type roles come from existing styles (`TitleTextView`, `TextView`, `SecondaryTextView`,
  `ListItemContent`); no ad-hoc font sizes unless justified.
- [ ] Body copy is at least 14sp; smaller roles are reserved for badges and secondary metadata.
- [ ] Text scales with the app font-size slider (1.0/1.1/1.2/1.3) and system/forced scales without
  clipping or overlap; `lines`/`ellipsize` behavior is intentional.
- [ ] Line length is comfortable on a phone; no dense paragraphs.
- [ ] Body contrast meets 4.5:1; large text and UI components meet 3:1 across all six themes.
- [ ] Color is never the only way to convey meaning (strength/intellect/creation/health use both
  color and icons/labels).
- [ ] Each theme has enough surface separation and text contrast (`colorPrimary`,
  `colorPrimaryDark`, `colorAccent`, `colorSecondary`, `colorFrame`, `colorFrameBackground`).
- [ ] One accent color carries attention; the rest is quiet.

## 4. Navigation

- [ ] Bottom navigation has 3 destinations (`Tasks`, `Skills`, `Hero`).
- [ ] Nested top navigation stays within 2–3 destinations per section (`Tasks`: Current/Repeatable/
  Completed; `Skills`: Skills/Challenges/Achievements; `Hero`: Hero/Inventory/Creator).
- [ ] Tablets and foldables adapt via `values-sw600dp`/responsive layouts rather than device checks.
- [ ] Back behavior is predictable (`fragmentStackMaster`, `OnBackPressedDispatcher`); system back
  closes dialogs before leaving.
- [ ] Dialogs are used for contextual tasks, not primary destinations.
- [ ] The current location is visible in the navigation.
- [ ] Scroll position, focus, selection, and top bar survive state changes (in-place config changes,
  returning from dialogs/editors, reordering).

## 5. States and feedback

- [ ] Loading: `LoadingFragment` only for short waits; no stale overlay blocking the app.
- [ ] Empty: explains what will appear and invites the first action (`There are no current tasks.`,
  `There are no skills.`, etc.).
- [ ] Error: says what happened, what to do next, and offers retry where applicable.
- [ ] Offline: explains the limitation (e.g. rewarded video shows `No internet connection`) and
  preserves work.
- [ ] Success: confirms the result without a modal when inline feedback is enough.
- [ ] Disabled: explains why the action is unavailable.
- [ ] Permission denied: offers a path to settings (`PermissionHintDialog`, reminder banner).
- [ ] Insufficient currency: explains missing coins/crystals and offers the rewarded-video path
  when available.
- [ ] Locked feature: `LockedProductFragment` clearly names the feature and links to unlock.
- [ ] No dead ends; every state has a next step.
- [ ] Destructive actions ask for confirmation or offer undo.

## 6. Forms and input

- [ ] The keyboard type matches the field (`EditText` style, `inputType`, `imeOptions`).
- [ ] Autofill is disabled intentionally on internal app fields (`importantForAutofill="no"`).
- [ ] Labels/placeholders are clear; placeholders are not the only context where it matters.
- [ ] Validation happens at the right time (e.g. challenge days/tasks, recurrence required).
- [ ] Errors appear next to the field or as a clear message and explain the fix.
- [ ] The primary action stays reachable while the keyboard is open.
- [ ] The form preserves entered data on rotation/config changes where expected.

## 7. Onboarding and tutorials

- [ ] The first screen shows value before asking for anything (first-run hero creation).
- [ ] Analytics consent is optional and clearly explained before checking/sending.
- [ ] Tutorials (`CreatorLearnDialog`) are skippable/dismissible and can be replayed or skipped in
  Settings.
- [ ] Permissions are requested in context (notifications after unlocking notification features),
  not at cold launch.
- [ ] There is a path for "not now" and a way to recover later (reminder permission dialog/banner).
- [ ] The onboarding does not repeat what the interface already explains.

## 8. Monetization and ads

- [ ] In-game products clearly show price in coins/crystals, required parts/progress, and the
  unlock/try-on/activate/remove actions.
- [ ] Rewarded video is opt-in: explain the reward (`Watch video for 100 coins?`, etc.), show the
  consent dialog when personalized ads are not enabled, and allow cancel.
- [ ] `ConfirmDialog`/consent dialog never hides the cancel path.
- [ ] No fake urgency, fake discounts, or confusing toggle patterns.
- [ ] The free path remains usable and understandable; features can be earned by completing tasks
  and achievements.
- [ ] Real ad fill/store review/update prompts are marked UNVERIFIED rather than assumed.

## 9. Widgets

- [ ] The widget is glanceable in one second (`TaskListWidget` shows current tasks).
- [ ] It has one primary action, not a miniature app.
- [ ] Locked state clearly says the widget is locked and its unlock button opens Inventory.
- [ ] Empty state says there are no tasks.
- [ ] It respects the theme colors and the system's size modes/resize behavior.
- [ ] It does not depend on a network call to show its core value.

## 10. Motion and haptics

- [ ] Motion has a purpose: explain a change (`Animations`, `NavigationAnimations`,
  `HeroAnimations`), confirm an action, or direct attention.
- [ ] Transitions are short enough not to block the next action.
- [ ] Reduced motion is respected where supported.
- [ ] Haptics/vibration confirm meaningful notifications, not every tap.
- [ ] There is no decorative animation loop that competes with content.

## 11. Accessibility

- [ ] Every interactive element has a semantic role and a visible or described label where the
  layout provides one.
- [ ] Meaningful icons have `contentDescription`; purely decorative icons use `@null` (check the
  existing layout conventions).
- [ ] Focus order follows the visual order.
- [ ] Text scaling, bold text, and high contrast do not break the layout.
- [ ] Touch targets and spacing pass the platform checks (`ui_tree_audit.py` output reviewed).

## 12. Localization

- [ ] English (`values`), Russian (`values-ru`), and Italian (`values-it`) strings are in parity.
- [ ] Text expansion of 30–40% does not clip buttons or cards.
- [ ] Plurals, dates, numbers, and units use the platform formatters/resources.
- [ ] The layout does not depend on English word length.
- [ ] RTL is considered if the app adds an RTL locale (currently `supportsRtl="false"`).

## 13. Adaptive layout

- [ ] `values-sw600dp` dimensions or responsive weights drive tablet/fold adjustments.
- [ ] Phone, tablet, and fold widths are checked.
- [ ] Supporting panes or wider dialog margins are used where they reduce navigation depth.
- [ ] Fold posture and hinge do not hide controls.
- [ ] State is preserved when the window resizes or the device folds.
- [ ] The layout does not branch on device model.

## 14. Platform fit

- [ ] Android uses AppCompat themes, edge-to-edge insets, and system back conventions.
- [ ] Icons and controls use the existing drawable/style weight and alignment.
- [ ] System UI, status bar, and navigation bar treatment match the active theme.
- [ ] No Compose or iOS assumptions are introduced into this Android Views project.

## 15. Android Views implementation

- [ ] Colors, typography, dimensions, and surfaces come from theme attrs/styles/dimens.
- [ ] All six themes are respected; a new theme is a separate product decision.
- [ ] Standard Android/AppCompat components are used; wrappers exist only for their own logic.
- [ ] Layout previews (`tools:` attributes) cover normal and important edge states where added;
  `release-audit` excludes IDE preview-only code from release findings.
- [ ] Previews use fake data; no real database, network, ads, or payments.
- [ ] App font slider values and forced font scales are checked; large text does not clip.
- [ ] The screen has no unnecessary new layers, model copies, mappers, or single-use abstractions.
- [ ] The diff follows `AGENTS.md` and Detekt/lint configuration.

## 16. Review and evidence

- [ ] A screenshot or rendered preview was reviewed.
- [ ] The result was compared with the 3–5 references.
- [ ] The design rationale names what was borrowed and what was rejected.
- [ ] One decorative element was removed if it did not serve the brief.
- [ ] `./gradlew check` passes.
- [ ] The final report states what was verified and what was not.

## 17. Project-specific gates

- [ ] `git status --short` and `git diff` were read before editing.
- [ ] Foreign changes were not touched.
- [ ] `./gradlew check` was run after code changes.
- [ ] Detekt warnings are not hidden with baselines or suppressions.
- [ ] `values`, `values-ru`, and `values-it` keys are in parity.
- [ ] No iOS project exists; do not add iOS-only steps.
- [ ] Layout preview coverage (if layouts are edited) was updated. This applies to design/development
  work; `release-audit` does not report IDE preview-only code.
- [ ] Font scale (in-app slider and forced restriction), fold, keyboard, gesture/3-button navigation,
  cutout, scroll, focus, selection, and top bar were checked.
