# Security and privacy audit

Use for the static + dynamic security track of `release-audit`. Scope: OWASP MASVS/MASTG relevant
to a local-first gamified to-do list with no accounts/backend auth, plus Google Play / RuStore privacy
requirements. Every finding must cite `file:line` or an executed adb/aapt command output and show a
reachable security/privacy failure. Check platform/modal/lifecycle constraints before claiming a
collision or abuse path; hypothetical hardening is `optional`, not an executable defect. Preserve
broad fallback error handling per `project-rules.md`; a generic security preference is not a reason
to narrow catches or add synchronization.

Project surface:
- `src/main/AndroidManifest.xml` (single manifest; flavor SDK components merge in).
- `MainActivity` (`exported=true`, launcher, `configChanges`, `adjustNothing`; handles widget
  action `unlock_task_list_widget` on startup; no external extras/deep links).
- `TaskListWidget` receiver (`exported=true`, APPWIDGET_UPDATE; locked/unlocked RemoteViews),
  `NotificationSender` receiver (explicit PendingIntents; check exported default), `RestartReceiver`
  (`exported=false`, `RECEIVE_BOOT_COMPLETED` permission), `FileProvider`
  (`authorities=kolmachikhin.alexander.epictodolist.fileprovider`, `exported=false`,
  `grantUriPermissions=true`, `res/xml/file_provider_paths.xml` exposes `external-files-path` root).
- `res/xml/data_extraction_rules.xml`, `res/xml/locales_config.xml`, `res/xml/task_list_widget_metadata.xml`.
- Code surfaces: `MainActivity.checkIntentFromTaskListToUnlock`, `TaskListWidget`, `AppDatabase`,
  `DataImportLogic`, `DataExportLogic`, `AppStateLogic`, `AppStateImportNormalizer`, `RemoteConfigStore`,
  `StoreLogic`, `StorePlatformImpl` (googleplay/rustore), `YandexRewardedVideoMaster`, `Analytics`,
  `AdsConsent`, `NotificationsLogic`, `RestartLogic`, `ProductsLogic`, `Core`.
- Both flavors: `src/googleplay`, `src/rustore` (Kotlin `StorePlatformImpl` only).
- No paid purchase/Premium flow; `BillingLogic` is disabled/commented and Support Creator is hidden.
  Do not report missing payment validation as a defect of a flow that is not enabled.

## 1. Platform interaction (MASVS-PLATFORM)

- Enumerate exported components from the **merged** manifest of each flavor; fastest deterministic
  view is the bundled audit script (prints permissions, manifest flags, exported app vs SDK
  components, mapping):
  `python3 .agents/skills/release-audit/scripts/artifact_audit.py <apk>`
  It also works on `build/outputs/apk/<flavor>/release/*.apk`. For raw manifest use
  `build/intermediates/merged_manifests/<flavor><BuildType>/.../AndroidManifest.xml`,
  `apkanalyzer manifest print <apk>`, or `aapt2 dump xmltree <apk> AndroidManifest.xml`.
  Verify every exported component is intended and cannot be abused:
  - `MainActivity`: exported launcher; receives intents via explicit component launch (not
    singleTop). `checkIntentFromTaskListToUnlock` reads `TaskListWidget.UNLOCK` action
    (`unlock_task_list_widget`) and opens Inventory/ProductDialog; test with
    `adb shell am start -W -n <pkg>/<activity> -a unlock_task_list_widget`, flags and unexpected
    extras. No navigation to arbitrary content, no data change, no crash from malformed extras.
  - `TaskListWidget`: exported `APPWIDGET_UPDATE` receiver; verify it validates/uses widget ids
    safely, handles unknown/foreign ids and malicious extras without crash or unintended data
    change, and its `PendingIntent` uses `FLAG_IMMUTABLE`.
  - `NotificationSender`: verify explicit PendingIntent usage, flags, receiver exported status and
    that arbitrary broadcast cannot cause crash or leak notification data. Its extras carry
    `notification_id` only.
  - Check SDK-added components (Yandex Mobile Ads, AppMetrica, Play Core, RuStore) in merged
    manifest for unexpected exported providers/receivers/activities and permissions.
- `PendingIntent`: every one uses `FLAG_IMMUTABLE` unless mutability is strictly required;
  verify request codes/update flags and that extras cannot redirect to arbitrary components
  (`TaskListWidget`, `NotificationsLogic`, `RestartLogic`).
- `FileProvider`: `exported=false`, `grantUriPermissions=true`; `file_provider_paths.xml` exposes
  `external-files-path` with `path="/"`. Check export file names/paths are generated safely (no user
  path input), URI permission is temporary, exported files are acceptable in app-specific external
  storage, cache/export cleanup behavior, and import has no directory traversal/path trust.
- Implicit intents / chooser (`DataExportLogic`): only share chooser with granted URI from app's
  FileProvider; no arbitrary URI from untrusted source. `UI.goToPrivacyPolicy`/`goToGithub` handle
  no-activity exceptions.
- Manifest `windowSoftInputMode=stateHidden|adjustNothing`, `configChanges`, `supportsRtl=false`:
  check changed UI/back behavior in the UI track; they are current product/platform choices unless
  the diff changes them.

## 2. Storage and privacy (MASVS-STORAGE / PRIVACY)

- `allowBackup=false`, `fullBackupContent=false`, `dataExtractionRules` exclude all domains — verify
  on both flavors and in release. Flag any change that enables cloud backup/device transfer of task
  data.
- Data stored locally: Room DB `epic_db` (tasks, skills, challenges, notifications, achievements,
  hero, products, creator tutorial state, settings, status), shared prefs (theme, font_scale,
  `privacy_analytics` consent timestamp, `privacy_ads` consent timestamp, `reminder_permissions`,
  order managers per screen), external-files JSON exports and `filesDir/import_backups/*.json`.
  Determine what is sensitive (task content, skill names, hero name, notification times, backups)
  and whether it is logged, exported, or visible outside the app (widgets, recents preview).
- Recents preview protection: the app has no dedicated `FLAG_SECURE`/preview protection in code —
  check whether new/changed screens expose user task/hero content in recents or logs beyond the
  accepted product behavior; report only a concrete change/regression, not a generic preference.
- Export/import: `AppStateLogic` format version 4, required singleton keys (`creator`,`hero`,
  `settings`,`status`), legacy `formatVersion < 2` normalization (`AppStateImportNormalizer`),
  `formatVersion > 4` rejection, malformed/truncated/empty JSON, unknown keys, array/object type
  mismatches, nullable fields, duplicate ids, orphan references (skill/task ids, challenge tasks,
  notification ids), transactionality (clear+insert in one Room transaction + order updates),
  failure rollback (`restoreSystemState`), backup rotation (`MAX_BACKUPS=3`) and stored backup path.
  Verify failed import does not partially corrupt DB and user sees error message.
- Shared preferences/database files are app-private; no `MODE_WORLD_READABLE`/external storage
  secrets; export only to app-specific external files dir. Check `file_provider_paths` minimality.
- Logging: no user content (task text, skill/hero names, notification text), ids, purchase data,
  tokens, or full exceptions with sensitive args in logcat. Note existing `Core.say` logs arbitrary
  objects and some `Log.e` calls include exception messages; inspect changed code and release smoke
  logcat for user data/PII. `DataImportLogic` logs backup file absolute path (internal path only) —
  check changed behavior rather than reopening unrelated legacy lines.
- Secret hygiene (never print secret values): check tracked filenames and ignore rules without
  opening files:
  ```bash
  git ls-files | grep -Ei '(^|/)(secrets\.properties|local\.properties|\.env.*|.*\.(jks|keystore)|google-services\.json)$'
  git grep -IlE '(BEGIN (RSA|EC|OPENSSH) PRIVATE KEY|AIza[0-9A-Za-z_-]{35}|storePassword|keyPassword)' -- . ':!secrets.properties' ':!local.properties' ':!*.jks'
  ```
  First command must print nothing tracked; second lists files to inspect manually (use `-l`,
  do not print matched lines/values). Confirm `.gitignore` covers `secrets.properties`,
  `local.properties`, `.env*`, `*.jks`, `*.keystore`, `google-services.json`.
- Privacy disclosures: AppMetrica analytics actually collects crash/ANR diagnostics and analytics
  only after consent (`Analytics` sets data-sending disabled by default, toggled in Settings/first
  hero setup); Yandex Mobile Ads uses advertising ID/consent (`AdsConsent`, `YandexAds
  .setUserConsent`, `setAgeRestricted(true)`). Play Data Safety and RuStore declarations must match
  permissions, analytics/ads SDKs, local data, export/import. Check privacy policy link
  (`https://epicarchitect.github.io/epictodolist/privacy.html`) opens; no tracking beyond configured
  SDKs.
- No accounts/auth means account-deletion requirement does not apply; confirm app has no sign-in,
  profile server, or user identifiers beyond analytics/ads SDK ids (remote config fetches a public
  JSON config with no user data).

## 3. Permissions and manifest hygiene

- Verify every manifest permission is required by a real code path and declared in store forms:
  - `POST_NOTIFICATIONS` — requested after unlocking notification/challenge/repeatable features and
    in `CreatorLearnDialog`/`MainActivity`; check runtime behavior/permission denial.
  - `RECEIVE_BOOT_COMPLETED` — `RestartReceiver` restores alarms after boot; verify only intended
    actions and receiver not exported without permission.
  - `SCHEDULE_EXACT_ALARM` — `AlarmManagerExt` exact alarms for notifications/repeatables;
    `ReminderPermissions` guides user to settings; verify graceful inexact fallback.
  - `com.android.alarm.permission.SET_ALARM` — declared in manifest; grep code/merged manifest to
    verify whether any code path uses it; if unused, report as a privacy/manifest finding with
    evidence.
  - `INTERNET`, `ACCESS_NETWORK_STATE` — rewarded ads, AppMetrica, remote config, store update/review.
  - `VIBRATE` — notification channel vibration.
  - `com.google.android.gms.permission.AD_ID` (merged) — Yandex Mobile Ads; confirm disclosure/consent.
  - Flavor differences from `artifact_audit.py`: compare per-flavor merged manifests; googleplay
    includes Play Core update/review SDK components; rustore includes RuStore SDK services/providers
    and query intents. Verify SDK exported components list (e.g. AppMetrica
    `PreloadInfoContentProvider` exported with no permission, profileinstaller receiver with DUMP
    permission) and whether each is expected from SDKs.
- `locales_config.xml` declares en/ru/it — matches supported resources.
- `queries` packages (`ru.vk.store`, `com.android.vending`, SDK intent queries) — verify minimal and
  needed for store updates/review/ads; no broad unintended intents beyond SDK merges.
- `targetSdk`/`compileSdk` 37, `minSdk` 31: check Play target API current requirement before
  release; behavioral changes at target 37 (edge-to-edge, background, foreground services) tested.
- Network security: no cleartext traffic permitted (default false at target 37); verify all URLs
  are HTTPS (grep `http://` in source/manifest/resources). `RemoteConfigStore` uses
  `HttpURLConnection` over HTTPS to `https://epicarchitect.github.io/epictodolist/config.json` with
  10s connect/read timeouts and parses untrusted JSON with Gson; verify malformed/empty/oversized
  response does not crash or block startup (background thread), no custom trust manager, no
  sensitive logging. Yandex/AppMetrica SDKs use TLS. No hardcoded API keys/tokens in source;
  `BuildConfig.APPMETRICA_API_KEY` is an analytics SDK key loaded from `secrets.properties` and must
  not be printed. Yandex rewarded ad unit id (`R-M-20214884-1`, debug demo id) is a public SDK id.
- Build config: `debuggable=false` in release (verify `aapt2 dump badging`), no test-only exported
  components, no `android:debuggable`, no `StrictMode`/debug hooks in release, no debug leak
  libraries/Compose tooling in deps, no debug flags in shipping manifest. The `googleplay` flavor's
  RuStore-installed redirect comment is intentional product behavior; do not report it as a defect.
- Release signing: `secrets.properties`/`signing.jks` provide debug and release signing; verify
  release APK signature/`debuggable=false` without printing secret values. Keep `proguard-mapping.txt`
  apply-mapping in mind when analyzing R8.

## 4. Code quality, economy, analytics (MASVS-CODE)

- Economy/unlocks: products unlock with coins/crystals (no paid purchases). Verify client-side
  price/currency checks in `ProductsLogic.unlockPart` (insufficient funds, duplicate unlock) cannot
  be bypassed by ordinary UI paths; rewarded ad rewards only grant after the SDK callback; no intent
  or widget action can grant currency/products. Debug hero name `creator` granting 90000/9000 is a
  documented debug shortcut in `HeroMakerDialog` — note it as product/test behavior, do not treat it
  as a remote vulnerability without a reachable abuse path in the shipping context.
- Remote config: GETs public JSON (`ruStoreAppInfo.versionCode`) over HTTPS, used to decide RuStore
  update availability (`StoreLogic.isRuStoreUpdateAvailable` compares remote versionCode with
  `BuildConfig.VERSION_CODE`). Verify malformed/missing fields handled (Gson returns null/throws
  caught?), cannot crash startup or enable anything beyond opening the store update link.
- Database queries via Room DAO (no raw SQL string concatenation); exported backup validated before
  insert; duplicate handling and transactionality.
- Cryptography: no custom crypto/secrets storage needed; flag if new code stores tokens/keys in
  plain prefs or logs them.
- R8/release: minify + shrink enabled; mapping generated; inspect `proguard-rules.pro` and run the
  `r8-analyzer` skill; ensure no over-broad keeps weakening security/obfuscation unnecessarily, no
  reflection crashes in release smoke (Gson `TypeToken`/remote config/DB models).
- Dependencies: versions in `gradle/libs.versions.toml` (wired via aliases in `build.gradle.kts`);
  no ad-hoc versions/unknown/suspicious dependency added; check no new analytics/ads/permission-heavy
  SDK without review. There is no configured CVE scanner in the repo — state that explicitly
  instead of claiming one.
- Dynamic checks on emulator debug build: run changed scenarios while capturing `adb logcat`;
  grep for secrets/PII/URLs; try malicious widget/notification intents and receiver broadcasts;
  confirm crash log clean. Install release APK for a smoke and inspect logcat for sensitive logging
  and R8 issues.

## Internal evidence to gather

Keep these for your own verification and for translating findings into human presentation text
(no raw artifact paths in visible fields):
- Merged manifest excerpts / aapt badging for both flavors (permissions, exported, debuggable).
- Commands/output for permission usage search (especially `SET_ALARM`, `POST_NOTIFICATIONS`,
  `SCHEDULE_EXACT_ALARM`) and HTTP/secrets grep.
- Internal findings mapped to MASVS group (e.g. MASVS-STORAGE-1, MASVS-PLATFORM-1, MASVS-PRIVACY)
  or Play policy area, with `file:line` or artifact path; presentation findings get human
  `impact`/`fix` and only optional code `where`.
- List of checks impossible to automate (Play Console declarations, live ad network fill,
  store review/update prompts, backend/SDK internals) as UNVERIFIED with manual steps in the
  presentation.
