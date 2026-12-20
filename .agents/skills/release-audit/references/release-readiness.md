# Release and store readiness

Use for `release-audit` step 3. Every item needs command output or artifact evidence; unavailable
manual/store steps are marked UNVERIFIED, not assumed.

## Build and automated gates

- `./gradlew check` passes (Detekt warnings-as-errors incl. ktlint wrapper, Android lint for
  `googleplayDebug` and `rustoreDebug`). Save failure output if red; do not suppress findings.
  The project has no custom Detekt rule module and currently no unit-test sources.
- Build all affected variants:
  - `./gradlew assembleGoogleplayDebug assembleRustoreDebug`
  - `./gradlew assembleGoogleplayRelease assembleRustoreRelease`
    (release signing uses `secrets.properties` + `signing.jks`; never print their values; if signing
    config is missing/fails, report the exact failure and mark release artifact checks UNVERIFIED).
  - `bundleGoogleplayRelease` / `bundleRustoreRelease` if Play/RuStore upload bundle is the
    deliverable (outputs under `build/outputs/bundle/<flavor>Release/*.aab`).
- Lint reports: check `build/reports/` and variant lint tasks; `warningsAsErrors=true`,
  `checkDependencies=true`. Current Detekt/lint configuration and deliberate rule changes are
  accepted project policy; do not create findings or decisions about restoring, enabling, disabling
  or rewording rules.
- Verify release artifact properties with the deterministic helper and save its output:
  ```bash
  python3 .agents/skills/release-audit/scripts/artifact_audit.py \
    build/outputs/apk/googleplay/release/epictodolist-*-googleplay-release.apk
  python3 .agents/skills/release-audit/scripts/artifact_audit.py \
    build/outputs/apk/rustore/release/epictodolist-*-rustore-release.apk
  ```
  It prints size, SHA-256, package/versionCode/versionName, min/target SDK, manifest flags
  (`debuggable`, `allowBackup`, backup/data rules, cleartext, localeConfig), all permissions,
  exported components (app vs SDK), app-owned exported mismatch warnings, mapping/native symbols,
  and `WARNINGS`. Required invariants include release not debuggable and `allowBackup=false`.
  Compare app-owned exported components (`MainActivity`, `TaskListWidget`) and per-flavor
  permissions/intent filters with the current source manifest and intended platform contracts;
  review SDK components separately (AppMetrica, Yandex Mobile Ads, Play Core, RuStore). The helper's
  built-in expected exported set is a snapshot, not an immutable product policy. If an intentional
  app change makes the helper or this reference stale, record a `tooling` finding for a separate
  task; never edit the skill during an app-fix session and never reshape the app just to match the
  stale snapshot. For AAB: use `bundletool dump manifest --bundle <app.aab>` if available; with no
  local bundletool mark AAB manifest inspection UNVERIFIED (APK audit does not cover AAB).
- Debug artifacts are not release deliverable: `assemble*Debug` only for emulator QA; check no
  debug build is staged/uploaded accidentally.
- Versioning: `.agents/skills/release-notes/scripts/release_scope.py` puts the boundary at the last
  commit that raised `versionCode` in the root `build.gradle.kts` (normally the previous release
  commit). If current `versionCode`/`versionName` still equal that boundary value, this is expected
  for a pending release candidate: record "bump `versionCode`/`versionName`, rebuild APK/AAB and
  re-run artifact audit" as a manual pre-release step (and in `manual_steps` of the presentation),
  NOT as a Blocker finding by itself. Report Blocker/Critical only if the user says the artifacts are
  ready for store upload, an upload was attempted, or an explicit bump duplicates an already
  published store version. When the version already differs from the boundary, verify it is greater
  than the boundary value. `archivesName` uses `versionName` automatically. DB schema version change
  (Room `epic_db` is v9) requires a migration and upgrade-with-data verification.
- Missing tests, screenshot-test infrastructure and other coverage gaps are not release findings.

## Release artifact smoke and R8

- R8/minify/shrink enabled for release in root `build.gradle.kts`; ProGuard files listed
  (`proguard-rules.pro` + `proguard-mapping.txt` applied via `-applymapping`). Run the
  `r8-analyzer` skill on `build/outputs/mapping/<flavor>Release/` (mapping.txt, configuration.txt,
  seeds.txt, usage.txt, configanalyzer.*) and `proguard-rules.pro`; check for missing/over-broad
  rules, reflection failures, removed classes needed by serialization/Room/resources/Gson
  (`TypeToken`, import/export models), and apply-mapping compatibility. Mapping files exist for
  both release flavors (artifact_audit prints existence + SHA-256 of APK).
- Install release APK on a fresh emulator through `android-emulator-qa`
  (`DEV=.agents/skills/android-emulator-qa/scripts/device.sh`, then `"$DEV" install
  <path-to-release-apk>`; clear data),
  run the changed key flows + core smoke (first-run hero creation/tutorials, task create/edit/
  complete/delete, skills, repeatable tasks, challenges, notifications, inventory/unlock, settings,
  export/import, widget locked/unlocked, update offer) on both flavors where signing/build exists.
  Check:
  - no R8/ClassNotFoundException/NoSuchMethodError crash; logcat clean;
  - no debug tools/leak libraries/logging; no sensitive log output;
  - widget action/import-export still work under R8 (Gson reflection, Room generated code, enums,
    XML vector/theme resources).
- Check release vs debug manifest/resource differences: debug-only permissions/components absent;
  `allowBackup=false`, data extraction rules, exported components identical intended set.
- API level coverage: release supports `minSdk=31`, but local AVDs are API 36/37. Verify lint has
  no NewApi issues and test on an API 31 device/AVD if available; otherwise mark API 31 UNVERIFIED
  and recommend Play pre-launch report / physical device coverage.
- Dependency/size sanity: compare release APK/AAB size vs previous release if available; verify
  dependencies are declared in `gradle/libs.versions.toml` (no ad-hoc versions in
  `build.gradle.kts`), no unwanted SDKs/permissions from merged manifest (`build/outputs/
  sdk-dependencies/` artifacts if present). No CVE scanner is configured in this repo — do not claim
  a vulnerability scan; state it as UNVERIFIED if relevant.
- Baseline profiles: check whether the project configures a custom baseline profile; if absent,
  record only the limit of the performance evidence (dependency/profileinstaller outputs are not a
  custom journey baseline). Do not propose test infrastructure or coverage work.

## Store/privacy/content readiness

- Permissions: every manifest permission is justified and used by code/sdk, and matches Play Data
  Safety/RuStore declaration. Verify the actual current manifest and code rather than relying on the
  skill's snapshot (`POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `SCHEDULE_EXACT_ALARM`,
  `SET_ALARM`, `INTERNET`, `ACCESS_NETWORK_STATE`, `VIBRATE`, merged `AD_ID` etc.). `SET_ALARM`
  appears declared but verify whether code uses it; an unused permission needs evidence and a minimal
  removal decision. Never add a feature merely to justify an existing permission. Review
  SDK-merged permissions per flavor.
- Privacy/data safety: analytics (AppMetrica) disclosed and consent-gated; Yandex Mobile Ads /
  advertising ID and personalized-ads consent disclosed; local tasks/skills/hero data,
  export/import, widgets, no accounts; privacy policy link in Settings/Creator
  (`https://epicarchitect.github.io/epictodolist/privacy.html`) opens a valid page; Data Safety
  answers match actual collection/sharing. Check no additional analytics/ads SDKs added without
  declaration.
- Monetization compliance: no paid purchase/subscription flow is enabled (`BillingLogic` commented,
  Support Creator hidden) — verify no accidental purchase UI in release. In-game unlock prices
  (coins/crystals) and rewarded-video consent copy must be transparent; no external payment links
  violating store policy. Use `android-emulator-qa` recipes (hero name `creator` for currency;
  real UI unlock) and verify offline/consent paths. Real store ad fill/review/update prompts remain
  manual/unverified without store/network accounts.
- Target API: targetSdk/compileSdk 37; confirm current Play target API deadline requirement (check
  official Play policy at audit time if relevant) and edge-to-edge/behavior changes tested.
- Store listing: inspect any store-listing materials provided by the user (this repository has no
  `store-listing/` directory; mark store text/screenshot parity UNVERIFIED if no materials are
  supplied), no mention of removed features/stale prices, no other-store mentions in copy,
  feature graphic/icon/screenshots match current UI. Screenshots for store may require manual
  capture — list as UNVERIFIED if not produced.
- Store release notes: invoke `.agents/skills/release-notes/SKILL.md` with the detected scope and
  `AUDIT_OUT`. It owns the RU/EN pair, `store-notes/ru.txt`/`en.txt` and validation. Include the
  validated pair in `presentation-data.json` (`store_notes`) so it is copyable from the presentation
  slide, and keep "paste the same RU/EN text into both consoles" in manual steps. Actual store
  console entry remains UNVERIFIED.
- Localization: `values` / `values-ru` / `values-it` key/placeholder/plural parity;
  `locales_config.xml` declares en/ru/it; widget strings in all three languages; platform-level
  strings (app name, widget name/description) translated. There is no automated localization test;
  verify parity and semantics/grammar/units manually or with a script and record the result.
- Widget: metadata XML (`minWidth/minHeight/resizeMode/updatePeriodMillis/previewImage` in
  `res/xml/task_list_widget_metadata.xml`), label, receiver exported status, preview image, locked/
  unlocked state in all locales; widget update after task/product/settings changes; deep action
  `unlock_task_list_widget` to Inventory product dialog; sizing on tablet/fold. Read metadata/layout
  comments before judging: deliberate picker clipping or sizing documented there is accepted product
  intent when implementation matches.
- Review/update flows: googleplay Play In-App Review/Update and rustore RuStore equivalents cannot
  be fully tested without store/account; verify reachable eligibility behavior statically or through
  runtime cases (update offer visibility, no crash when store absent, RuStore redirect comment
  behavior) and mark the real prompt launch UNVERIFIED. Do not report missing tests. `StoreLogic`
  update offer and `CreatorFragment` rate flow are smoke-tested on emulator.
- Deep links/actions: verify shipping activity intent filters and actions; widget PendingIntents;
  no exported test components. There are no external deep-link extras; verify `unlock_task_list_widget`
  action cold/warm and ignore/graceful handling of unknown actions.
- No iOS/no Compose note: there is no iOS target and no Compose UI in this project; do not add
  iOS/Compose checks.

## Rollout and post-release readiness

Prepare these before upload (record the plan in the presentation; store actions remain manual/UNVERIFIED):
- **Mapping and symbols**: preserve `mapping.txt` and `native-debug-symbols.zip` (if generated) for
  the exact uploaded build (upload mapping to Play, keep for RuStore/hotfix crash deobfuscation);
  never overwrite mapping from a different build. Remember `proguard-mapping.txt` is applied during
  R8 — keep it consistent with uploaded builds.
- **Staged rollout**: define track order (internal/closed → production %, e.g. small % then
  expand) and promotion criteria before release. Decide who watches crash/ANR/vitals after publish.
- **Halt/rollback plan**: define thresholds before rollout (e.g. crash/ANR above baseline or
  Android Vitals bad-behavior threshold, store rejection, economy/ad regression); on breach halt
  rollout and ship a hotfix (installed apps cannot be downgraded; `versionCode` must increase,
  DB migrations must remain forward-compatible). Verify rollback/hotfix path and that previous
  release artifacts/mapping are retained.
- **Post-release verification**: after store publish, install the store build on a clean device,
  smoke the changed flows + widget action/import-export/unlock, watch crash/ANR/Android Vitals and
  AppMetrica events, verify store listing and privacy forms published correctly, monitor reviews
  for regressions. If analytics crash reporting is used, confirm events arrive.

## Manual-only checklist (report as UNVERIFIED unless user confirms)

- Play Console / RuStore Console: upload AAB/APK, paste the same validated RU/EN `store-notes`
  into both "What's new" fields, Data Safety form, content rating, pricing, product/inventory
  descriptions, release tracks/staged rollout plan, signing upload key, store listing review, Play
  pre-launch report / Android Vitals review.
- Real store review/update prompts with store account; lucky/full rewarded-video ad fill and
  reward grant with the real Yandex ad network; store SDK/server behavior.
- Physical device checks not simulatable headlessly: API 31 device, fold hinge posture, real
  cutout, real keyboard/IME behavior, real performance/jank/baseline profile, thermal/network
  conditions, widget launcher placement/pinning on MIUI, backup/transfer Android-to-Android.
- Upgrade from previous published APK if that APK/signing key is not available locally.
- AAB manifest inspection if bundletool is unavailable.

## Internal evidence to gather

Keep these for your own verification — do not paste paths/logs into presentation-visible text;
translate outcomes into human `checks`/findings/summary:
commands + outputs for check/builds, `artifact_audit.py` output (with APK SHA-256, permissions,
exported components, warnings) for both release flavors, mapping/R8 findings, release smoke
logs/screenshots, manifest/permission diff per flavor, localization parity result, store listing
summary if available, rollout/halt criteria, and a clear manual-unverified list.
