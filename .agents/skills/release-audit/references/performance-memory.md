# Memory leaks, performance, ANR and stability audit

Use for the memory/performance track of `release-audit`. This project uses Android Views/XML
(AppCompat), not Jetpack Compose, so Compose recomposition rules do not apply here. This file
covers release risk, leaks, startup, jank, and crash/ANR evidence for the Views/Kotlin
architecture.

## Static review

### Leak and lifetime risks
- Global/singleton state holding `Activity`/`Context`/View/lambda capturing screen state:
  `MainActivity.activity`, `MainActivity.ui`, `MainActivity.core`, `MainActivity` container statics,
  `Core.instance`, `App` singleton, `AppDatabase.instance`, `ThemeMaster` static try-on fields,
  `Core.context` fallback, repository instances and LiveData `observeForever` observers. Most must
  only hold application context/views while attached; verify.
- Fragment/dialog lifecycle: `UIFragment.remove()`/`replace()` must remove registered
  `Observer` listeners, `LifecycleEventObserver`s, `StoreLogic` update listeners, widget/DB/time
  listeners, animators and pending callbacks. Check new/changed screens for balanced
  `addListener`/`removeListener`, `addObserver`/`removeObserver`, `observeForever` (e.g.
  `CreatorFragment` registers a billing observer via `observeForever` — verify whether it leaks or
  is cleaned up in this change), `liveData.observe(activity)`, `View.post`/handler callbacks.
- Static/global caches: `RemoteConfigStore` singleton/load listeners, `App` executor service/main
  handler, `SoundMaster` MediaPlayer/Music settings, `SpeechMaster` `Timer`/`TimerTask`, animations
  and `AnimatorSet`, `YandexRewardedVideoMaster` handler retry runnables and callbacks, `Core`
  observers. Verify cleanup/cancel on remove/restart and no accumulating callbacks on repeated flow.
- Listeners and receivers: `RestartReceiver`/`NotificationSender`/`TaskListWidget` use `goAsync()`
  and must finish; `ReminderPermissions`/`PermissionHintDialog` lifecycle observer cleanup;
  `CurrentTasksFragment`/`RepeatableTasksFragment`/`ChallengesFragment` observer cleanup in
  `remove()`; `IconNavigationFragment`/`FragmentStackMaster` view references.
- Streams/resources: file streams/readers closed (`use`), `ContentResolver` streams on import,
  cursor/DB handles, `BitmapFactory`/large drawables, `VectorChildFinder` per-bind allocations,
  `IntentBuilder` FileProvider exports, `SpeechMaster` timers, MediaPlayer release.
- Activity/UI across restart/config changes: `MainActivity.ui!!.restart()` finishes/recreates;
  check no leaked old fragment/dialog observers update destroyed views and no duplicate dialogs
  after returning from background/rotation. Manifest `configChanges` avoids recreation for many
  changes, so verify in-place updates cleanly (insets/adapters/listeners).

### UI performance / jank risks (Views)
- Main-thread work: `AppDatabase` is built with `allowMainThreadQueries()`; many `Core` logics and
  widgets query Room synchronously. Check changed/new code for DB/file/JSON/sorting/date-range work
  on the main thread in UI callbacks, `bind`/`setData`, `TaskListWidget.onReceive`, `Core` startup,
  `MainActivity.initCore`, `App.onCreate` (`LegacyStateMigration.migrate` runs on main before first
  frame), import/export JSON, graph data preparation (`ProgressGraphFragment` loops days/tasks in
  `showProgressChart`), challenge day checks (`ChallengesLogic.check` uses background thread but
  verify callers), notification scheduling. Do not flag pre-existing app-wide behavior as a new
  defect unless the change touches it or there is a reachable release blocker; name exact impact.
- Startup: `App.onCreate` migration/analytics/ads consent; `MainActivity` theme/insets/Core init
  (`Core` constructs all 21 logics, repositories attach `observeForever`, RemoteConfigStore network
  in background, StoreLogic.onResume, RestartLogic background, Challenges check background, widget
  update broadcast); Yandex SDK init; Room DB open. Cold start measured with `am start -W`.
- RecyclerView/lists: `SwipeRVFragment`/`RVFragment`, adapters recreate bind listeners; check
  stable IDs/data updates (`replaceList`), `SwipeLayout.addDrag` calls on every bind (avoid
  accumulating listeners if changed), notifyDataSetChanged vs diffing for large lists, long item
  inflation, nested `ScrollView` measuring, `RecyclerView` inside `ScrollView` (`HeroMakerDialog`),
  `RemoteViews.RemoteCollectionItems` building all tasks in widget.
- Layout/draw: deep view hierarchies (lint warns), `VectorChildFinder` repeated per bind/color,
  large vector drawables, custom `PieGraph`/`ProgressGraph` drawing, animations (`Animations`,
  Hero breathing animation), theme switching restarting activity.
- Network/ads: `RemoteConfigStore` timeouts/background, Yandex rewarded preload retries; ensure no
  main-thread network, no retry storm, and startup unaffected when offline/SDK fails.
- Release build: R8/minify/shrink enabled; no custom baseline-profile module/configuration in repo
  (AGP/dependency profileinstaller output is not a custom journey baseline); debug/emulator
  performance is not representative — mention limits.

## Dynamic checks on emulator

Run these through `android-emulator-qa`, with
`DEV=.agents/skills/android-emulator-qa/scripts/device.sh` and the release audit's `AUDIT_OUT`.

The project does not include LeakCanary or a memory-profiler dependency in debug; do not claim
LeakCanary evidence. Use memory growth, crash/ANR/logcat, heap dumps when needed and code evidence:

```bash
"$DEV" logs <name>   # app logcat + crash buffer + last ANR + meminfo
```

Leak/repeat scenarios:
- clear logs first (`"$DEV" logs-clear`), then open each changed screen/dialog, close/navigate
  back 10x (task maker/dialog, settings, inventory/product dialog, challenge/repeatable maker,
  creator learn dialog, hero maker, graph/settings overlays).
- rotate portrait/landscape and toggle font scale while screens/open dialogs are shown;
  background/foreground 10x; open widget action cold/warm; open/close product/consent dialogs.
- After cycles, record `"$DEV" mem before` before the loop and `"$DEV" mem after`, compare TOTAL
  PSS/RSS; growth is suspicious only if it does not plateau after GC/settle and correlates with
  repeated flow. Save raw meminfo files. For a focused deep dive use
  `adb shell am dumpheap <pkg> /data/local/tmp/heap.hprof` on a debuggable build and pull it for
  Android Studio Memory Profiler; if Simpleperf/Perfetto are available use them for CPU/frame
  attribution — do not claim profiling data you didn't capture.

Crash/ANR:
- After every scenario group `"$DEV" logs <name>`: check crash buffer (`logcat -b crash`), app
  logcat for `FATAL EXCEPTION`, `AndroidRuntime`, `ANR in`, `am_anr` events, `dumpsys activity
  lastanr`. Any crash/ANR on a changed flow is Blocker.
- Frame jank: `"$DEV" gfx-reset`, run scroll/animation flow, `"$DEV" gfx <name>` (`dumpsys gfxinfo`
  summary: total frames, janky %, percentiles). On debug + software-GL emulator values are inflated
  and not a release benchmark; use them for relative comparison and flag real-device release
  measurement as UNVERIFIED unless run on release build/physical device.
- Startup: `"$DEV" startup` runs `am force-stop` + `am start -W` and prints TotalTime; measure
  several runs, compare baseline if available. Debug times are not release times.
- Widget/receiver: exercise `TaskListWidget` update/broadcast and add/remove widget if launcher
  automation is possible; observe ANR/crash and stale state after task/product/settings changes.
  Actual launcher pinning/resize is manual/UNVERIFIED when not automatable.

## Severity guidance

- Leak on repeated normal flow, ANR, crash, OOM, blocking main-thread I/O at startup: Blocker or
  Critical depending on reachability.
- Measurable unbounded memory growth across repeated flow: Critical.
- Views/layout/list performance risk without measurement: Major (static risk) unless it causes
  visible jank in evidence.
- Test coverage and IDE layout previews are outside this release track; do not emit findings for
  them.

## Output

List: scenarios executed, crash/ANR/meminfo/gfx/startup evidence, commands run, static findings
with `file:line`, and explicit limitations (debug vs release, emulator GPU, no LeakCanary dependency,
unmeasured native memory, launcher widget checks).
