---
name: design
description: Mobile app UI/UX design guidance for Android. Use when designing or redesigning screens, flows, onboarding, inventory/product dialogs, widgets, or a visual system in Epic to-do list. Covers concept exploration, reference research (Pinterest, Mobbin, Page Flows, app stores), Android/AppCompat conventions, UX research, typography, color, motion, accessibility, adaptive layouts, and platform conventions.
license: Complete terms in LICENSE.txt
---

# Mobile Product Design

Act as a mobile product design lead. The result should feel like a shipped app, not a web page
placed inside a phone frame. Be deliberate about hierarchy, touch ergonomics, platform conventions,
and the one thing a person should remember about the screen.

This skill is adapted from Anthropic's `frontend-design` for mobile product work. It is
project-aware: the app is Android-only, written in Kotlin with XML Views and AppCompat, has six
selectable themes (Default, Iron, Peach, Woody, Night, Pink), and supports English, Russian, and
Italian.

## 1. Pin the brief before designing

Answer these before proposing a direction:

- Who uses this, on what device, in what context (one hand, on the go, in bed)?
- What is the one job of this screen or flow?
- What is the primary action, and what is secondary?
- What platform conventions apply (Android + AppCompat; the app is Android-only)?
- What content is real, and what is placeholder?
- What must not change (existing navigation, theme attrs, coin/crystal economy, ad consent,
  localization)?

If the brief is incomplete, propose one concrete audience, context, and primary job, state it as an
assumption, and design against it.

## 2. Research before pixels

Collect 3–5 references from at least two different sources. Prefer shipped apps over concept shots.
Write down what you borrow and what you reject.

- **Pinterest** — visual mood, palette, typography, composition. Search queries like
  `gamified to-do list app ui`, `productivity game app`, `inventory unlock mobile app`,
  `onboarding mobile app`, `widget list app`. Save to a private board. Use it for direction, not
  for interaction truth.
- **Mobbin** — shipped screens and flows; filter by category and platform.
- **Page Flows** — onboarding, permission, empty-state, confirmation, and dialog flows.
- **UI Sources, Refero, Screenlane, Pttrns** — mobile patterns and screens.
- **Google Play** — real screenshots and reviews. Negative reviews reveal UX pain faster than any
  mood board.
- **Dribbble and Behance** — visual style only. Many concepts ignore platform constraints, keyboard
  behavior, and real content.
- **Figma Community** — UI kits and design systems; check the license before reusing.

Then read the sources that carry actual rules or evidence:

- **Android Developers** — layouts, insets/edge-to-edge, accessibility, adaptive layouts, large
  screens, widgets, back behavior.
- **Material 3 / Material Design** — foundations, components, styles, accessibility. The app uses
  AppCompat themes and its own theme attributes, so borrow principles rather than adding a new
  design system dependency.
- **Nielsen Norman Group** — mobile and tablet research.
- **Baymard Institute** — mobile forms, dialogs, and flow research.
- **WCAG 2.2 and WAI Mobile** — accessibility requirements.
- **Refactoring UI, Laws of UX, Designing for Touch, Mobile First, Atomic Design, The Design of
  Everyday Things** — craft lenses, not platform law.

Check the latest Android/Material updates, plus one or two recent NN/g or Baymard articles on the
specific pattern. Date the claims in your rationale. Never write "research shows" without a link.

Full links and usage notes: `references/research-and-guidelines.md`.

## 3. Concept work: five directions, one choice

For a new screen, a redesign, or a visual direction, do not implement the first idea. Run a concept
pass:

1. Research first, as above.
2. Propose **five distinct concepts**, not five color variants. Vary layout, hierarchy, navigation
   treatment, card composition, typography, motion, and the one memorable element. Keep Android
   conventions.
3. For each concept, write:
    - a name and a one-sentence idea;
    - two or three pros and two or three cons;
    - which reference inspired it and what you deliberately changed.
4. Render the concepts as **HTML mockups in a phone-sized frame** (about 390×844), with the same
   real content and the app's theme colors. Put them on one comparison page or a small index, open
   it in a browser, and compare them in a real render. A rendered comparison is more reliable than
   a paragraph.
5. Recommend one concept and explain why, but do not implement until the user chooses.
6. After the choice, implement only that direction. Keep the rejected concepts as notes; do not
   merge them into a Frankenstein.
7. Small fixes to an existing UI that do not change the concept do not need five concepts.

Why this works: it makes the decision explicit, forces real alternatives, and catches hierarchy and
spacing problems before XML/layout and Kotlin code exist.

## 4. Refine the chosen direction

Create a compact token system before building:

- **Color** — 4–6 named roles mapped to the app's theme attributes (`colorPrimary`,
  `colorPrimaryDark`, `colorAccent`, `colorSecondary`, `colorFrame`, `colorFrameBackground`);
  semantic action colors (`colorDone`, `colorEdit`, `colorCopy`, `colorDelete`,
  `colorStrength`, `colorIntellect`, `colorCreation`, `colorHealth`); check contrast across all
  six themes, especially Default and Night.
- **Type** — a clear scale from the existing styles (`TitleTextView`, `TextView`,
  `SecondaryTextView`, `ListItemContent`); weights and roles, not a new font per screen. Styles
  use system font scale and sp sizes.
- **Spacing and shape** — `@dimen/margin` 8dp, `@dimen/small_margin` 4dp, `@dimen/big_margin`
  16dp, `@dimen/border_radius` 8dp, dialog margins 25dp phone / 160dp `sw600dp`; a 4/8dp rhythm and a
  small set of radii/shape drawables.
- **Motion** — one purposeful transition language (`Animations`, `NavigationAnimations`,
  `HeroAnimations`); respect reduced motion.
- **One memorable element** — the hero avatar, a progress treatment, a chest/unlock moment, an
  illustration, a type moment. Spend boldness there and keep the rest quiet.

Avoid generic AI mobile tells unless the brief explicitly asks for them:

- cream background + high-contrast serif + terracotta accent;
- near-black background + one acid-green or vermilion accent;
- identical rounded cards for every kind of content;
- glassmorphism, blur, and gradient blobs everywhere;
- all-caps eyebrow labels above every heading;
- a floating pill navigation bar with blur;
- generic 3D icons or stock illustrations;
- everything centered, with tiny gray captions;
- more than one accent color competing for attention.

Platform conventions win over novelty. The app is Android: Material/Android patterns, edge-to-edge
insets, system back, and platform widgets are the baseline.

## 5. Structure the mobile experience

- One primary action per screen. Use progressive disclosure for the rest.
- Keep frequent actions inside the thumb zone. The list add button sits bottom-end; settings and
  edit actions sit in the hero header. Avoid making a critical action reachable only from a top
  corner on a large phone.
- Touch targets: at least 48×48 dp on Android (`Button` minHeight 48dp, `ImageViewButton` style
  48dp; the current list FAB is 45dp — check changed controls).
- Respect safe areas: status bar, cutout, navigation bar, keyboard, and gesture navigation.
  `MainActivity` handles system bar/cutout insets and dialog side insets; verify new screens use
  the same inset pattern instead of hardcoded status-bar padding.
- Navigation: 3 bottom destinations (`Tasks`, `Skills`, `Hero`); top nested tabs inside Tasks,
  Skills, and Hero; dialogs/drawers are full-screen overlays or framed dialogs. Tablets use
  `values-sw600dp` sizing (`dialog_margin`), not a separate navigation paradigm. Keep predictable
  back behavior (`fragmentStackMaster` + `OnBackPressedDispatcher`).
- Design every state: loading, empty, error, offline, success, disabled, insufficient currency,
  locked feature, permission denied. No dead ends.
- Forms: correct keyboard type (`EditText` styles), autofill policy (`importantForAutofill="no"` on
  app-internal names/tasks), inline validation next to the field, keyboard avoidance/scrollability.
- Onboarding/tutorials: `CreatorLearnDialog` overlays explain features; tutorials are dismissible
  (`Got it`) and can be forgotten/missed in Settings. Do not repeat what the interface already
  explains.
- Inventory/product dialogs: price, currency (coins/crystals), unlock progress, unlock/try on/
  activate/remove actions, and locked product entry points are clear. No fake urgency or dark
  patterns.
- Rewarded video: explain the reward before showing an ad (`RewardedVideoConsentDialog`), keep
  personalized-ads consent optional, show a clear no-internet/error message, and never imply that
  an ad is guaranteed.
- Widgets: glanceable current-task list; one lock/unlock path (unlock opens Inventory product
  dialog); honest locked and empty states; no network dependency.

Detailed checklist: `references/mobile-checklist.md`.

## 6. Fit the platform

The app is Android-only (minSdk 31, targetSdk 37). Platform behavior:

- Use AppCompat widgets and the app's own styles; do not add Material3 or Compose dependencies.
- Use edge-to-edge insets, system back, dialogs, bottom tabs, and launcher widget conventions.
- `MainActivity` declares many `configChanges` and handles rotation/font/layout changes in place;
  new UI must survive in-place configuration changes and keep scroll/focus/selection.
- Use `values-sw600dp` and responsive layouts for tablets/folds; do not branch on device model.
- Localize in English (default `values`), Russian (`values-ru`), and Italian (`values-it`).

## 7. Build it in Android Views

- Use theme attributes (`?attr/colorPrimary`, `?attr/colorPrimaryDark`, `?attr/colorAccent`, etc.)
  and existing styles/dimens. Do not hardcode colors, radii, typography, or surfaces that already
  exist in the theme.
- The app has six themes switched by `ThemeMaster` (`DefaultTheme`, `IronTheme`, `PeachTheme`,
  `WoodyTheme`, `NightTheme`, `PinkTheme`). Check changed UI in the default theme, and verify that
  custom colors do not break the other themes; do not invent a new theme ad hoc.
- Use standard Android/AppCompat components (`EditText`, `Button`, `Spinner`, `CheckBox`,
  `RecyclerView`, `ScrollView`, custom `Dialog`/`UIFragment` framework). Create a wrapper only when
  it carries its own repeated behavior or logic. One-off blocks stay near the screen.
- Same semantic blocks share layout includes/styles and inner padding; pass the difference as a
  parameter/resource, not a copy.
- Primary and secondary actions use common controls with one height and shape. Do not rebuild a
  button from `FrameLayout` + `TextView`.
- Visual similarity does not make blocks one entity. Do not reuse a domain component in another
  domain or change its contract for a new feature.
- Add a component to shared styles/layouts only for a repeated pattern.
- Use `values-sw600dp/dimens.xml` and existing insets helpers; avoid hardcoded screen dimensions
  or device checks.
- Respect `WindowInsetsCompat` for system bars, cutouts, and keyboard. Check gesture and 3-button
  navigation, cutouts, and fold postures.
- Layout previews (Android Studio, `tools:` attributes) use fake data only. Never use the real
  database, network, ads, or payments in a preview. When this skill is invoked by `release-audit`,
  apply its release filter instead: IDE-only layout preview/tools attributes are excluded from
  findings.
- Check the app font-size slider at `1.0`, `1.1`, `1.2`, `1.3`; note that the app overrides the
  system font scale with its saved preference, so verify `1.5`/`2.0` only if you can force the
  saved preference or mark it unverified. Check phone, tablet, and fold widths.
- Preserve scroll position, focus, selection, and the top bar when state changes.
- Keep English, Russian, and Italian in parity: `res/values`, `res/values-ru`,
  `res/values-it`; `res/values-sw600dp` for dimens. Update every language when user-facing text
  changes.

## 8. Critique before declaring done

- Review a screenshot or rendered preview; a picture catches hierarchy and spacing errors that code
  review misses.
- Check: one clear focal point, readable contrast, touch targets, thumb reach, state coverage,
  motion purpose, and copy across themes and locales.
- Compare against the references. Name what you borrowed and what you deliberately rejected.
- Remove one accessory. If a decoration does not serve the brief, cut it.
- Report what you verified and what you could not verify. Do not claim a visual check you did not
  run.

## 9. Write for the interface

- Write from the user's perspective, in plain language. Name things by what people recognize, not by
  how the system is built.
- Use active voice and sentence case. A button says exactly what happens: "Save changes", not
  "Submit".
- Keep the same action name through the flow: "Unlock" produces "Unlocked".
- Errors explain what happened and what to do next. They do not apologize and they are never vague.
- An empty screen is an invitation to act, not a mood piece.
- Keep copy short enough for one line on a small phone and for Russian/Italian text expansion.

## 10. Project gates

Before finishing, verify against the project's own rules:

- `AGENTS.md` — no DI, no architecture layers, no mappers, no premature abstractions, direct DAO,
  standard Android/AppCompat components.
- `./gradlew check` — Detekt (warnings as failures, ktlint wrapper), Android lint for both flavors
  (`warningsAsErrors = true`, `checkDependencies = true`). There are no custom Detekt rules in this
  project.
- Localization parity between `values`, `values-ru`, and `values-it`.
- Font-slider scales, fold/tablet, IME, cutout, scroll, focus, and top-bar checks.
- No real database, network, ads, or payments in previews.
- No Compose-only guidance (the project uses XML Views/AppCompat).

## References

- `references/research-and-guidelines.md` — platform guidelines, research, inspiration sources, and
  how to use them.
- `references/mobile-checklist.md` — the detailed mobile design and QA checklist.
- `AGENTS.md` — repository rules that override generic design advice.
