# Architecture and project-rules review

Use for the static architecture/rules track of `release-audit`. The project's `AGENTS.md` is
authoritative; this file turns it into review questions and evidence rules.

## Ground rules

- Read `AGENTS.md` in full and the changed diff before judging. Findings outside changed code are
  allowed only for release-wide risks (crash, security, data loss, broken build) and must be marked
  as pre-existing.
- Do not propose adding DI frameworks, layers/repositories/use-cases/mappers/data sources, a single
  ViewModel, model copies in UI, one-to-one mappers, or abstractions "for the future". These are
  prohibited by `AGENTS.md`. This project follows its own Logic/Repository/DAO structure; do not
  introduce Compose, Koin/Hilt, KMP, or new architectural packages.
- Do not suggest refactors for style only. A finding must name a concrete, reachable failure or a
  current `AGENTS.md` rule violation. A theoretically possible race, provider failure, overflow or
  platform quirk without a reachable path is an assumption, not a defect to fix.
- Treat current naming, Detekt/lint configuration and deliberate deletions as fixed project
  decisions. Never propose changing, restoring, enabling, disabling or rewording rules and never open
  a `decision` about them. Review only whether the current checks pass and whether production
  behavior has a concrete defect.
- Nearby source/resource comments that explicitly state intentional product behavior are product
  evidence. Accept matching behavior as expected; do not reopen the product decision without a
  concrete contradiction of that intent (for example the googleplay `StorePlatformImpl` comment
  about routing to RuStore when RuStore is installed, or `LegacyStateMigration` comments).
- Keep one finding about one production defect. Do not bundle exception handling, naming and an
  unrelated Detekt/lint rule into one task.

## Automated gates and configuration

Run `./gradlew check` and verify:
- Detekt runs with `buildUponDefaultConfig = true`, `config/detekt/detekt.yml`, `failOnSeverity =
  Warning` (warnings are errors) and the ktlint wrapper plugin; current rules are accepted as-is.
  There is no `detekt-rules-custom` module in this project.
- Android lint runs for both flavors (`lintGoogleplayDebug`, `lintRustoreDebug`) with
  `warningsAsErrors = true`, `checkDependencies = true`; version-newer checks are disabled in the
  current configuration.
- There are currently no unit-test sources in this repository; do not map changed files to expected
  tests, report missing coverage, request new test infrastructure or extract production functions
  just to test UI wiring. Regression tests belong only to the separate fix flow for a confirmed
  defect, and only where a suitable test setup exists.
- IDE-only layout previews/tools attributes and preview-only resources are excluded from release
  findings and from the release Last Arch ledger. Android widget `previewImage` metadata remains a
  production resource.
- Localization parity: `src/main/res/values`, `values-ru`, and `values-it` must have matching
  keys/placeholders/plurals. `src/main/res/values-sw600dp/dimens.xml` is a qualifier resource, not a
  separate language. There is no automated localization test in the repo; verify parity by script
  or careful comparison, and include semantics/grammar/units for EN/RU/IT.
- No foreign/unrelated changes; no secrets (`secrets.properties`, `local.properties`, `.env*`,
  `signing.jks`) read or committed; no debug logs/dead code left that expose user content.

## Last Arch

Run `.agents/skills/lastarch-review/SKILL.md` as the separate strict diff review. Keep its entity
ledger and simplification findings there; this reference covers the broader architecture review.

## Review lenses

### Android UI architecture (XML Views/AppCompat)
- Activity/Fragment/View structure: `MainActivity` owns root containers (`heroTopBarContainer`,
  `navContainer`, `navigationContainer`, `dialogContainer`, `messageContainer`,
  `creatorContainer`); screens extend `UIFragment`/`Dialog`/`MakerDialog`; `FragmentStackMaster`
  manages back stack. Check state ownership, listener cleanup in `remove()`, and whether a new
  wrapper/layer is justified.
- State and effects: global `Core`/`MainActivity` singletons, `Observer` listeners and LiveData
  `observeForever` must be added/removed symmetrically; `postInit`/`attachRef`/`ready()` ordering;
  avoid duplicate side effects after configuration changes or `MainActivity.ui!!.restart()`.
- Insets/theme: `MainActivity` applies edge-to-edge system bar/cutout insets; dialogs apply side
  insets; themes switch via `ThemeMaster` among six styles; colors/styles/dimens should come from
  resources/theme attrs. Check changed UI in all themes/locales as relevant.
- Adaptive layout: `values-sw600dp/dimens.xml` (dialog margin), weights, `ScrollView`, no hardcoded
  device checks. Check portrait/landscape/tablet/fold and font sizes.

### Navigation and state restoration
- `MainNavigationFragment` (bottom tabs Tasks/Skills/Hero), section navs (`TasksNav`, `SkillsNav`,
  `HeroNav`), `FragmentStackMaster` and `OnBackPressedDispatcher`. Check back behavior for dialogs
  and nested tabs, widget action `unlock_task_list_widget` routing into Inventory/ProductDialog,
  and state restoration after process death/rotation.
- Screen state after returning from dialogs/editing/settings: scroll position, selection, focus,
  top bar, draft preservation; no lost edits without confirmation.
- Dialogs: open/close animation and click guards (`isClickable = false`), back behavior, insets,
  no orphaned dialogs after `restart()`.

### Data and persistence
- Room DB `epic_db`, version 9, migrations `MIGRATION_3_4`..`MIGRATION_8_9` plus
  `LegacyStateMigration`. New schema version needs a migration and upgrade verification from the
  previous release (see runtime guide).
- Repositories/DAOs: direct DAO use per `AGENTS.md`; transactions for multi-step writes (task
  complete/delete, challenge checks, import clearing/reinserting tables, product unlocks);
  ordering via `ModelOrderManager` shared prefs; ids via `StatusLogic`/`statusRepository`;
  nullable/timezone/clock conversions (`TimeMaster`, `RecurrenceFrequency`, epoch days).
- Backup/export/import (`AppStateLogic`, `AppStateImportNormalizer`, `DataImportLogic`,
  `DataExportLogic`): format version 4, legacy <2 normalization, required singleton keys, malformed
  JSON handling, `formatVersion > 4` rejection, backups in `import_backups` max 3, rollback on
  failure/`restoreSystemState`, FileProvider URI grants, external-files export path.
- Economy/products (`ProductsLogic`, `ProductsStorage`, `FeaturesStorage`, `CostumesStorage`,
  `ThemeStorage`, `WeaponStorage`, `LocationsStorage`, `ProductModel`): coin/crystal deduction,
  `countParts`/`needCountParts` unlock invariants, feature gating, duplicate unlock protection,
  rewarded ad reward paths.
- Widgets (`TaskListWidget`, `TaskListWidgetLogic`): locked/unlocked state, task list updates after
  DB/product/settings changes, PendingIntent flags, receiver extras validation.
- Notifications (`NotificationsLogic`, `NotificationSender`, `RestartLogic`,
  `ReminderPermissions`): alarm scheduling/cancel, boot restore, permission prompts, channel/group
  behavior, task delete cleanup.

### Async, concurrency, lifecycle
- `App.runOnBackgroundThread`/`runOnMainThread` executor and handler; callbacks touching UI must be
  posted to main; cancellation not applicable to raw executor tasks — check no work touches
  destroyed Activity/View after `remove()`/`restart()`.
- Main-thread work: Room is built with `allowMainThreadQueries()` and many logics query DAOs
  synchronously; check new code for blocking I/O/JSON/date loops on main, especially startup,
  receiver callbacks, list binding and import/export.
- Error handling explicit; preserve broad fallback catches at file/import/ads/platform boundaries;
  validation at boundaries (challenge days/tasks, recurrence, backup format, input length where
  existing rules exist).
- Global state: `Core.instance`, `MainActivity.activity/ui/core` static refs, `App` singletons,
  `RemoteConfigStore`, `ThemeMaster` static try-on state, `CreatorLearnDialog` static tutorial
  state. Check initialization order (`Core.initLogic/postInitLogic/attachRef`) and behavior after
  `Core.destroy()`/`MainActivity.ui.restart()`.

### Platform and build boundaries
- Single Android module, flavors `googleplay`/`rustore` implement `StorePlatform` (`StorePlatformImpl`
  in `src/googleplay` and `src/rustore`) with Play/RuStore app-update and review SDKs. No iOS code.
- Gradle version catalog `gradle/libs.versions.toml` is the dependency source; no ad-hoc versions
  or DI/Compose/framework additions without approval.
- Keep manifest permissions/exported components intentional (`MainActivity`, `TaskListWidget`,
  `NotificationSender`, `RestartReceiver`, `FileProvider`), and respect documented store-link
  redirect behavior.

### Verification expectations
- Attach `file:line` to every internal finding and name the concrete failure mode.
- Distinguish "confirmed by runtime" from "static risk"; runtime track must confirm observable
  issues. Do not report missing tests or IDE preview variants as verification findings.
