# Emulator runtime verification

Runtime execution guide for the `android-emulator-qa` skill. Use it for standalone requests to run
or reproduce Epic to-do list scenarios on an Android emulator/device, and as the runtime track
invoked by `release-audit`. All commands are for the local Android SDK/AVDs verified on macOS
(`ANDROID_HOME` default `$HOME/Library/Android/sdk`); `device.sh` resolves paths itself. Read
`SKILL.md` first and read `AGENTS.md` before acting.

Scenario source:
- Standalone: derive only the scenarios explicitly requested by the user. Do not expand into a
  full release audit or unrelated flows.
- Invoked by `release-audit`: consume the supplied scope/scenario plan (changed flows, requested
  edge cases, `AUDIT_OUT` directory) and execute that plan without inventing extra scope.

## Device helper

`.agents/skills/android-emulator-qa/scripts/device.sh` uses `AUDIT_OUT` (default
`build/android-emulator-qa/current`; release-audit overrides it with
`AUDIT_OUT=build/release-audit/<run-id>`) and the app constants
(`PKG=kolmachikhin.alexander.epicto_dolist`,
`ACTIVITY=kolmachikhin.alexander.epictodolist.ui.MainActivity`). The application id contains an
underscore (`epicto_dolist`) while the Kotlin namespace/activity package uses `epictodolist`;
pass the activity explicitly when running `am start`. Artifacts stay under `$AUDIT_OUT` in the
standard layout `screens/`, `ui/`, `logs/`, `reports/`, `flows/` (plus `db/` and `maestro/` when
used).

Bash tool calls run in fresh shells, so `export AUDIT_OUT=...` does not persist between calls.
Prefix every command with the explicit environment (or run a whole scenario group in one shell
command after exporting):

```bash
# Fresh-shell form: works from any new Bash call with no retained exports.
AUDIT_OUT="$PWD/build/android-emulator-qa/current" \
  .agents/skills/android-emulator-qa/scripts/device.sh doctor

# One-shell group: after these two lines, every command in the same shell inherits both.
export AUDIT_OUT="$PWD/build/android-emulator-qa/current"
DEV=.agents/skills/android-emulator-qa/scripts/device.sh
"$DEV" doctor                       # SDK/adb/emulator/maestro/AVDs with API levels/APK paths
"$DEV" boot Pixel_7_Concept         # headless emulator; reuses a connected device
"$DEV" install googleplay           # newest debug APK (or pass an apk path)
"$DEV" reset                        # force-stop + pm clear app data
"$DEV" launch                       # am start -W, prints cold/warm launch time
"$DEV" screenshot home-empty        # $AUDIT_OUT/screens/home-empty.png
"$DEV" ui home-empty                # uiautomator XML + touch-target/label audit
"$DEV" font 1.5 | locale ru | rotate landscape | nav gesture | ime
"$DEV" network offline | online     # airplane mode for offline/degraded-network checks
"$DEV" resize 720x1280 | reset      # display-size override for narrow/window-resize checks
"$DEV" logs-clear                   # clear all logcat buffers before a scenario group
"$DEV" logs <name>                  # app logcat, crash buffer, ANR, meminfo
"$DEV" mem before                   # dumpsys meminfo + TOTAL PSS/RSS summary
"$DEV" startup <name>               # cold start measurement
"$DEV" gfx-reset ; "$DEV" gfx <name># frame jank stats around a scroll/animation flow
"$DEV" status                       # foreground, font, locale, network, rotation, IME, display
"$DEV" stop                         # kill emulator
```

Any later command or block that reads `$AUDIT_OUT` (screenshots, `mkdir`, Maestro copy/check/run,
DB snapshot, `status | tee`) needs the same explicit `AUDIT_OUT=...` in a fresh shell or must run
in the same exported shell group.

`boot` waits for `sys.boot_completed` plus practical readiness: package manager responds
(`pm path android`), activity manager responds (`am get-current-user`), a focused window exists,
and `uiautomator dump` succeeds. It uses the existing `WAIT_BOOT_SECONDS` budget and fails
explicitly with the last readiness stage; this avoids immediate install/uiautomator errors while
the system is still starting. `boot` then disables window/transition/animator scales for
deterministic flows. For motion/animation review or realistic frame stats restore scales manually
(`adb shell settings put global window_animation_scale 1`, `transition_animation_scale 1`,
`animator_duration_scale 1`) and use release build/physical device where possible; otherwise note
the limitation.

`screenshot` captures the active built-in display: when `screencap -d` is supported it resolves a
physical display id from `dumpsys SurfaceFlinger --display-id` (needed on foldables, where plain
screencap can emit text warnings instead of a PNG). It writes to a temp file, validates the PNG
signature and nontrivial size, and replaces the final PNG only after validation. An explicit
numeric display id is accepted as the second argument
(`"$DEV" screenshot fold-home 4619827259835644672`); inspect ids with `adb shell screencap -h`
and `adb shell dumpsys SurfaceFlinger --display-id`.

Always restore device state at the end in this order, save the status after resets, then stop:

```bash
"$DEV" font 1.0
"$DEV" locale reset
"$DEV" rotate reset
"$DEV" network online
"$DEV" resize reset
"$DEV" status | tee "$AUDIT_OUT/reports/status-after-reset.txt"
"$DEV" stop
```

`status` includes font scale, app locale, network (`airplane-mode`), rotation, IME and
display size/density; the saved `status-after-reset.txt` is cleanup evidence that online/locale/
rotation/font/size were restored before shutdown.

`doctor` prints each AVD's API level. Project `minSdk=31`, local AVDs are API 36/37: for release
coverage (or any API 31 request) test once on an API 31 device/AVD if available, otherwise mark API
31 as UNVERIFIED and recommend it as a release check (do not silently treat API 37 testing as
minSdk coverage).

## Maestro flows

Maestro 2.x is installed (`maestro --version`) and works on all three AVDs. Put temporary flows in
`$AUDIT_OUT/flows/` (never commit). Validate syntax before running:

```bash
maestro check-syntax "$AUDIT_OUT/flows"/*.yaml
maestro --udid <serial> test --test-output-dir "$AUDIT_OUT/maestro" "$AUDIT_OUT/flows/01-flow.yaml"
```

Minimal flow:

```yaml
appId: kolmachikhin.alexander.epicto_dolist
---
- launchApp                  # add clearState: true to wipe data for a fresh scenario
- assertVisible: "Got it"    # first-run tutorial dialogs are dismissible with Got it
- tapOn: "Got it"
- takeScreenshot: 01-current-tasks-empty
```

## Reusable first-run + create-task template

`.agents/skills/android-emulator-qa/assets/flows/create-task.yaml` is a self-contained template for
the known English first-run and current-task UI on Pixel 7 (1080x2400). On a clean launch the app
shows the hero-creation tutorial, the hero form (`Creating a hero`, `Enter your hero's name`,
`Continue`), the after-hero tutorial and the current-tasks tutorial; the template dismisses every
tutorial with `Got it`, creates a hero, opens the current-task editor via the `Add task`
control, fills `To-do` with `Read a book`, saves with `Done` and screenshots the saved card.
Copy it into the run's `flows` directory; never run the asset in place or commit the copy:

```bash
mkdir -p "$AUDIT_OUT/flows"
cp .agents/skills/android-emulator-qa/assets/flows/create-task.yaml \
  "$AUDIT_OUT/flows/01-create-task.yaml"
maestro check-syntax "$AUDIT_OUT/flows"/*.yaml
maestro --udid <serial> test --test-output-dir "$AUDIT_OUT/maestro" \
  "$AUDIT_OUT/flows/01-create-task.yaml"
```

Known initial state required by the template: `googleplay` debug build installed, Pixel 7 at
1080x2400, English app locale (`"$DEV" locale en`, or `reset` with an English system locale), and
clean app data (`launchApp` uses `clearState: true`). If any tutorial order changes or a tutorial
was already seen in a re-used profile, derive fresh selectors/points from that run's UI tree. On any
other window size, derive points from that run's UI tree before using coordinates.

- **Syntax check:** run `maestro check-syntax "$AUDIT_OUT/flows"/*.yaml` after copying/editing;
  it takes flow file paths and does not boot or connect to a device.
- **Assert before action:** use `assertVisible` for the target text/control or a unique screen state
  before every `tapOn` (and after save) so an unexpected screen/selector fails at the precondition
  instead of tapping blind coordinates. For icon-only controls, use the UI-tree-derived point for
  the known window size and re-derive it when that size changes.
- **Harness/selector failures vs app FAIL:** if Maestro fails because the device is not ready or
  unlocked, the locale/initial state is wrong, the selector is missing/ambiguous, or a precondition
  was not met, treat it as a harness/precondition failure: capture a screenshot/hierarchy, repair
  the precondition once (`reset`, locale, navigation, or a verified selector update for an
  intentional UI change), and rerun. If preconditions are met and the app's expected behavior or
  assertion fails, that is an app `FAIL`; capture evidence and follow the failure/flake protocol
  below. Do not silently retry app scenarios until green.

Notes:
- Many layouts set meaningful `android:contentDescription` strings and visible text; Maestro can
  select by visible text or content description. Prefer text; use relative point only for icon-only
  controls and verify with a screenshot/hierarchy afterwards. For raw `adb shell input tap`, derive
  coordinates from the UI tree (`ui` dump / `maestro hierarchy`), not from a screenshot; avoid edge
  swipes starting ~150-200px from the screen edge (accidental gesture back).
- If a target is missing, check whether the screen is scrollable and swipe/re-dump once before
  concluding it is absent.
- Useful commands: `launchApp`, `stopApp`, `clearState` (wipes data), `tapOn`, `longPressOn`,
  `inputText`, `eraseText`, `hideKeyboard`, `pressKey: Enter/Back`, `back`, `swipe` (direction +
  duration), `scrollUntilVisible`, `assertVisible`, `assertNotVisible`, `extendedWaitUntil`,
  `takeScreenshot`, `runFlow`. Run `maestro hierarchy` for raw accessibility tree when a selector
  is unclear.
- Screenshots from Maestro land under the test output dir; copy/rename the ones you cite into
  `$AUDIT_OUT/screens/` or use `"$DEV" screenshot` after the flow. Only cite artifacts created in
  this run; clear logs (`logs-clear`) before each scenario group so log/crash evidence belongs to it.
- Do not include real personal data; use synthetic task/skill/hero names. Never confirm a real
  purchase, ad billing or upload to a store from a test flow.

## Edge-case matrix (risk-based per changed flow)

The matrix is risk-based per changed flow, not a full Cartesian product of every toggle × device
× locale × orientation × lifecycle state. Start from what the diff can break, choose the relevant
high-risk checks, and record coverage explicitly:

- For UI changes, the project baseline still applies: cover changed screens/controls at font scale
  `1.0/1.3/1.5/2.0` (see the font-scale note below about how the app applies its own saved scale),
  different window sizes/adaptive layouts (phone, landscape, narrow `resize 720x1280`, tablet/fold
  when relevant), fold posture where simulatable, keyboard/IME for text inputs, gesture and
  3-button navigation/cutout, EN/RU/IT for changed strings, and scroll/focus/selection/top-bar
  retention. Apply these to the changed screens rather than repeating every unrelated scenario
  across all devices.
- Combine dimensions only where the interaction is realistic or high-risk (for example, a changed
  dialog at maximum app font scale in RU/landscape, or a form with the keyboard open on a
  fold/tablet); check independent dimensions separately instead of multiplying every cell.
- Match checks to the change: DB/persistence changes need fresh/boundary/reset checks, network
  changes need offline/online/error paths (rewarded ads, remote config, store update/review),
  lifecycle-sensitive state needs rotation/process death/background-foreground, and date/stage logic
  needs boundary dates/timezones.
- For a related edge-matrix item or platform check that you intentionally exclude from a flow,
  record `N/A` with the reason (e.g. `N/A — the changed confirmation dialog has no text input`).
  Unrelated items need no coverage rows. If an item applies but cannot be verified (no API 31
  device, physical fold hinge, real store account, live ad fill, etc.), record `UNVERIFIED` with the
  exact reason and manual step. Never silently omit a relevant high-risk case and never mark an
  unexecuted check PASS.
- Do not drop high-risk cases when relevant: crash/ANR, data loss/persistence, IME covering the
  primary action, clipping/overlap at large font/landscape/tablet/fold, state loss on
  rotation/process death, offline/error/cancel paths, and release/store-specific behavior.

## Platform toggles and checks (verified commands)

- Font scale: the app stores its own font scale in shared preferences (`FontMaster`, slider values
  `1.0/1.1/1.2/1.3`) and `MainActivity.attachBaseContext` applies that value to the configuration.
  Device `settings put system font_scale` (`"$DEV" font 1.5`) is therefore overridden by the app's
  saved value (default `1.0`); verify the in-app Settings → Font size slider at `1.0`, `1.1`, `1.2`,
  `1.3` and report the system-scale limitation honestly. To exercise `1.5`/`2.0` (project AGENTS
  baseline) as an edge case, set the app preference with `run-as` on a debug build
  (`run-as <pkg> ... shared_prefs/font_scale.xml`, value must be a float) or note the check as
  UNVERIFIED; never claim 2.0 coverage from a system toggle alone. Screen transitions/rotations
  should preserve state because `MainActivity` declares `configChanges`.
- App locale: `"$DEV" locale ru` / `"$DEV" locale en` / `"$DEV" locale it` / `"$DEV" locale reset`
  (uses `cmd locale set-app-locales`); screenshot changed strings in all three supported locales
  (`locales_config` declares en/ru/it). System locale change while app is open is an additional
  check (`settings put system system_locales` if supported).
- Rotation: `"$DEV" rotate landscape` / `portrait` / `reset` (locks via `wm user-rotation`).
  Check scroll position, focus, selection, top bar, dialogs, no clipped controls. `MainActivity`
  handles `orientation|screenSize|screenLayout|smallestScreenSize|...` itself and updates insets on
  `onConfigurationChanged`, so verify in-place layout updates rather than activity recreation.
- Navigation mode: `"$DEV" nav gesture` / `threebutton` (toggles SystemUI navbar overlays). Test
  edge-to-edge insets, bottom padding, gesture back and 3-button bar overlap; verify back button and
  system back close dialogs / pop `fragmentStackMaster` in the expected order. Predictive-back
  animation is not required.
- Network/offline: `"$DEV" network offline` (airplane mode) before cold start, during a flow and
  for remote-config refresh; verify startup does not block/crash, rewarded video shows the
  offline/no-internet path instead of hanging, update offer stays hidden or handles failure, and
  restore/retry works after `"$DEV" network online`. Restore online even if the scenario fails.
- Window resize / narrow layout: `"$DEV" resize 720x1280` simulates a smaller window/narrow width
  (check reflow, state preservation, scroll/top bar, keyboard); restore with `"$DEV" resize reset`.
  Split-screen/freeform: drag app into split-screen manually if the AVD supports it; verify layout,
  insets, state restore; mark UNVERIFIED if not automatable. Fold hinge posture via
  `adb shell wm folded-area ...`/AVD fold UI or mark manual. Tablet layout uses
  `values-sw600dp/dimens.xml` (`dialog_margin` changes from 25dp to 160dp); verify dialogs on
  Pixel_Tablet.
- Date/time/timezone edges: change device date/time and timezone (Settings or emulator UI;
  emulator may allow `adb shell date` only on debug images) around midnight/month/leap-year/year
  boundary and while app is open; check recurring task occurrences, challenge day rollover
  (`currentDayStartEpochDay`), completed-task grouping, progress graph dates, notification
  scheduling (`SCHEDULE_EXACT_ALARM`), and "next creation" labels. Restore automatic time/zone
  after.
- Cancellation/denial paths: cancel SAF file picker for import; deny/decline notification
  permission; deny exact-alarm/battery settings entry; cancel rewarded-video consent dialog; close
  update offer; operate without network; verify no crash, no stuck loading, no data change on
  cancel.
- IME status: `"$DEV" ime` prints `mInputShown`; to test keyboard: tap text field in Maestro,
  `takeScreenshot` while keyboard is visible (use `inputText` to open it, do not call
  `hideKeyboard` before screenshot), verify field + primary action are visible, press back once →
  keyboard hides/behaves as designed, `hideKeyboard`, screenshot, check layout restored
  (`windowSoftInputMode=stateHidden|adjustNothing` plus insets/scroll handling). Pay attention to
  dialogs whose content is inside a `ScrollView`.
- Process death / activity recreation:
  - "Don't keep activities": `adb shell settings put global always_finish_activities 1`, run
    navigation + background/foreground, verify screen/state restores (or intentional restart
    behavior); reset to `0`.
  - Kill background process: open nested screen, press Home (`input keyevent KEYCODE_HOME`),
    `adb shell am kill <pkg>`, relaunch or open from recents, verify restoration of navigation/
    state (the app reloads from Room/prefs; there is no saved-state fragment restoration outside
    the task stack) and no crash.
  - Rotate/font change with form/dialog open; check draft preserved or note the project's
    intentional behavior.
- Widget action / deep link: the app has no external deep links or extras. It handles the widget
  action `unlock_task_list_widget` (`TaskListWidget.UNLOCK`) on cold start: cold
  `am force-stop <pkg>` then `am start -W -n <pkg>/<activity> -a unlock_task_list_widget`; warm
  launch with the same action while running (MainActivity is not `singleTop`, so observe actual
  behavior). Expected: opens Hero → Inventory and the widget feature `ProductDialog`; missing or
  unrelated actions open the normal app. Test malformed/hostile extras and repeated delivery for
  crash-freedom.
- Widgets: `TaskListWidget` has no config activity and is a receiver (`APPWIDGET_UPDATE`) showing
  either the locked state (`widget_not_unlocked`, unlock button with action `unlock_task_list_widget`)
  or current tasks / `There are no tasks.`. Unlock the `Widget - list of tasks` feature in Inventory
  (250 coins + 5 crystals per part, 3 parts) to reach the unlocked state. Exercise receiver update
  via `adb shell am broadcast -a android.appwidget.action.APPWIDGET_UPDATE ...`/widget host where
  feasible; actual launcher placement/resize/update and MIUI pinning require launcher UI — do if
  feasible via Maestro/launcher, otherwise mark UNVERIFIED with manual steps. Try broadcasting the
  exported receiver with missing/bogus widget ids and extras and confirm no crash/data grant.
- Data upgrade/migration: Room DB `epic_db` is version 9 with migrations 3→4 through 8→9 and
  `LegacyStateMigration` for pre-v5 legacy state. If a previous released APK (same signing key as
  the build you install) is available, install old APK → seed data → install current over it
  (`adb install -r` current) → launch, verify tasks/skills/hero/products/settings preserved and no
  crash. If no previous APK/keys are available locally, mark UNVERIFIED and note it as a
  release-blocking manual check when DB schema or migrations changed.
- Import/export: create export via Settings → Export Data (JSON in app external files dir +
  system share chooser), use system picker/`adb pull` to obtain it; test import of valid, malformed,
  truncated, legacy `formatVersion` < 2, and unsupported newer-format backups via Settings → Import
  Data (`application/json` SAF picker) and Restore last backup. Verify validation, error messages,
  automatic backup rotation (max 3 files), no partial corruption, and that failed import preserves
  or restores state as implemented. If SAF picker blocks automation, mark UNVERIFIED with exact
  manual steps.
- Store-specific: `googleplay` debug has Play update/review SDKs; `rustore` debug has RuStore
  update/review SDKs. The app has no paid purchase/subscription flow (`BillingLogic` is disabled;
  Support Creator is hidden), so do not invent one. Products are unlocked with in-game coins and
  crystals; rewarded video ads use Yandex Mobile Ads (debug uses the demo ad unit). Test both
  flavors compile/launch (install each when switching). Only actual store SDK prompts/review
  dialogs and real rewarded-ad fill require store/network accounts; mark those manual/UNVERIFIED
  when not available.

## Test data recipes and exact boundaries

Use synthetic data only and reset (`"$DEV" reset`) between independent scenario groups. Exact
project rules from code:
- First launch requires creating a hero (`HeroMakerDialog`); hero name is trimmed, no explicit max
  length. The synthetic name `creator` (case-insensitive) intentionally grants 90000 coins and
  9000 crystals for testing inventory unlocks; otherwise a new hero starts with 100 coins and 20
  crystals.
- Task content has no explicit length limit; difficulty maps to rewards (easy 10 coins/5 progress/2
  attribute points, middle 25/15/3, hard 60/30/4, legendary 100/50/5).
- Skill creation allows any title; tasks optionally reference a skill (`None` = skill id -1).
- Challenge validation: `needDays > 0` and at least one task; otherwise
  `challenge_validation_error` ("Enter a number of days greater than zero and add at least one
  task."). Active challenges lock day count/task structure; fail/restart behavior must be preserved.
- Repeatable task validation: recurrence is required (`recurrence_required` = "Select recurrence");
  recurrence supports day/week/month/year intervals with start date and optional
  `notCreateIfExists`.
- Notifications feature is locked until unlocked in Inventory; notifications are scheduled via
  AlarmManager (exact when allowed, otherwise inexact) and require `POST_NOTIFICATIONS` for display.
- Features locked by default: Notifications, Repeatable tasks, Widget - list of tasks, Attribute
  graph, Challenges (unlocked with coins/crystals in Inventory → Features, multiple parts each).
- Export/import format version is 4 (`AppStateLogic`); newer format is rejected with
  `import_error_unsupported_version`; legacy formatVersion < 2 is normalized;
  `import_backups/` keeps the last 3 JSON backups.
- DB is `epic_db` version 9, migrations 3→4..8→9.

### Debug DB snapshot (main DB + WAL/SHM)

SQLite can keep committed rows in `-wal` and `-shm`; copying only `epic_db` can miss recent data
or fail to open. Stop the app process (not `reset`, which clears data), then copy all three files
together under their original names so the local copy stays consistent. Re-copy all three for every
snapshot and remove stale local `-wal`/`-shm` when the source does not have them:

```bash
PKG=kolmachikhin.alexander.epicto_dolist
SERIAL="$(adb devices | awk 'NR > 1 && $2 == "device" {print $1; exit}')"
mkdir -p "$AUDIT_OUT/db"
adb -s "$SERIAL" shell am force-stop "$PKG"
for f in epic_db epic_db-wal epic_db-shm; do
  if adb -s "$SERIAL" shell "run-as $PKG test -f databases/$f" >/dev/null 2>&1; then
    adb -s "$SERIAL" exec-out run-as "$PKG" cat "databases/$f" > "$AUDIT_OUT/db/$f"
  else
    rm -f "$AUDIT_OUT/db/$f"
  fi
done
test -s "$AUDIT_OUT/db/epic_db"
sqlite3 "$AUDIT_OUT/db/epic_db" '.tables'
```

`run-as` works on the debug build. Keep the `-wal`/`-shm` files next to
`$AUDIT_OUT/db/epic_db`; SQLite reads them automatically when querying that path.

Recipes (create via Maestro flow or UI so DB stays consistent):
1. **Fresh/first run**: `reset` → first-run tutorials and hero creation; empty current tasks →
   `There are no current tasks.`.
2. **Test currency / inventory**: create hero named `creator` to obtain 90000 coins / 9000
   crystals, then unlock a feature (e.g. Repeatable tasks, Challenges, Notifications, Widget,
   Attribute graph) in Hero → Inventory → Features; verify insufficient funds path on a normal hero
   and unlock-part progress (`part_unlocked` vs `unlocked`).
3. **Tasks**: create several tasks with different difficulties/skills; open details; edit; complete
   via swipe → green button; delete via swipe → red button with confirmation; verify rewards, hero
   coins/progress, skill progress, achievements; check long text wrapping in list/dialogs at large
   font and narrow widths.
4. **Skills**: create/edit/delete skills, reorder drag top↔bottom, open skill details, complete a
   task for a skill and verify level/progress; empty skill list message.
5. **Repeatable tasks (feature locked by default)**: unlock, create with each recurrence type
   (day/week/month/year, every N, start-day handling, `notCreateIfExists`), set autocreate time,
   verify next-date label and generated current task; missing recurrence validation error.
6. **Challenges (feature locked by default)**: unlock, create with days/tasks, validation with zero
   days or no tasks, active challenge structure locked, complete tasks/day rollover, fail/restart
   confirmation; verify challenge tasks appear in current tasks and notifications.
7. **Notifications (feature locked by default)**: unlock, add notification time/date in task
   maker, verify permission request flow and reminder banner (exact alarms/battery optimization),
   cancel/edit task cleanup, notification display when permission granted.
8. **Import/export**: export fresh data, corrupt/truncate JSON in a copy, edit `formatVersion`
   (newer, legacy <2), remove required singleton keys, import malformed files and restore last
   backup; verify errors and no partial DB damage.
9. **Settings**: font-size slider values, prompt-nav and new-task notification checkboxes,
   analytics/personalized-ads consent toggles, forget/miss tutorial, reminder permissions dialog,
   privacy policy link, remove hero (double confirmation clears DB and restarts).
10. **Rewarded ads / offline**: open watch-video consent dialog for crystals/coins, cancel it,
    confirm behavior when consent enabled; with `network offline` verify `No internet connection`
    message instead of hang. Do not attempt to verify real ad fill headlessly.

## Widget and app-side feature checks

- `TaskListWidget` unlocked/locked states and the `unlock_task_list_widget` action are app-side
  runtime checks; actual launcher placement is manual.
- Rewarded-video consent / no-network / insufficient currency behavior is app-side and testable.
  Real Yandex ad serving requires network/SDK fill and an account/store environment; keep it
  UNVERIFIED when it cannot be observed, and label debug demo ad runs honestly.
- Play/RuStore app update and review prompts are flavor SDK surfaces; verify the app does not crash
  when unavailable, and mark real store prompt/update flows UNVERIFIED without store accounts.

Helper tests: `python3 -m unittest discover -s .agents/skills/android-emulator-qa/tests -v`.

## Failure, flake, freshness and time-box protocol

- Clear logcat before a scenario group (`logs-clear`). Evidence is only this run's files.
- On failure capture screenshot + `ui` + `logs` immediately, mark FAIL, reset state, then rerun
  once from clean state to classify deterministic bug vs flake. If the rerun passes, record
  `FLAKY` with both evidence sets; never silently retry until green.
- A broken selector, missing navigation precondition or unavailable tooling is a harness failure:
  fix the flow/setup once and do not label it an app defect without app evidence.
- Keep an exploratory pass time-boxed (e.g. 15–30 min) on the highest-risk changed flow with a
  written charter (target, heuristics, notes as you go, convert findings to scenarios/tests).
- Any crash/ANR during a flow is a Blocker; do not continue on corrupted state — capture evidence,
  restart/reset, continue remaining scenarios.

## Multi-device sequencing

When a flow needs a specific device (tablet/fold), stop the current emulator or boot sequentially:
`"$DEV" stop; "$DEV" boot Pixel_Tablet; "$DEV" install googleplay; ...`. Do not run two AVDs
concurrently unless you explicitly pass `--udid` and use your own emulator serial/port as required by
`AGENTS.md`.

## Per-case output contract

Produce one record per requested scenario, whether executed or not. This is the standalone final
summary format and the handoff back to `release-audit`. Do not create a new results schema or
results file; keep these fields in the final message (standalone) or return them to the caller
(release-audit).

Each case record contains:
- `id` — stable case id, unchanged across reruns (FLAKY keeps the same id).
- `title` — short human-readable scenario name tied to the requested behavior.
- `steps` — what was actually done, including device setup and synthetic data used.
- `expected` — expected behavior.
- `actual` — what happened, including what was visible on inspected screenshots.
- `device_state` — human words, not paths (e.g. "Телефон Pixel 7 · Android 17 · русский · шрифт
  200% · альбомная").
- `result` — `PASS`, `FAIL`, `FLAKY` or `UNVERIFIED`. `FLAKY` requires a failed attempt followed by
  a clean rerun that passed; `UNVERIFIED` requires the exact reason and manual step.
- `artifacts` — this-run paths relative to `$AUDIT_OUT` (`screens/...`, `ui/...`, `logs/...`,
  `reports/...`, `flows/...`, `db/...`, `maestro/...`) backing the record. For `FLAKY` include both
  the failed-attempt artifacts and the clean rerun artifacts.
- `commands` — exact `device.sh`/`adb`/`maestro` commands used for the case.

Evidence rules:
- Evidence must be fresh from this run only. Inspect screenshots with `ReadMediaFile` before marking
  visual behavior PASS and record what you saw in `actual`. UI-tree/label findings come from `ui`
  and `ui_tree_audit.py`; crash/ANR checks come from `logs <name>`. Never claim a visual or runtime
  check you did not perform.
- Never fake or claim unavailable manual, store/account, live-ad or API 31 checks: record
  `UNVERIFIED` with the exact reason and manual step. Never mark an unexecuted check PASS.
- Cleanup evidence: restore device state (`font 1.0`, `locale reset`, `rotate reset`, `network
  online`, `resize reset`), save `"$DEV" status | tee "$AUDIT_OUT/reports/status-after-reset.txt"`,
  then `"$DEV" stop`.
- For standalone runs, present these case records as the final summary, including the artifact
  paths and commands. Do not generate `presentation.html`, `presentation-data.json` or
  `evidence.json`.

**Release-audit integration:** when `release-audit` invokes this skill, the caller transfers each
record into `presentation-data.json` and `evidence.json` following the release-audit contract:
translate `title`/`steps`/`expected`/`actual`/`device_state` into plain-Russian presentation card
fields without raw artifact paths, `.db` or `logcat` strings; map `result` to the UI verdict; and
write the same case `id` plus this-run relative `artifacts` to `evidence.json.cases` (FLAKY uses
`artifacts` for the failed attempt and `rerun_artifacts` for the clean rerun). The caller owns those
files; this skill does not fabricate a separate results schema or file.
