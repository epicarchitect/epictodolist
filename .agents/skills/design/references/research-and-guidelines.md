# Research and guidelines for mobile product design

Use this file before choosing a visual direction. Read in this order:

1. **Platform guidelines** — normative behavior. Follow them unless the brief gives a deliberate
   reason not to.
2. **UX research** — evidence about what tends to work. Probabilistic, not a rulebook.
3. **Inspiration** — visual and interaction references. Borrow principles, not pixels.
4. **Craft** — lenses for hierarchy, spacing, type, and touch ergonomics.

## 1. Platform guidelines

### Google / Android / Material

- [Android Developers — Design & Plan](https://developer.android.com/design) — root hub.
- [Develop UI for Android](https://developer.android.com/develop/ui) — layouts, Views, input,
  system UI.
- [Edge-to-edge](https://developer.android.com/develop/ui/views/layout/edge-to-edge) — insets,
  system bars, cutouts.
- [Window insets](https://developer.android.com/develop/ui/views/layout/insets) — safe areas and
  keyboard.
- [Large screens](https://developer.android.com/guide/topics/large-screens) — tablets, foldables,
  desktop.
- [Support different screen sizes](https://developer.android.com/develop/ui/views/layout/support-multi-window-mode) —
  configuration changes and adaptive resources.
- [Accessibility](https://developer.android.com/develop/ui/views/accessibility) — labels, touch
  targets, semantics.
- [Material 3](https://m3.material.io/) — foundations, components, styles, accessibility,
  Material 3 Expressive. The app uses AppCompat/custom themes, so use principles and tokens
  carefully rather than adding dependencies.
- [Material Design dark theme](https://m2.material.io/design/color/dark-theme.html) — contrast and
  elevation (the app has a Night theme plus other bright themes).
- [App widgets](https://developer.android.com/develop/ui/views/appwidgets) — glanceable widgets,
  RemoteViews, update behavior.

### Apple

The app is Android-only; Apple HIG is not a normative source here. Use it only as optional
inspiration when analyzing cross-platform mobile patterns.

## 2. UX research

Use these to pressure-test a pattern, not to decorate an opinion.

- [Nielsen Norman Group — Mobile](https://www.nngroup.com/topic/mobile/) — mobile usability,
  navigation, touch, and content.
- [Nielsen Norman Group — Mobile and tablet](https://www.nngroup.com/topic/mobile-and-tablet/) —
  reports and articles.
- [Baymard Institute — Mobile e-commerce](https://baymard.com/blog/mobile-ecommerce) — mobile flows,
  forms, checkout, and friction.
- [WCAG 2.2](https://www.w3.org/TR/WCAG22/) — contrast, target size, focus, motion, and input
  requirements.
- [WAI Mobile](https://www.w3.org/WAI/mobile/) — mobile accessibility guidance.

Rules:

- Check the latest Android/Material release notes for the component or pattern you are using.
- Read one or two recent NN/g or Baymard articles on the specific pattern (onboarding, dialog,
  forms, navigation). Date the claim in your rationale.
- Do not write "research shows" without a link. If the evidence is thin, say it is a judgment call.
- Distinguish normative platform rules from probabilistic research from visual inspiration.

## 3. Inspiration sources

### Primary: shipped apps and flows

- [Mobbin](https://mobbin.com/) — shipped iOS and Android screens and flows. Best for real
  navigation, onboarding, settings, and dialogs.
- [Page Flows](https://pageflows.com/) — recorded user flows. Best for onboarding, permission,
  empty states.
- [UI Sources](https://www.uisources.com/) — curated mobile patterns.
- [Refero](https://refero.design/) — screens from real products.
- [Screenlane](https://screenlane.com/) — mobile app design inspiration.
- [Pttrns](https://pttrns.com/) — mobile UI patterns.
- [Google Play](https://play.google.com/store) — screenshots and reviews. Read negative reviews
  for friction screenshots hide.

### Secondary: visual direction

- [Pinterest](https://www.pinterest.com/) — mood, palette, typography, composition. Use search
  queries, not a generic home feed.
- [Dribbble](https://dribbble.com/) — visual style. Many shots ignore keyboard behavior, real
  content, and platform constraints.
- [Behance](https://www.behance.net/) — case studies and visual systems. Treat as concept work until
  proven in a shipped app.
- [Figma Community](https://www.figma.com/community/) — UI kits, design systems, templates. Check
  the license.

### How to use Pinterest well

1. Search for the job, not the vibe: `gamified to-do list app ui`, `productivity game app`,
   `inventory unlock mobile app`, `onboarding mobile app`, `widget list app`.
2. Save 10–15 pins to a private board, then cut to 3–5 that share a real direction.
3. Extract palette, type pairing, spacing, and one composition idea. Do not copy a branded layout or
   artwork.
4. Use Pinterest for visual direction. Use Mobbin, Page Flows, and app stores for interaction truth.

## 4. Craft and design-system lenses

These are not platform rules. Use them to improve hierarchy and execution.

- **Refactoring UI** — [refactoringui.com](https://www.refactoringui.com/) — hierarchy, spacing,
  color, depth, and practical visual polish.
- **Laws of UX** — [lawsofux.com](https://lawsofux.com/) — Fitts, Hick, Jakob, Miller, and other
  cognitive principles.
- **Designing for Touch** — Josh Clark — touch ergonomics, gestures, and mobile interaction.
- **Mobile First** — Luke Wroblewski — content priority and progressive disclosure.
- **Atomic Design** — Brad Frost —
  [atomicdesign.bradfrost.com](https://atomicdesign.bradfrost.com/) — design-system structure.
- **The Design of Everyday Things** — Don Norman — affordances, signifiers, feedback, and mental
  models.

## 5. Research protocol

For each screen or flow:

1. Collect 3–5 references from at least two source types. Prefer shipped apps for interaction.
2. Label each reference: **pattern** (navigation, dialog, onboarding), **visual** (palette, type,
   composition), or **interaction** (gesture, motion, feedback).
3. Write one short paragraph: what you borrow, what you reject, and why.
4. Time-box research to 20–30 minutes. Stop when the direction is clear; do not keep collecting
   pins.
5. Cite the source in the design rationale. If you use a research claim, link it and date it.
6. Never copy a branded layout, illustration, icon set, or proprietary asset.

## 6. Currentness checklist

Before finalizing:

- [ ] Checked the current Android Developers / Material page for the pattern.
- [ ] Read at least one recent NN/g or Baymard article on the specific pattern.
- [ ] Checked WCAG 2.2 for contrast, target size, focus, and motion.
- [ ] Dated any research claim and linked the source.
- [ ] Separated platform rules from research from inspiration in the rationale.
