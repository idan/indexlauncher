# Platform decisions and future design

This document separates **implemented decisions** from **planned features**. [Launcher behavior](launcher-behavior.md) describes the current baseline, [TODO](../TODO.md) tracks active tasks, and [CHANGELOG](../CHANGELOG.md) records completed work. Keep API 35+ Home functional when adding features available only on newer releases.

## Android support, visibility, and profiles

**Implemented:**

- `app/build.gradle.kts` sets `minSdk = 35` and `compileSdk = targetSdk = 37`. API 37 is not a support ceiling. The release application ID is `app.indexlauncher`; debug adds `.debug` so both builds can coexist. Preserve the release ID once published.
- CI development APKs use a persistent PKCS12 signing key from Actions secrets, workflow-run-number version codes, and published `dev-N` prereleases. Published assets are not overwritten on retries; GitHub promotion does not turn a debug APK into a production build. Local builds retain their default debug key/version unless explicitly configured. See [build distribution and signing](../README.md#download-a-ci-build).
- The Gradle wrapper selects a JDK 25 daemon through `gradle/gradle-daemon-jvm.properties`; Java source/target compatibility is 17. These are separate settings, not interchangeable build requirements.
- The manifest declares HOME/DEFAULT and LAUNCHER entry points, a non-exported settings activity, and narrow package queries for launchable activities **and widget providers** (`APPWIDGET_UPDATE`). No `QUERY_ALL_PACKAGES` permission. Backup is disabled in the manifest.
- `InstalledAppsRepository` uses `LauncherApps` for the current user and accessible **managed profiles**, excluding paused profiles and other profile types. Work icons are badged. Launch targets, favorites, search rows, and icon-cache keys distinguish profiles; current-user component IDs retain their old format for saved favorites.
- Package/profile availability and shortcut-change callbacks, plus activity resume, refresh the app and gallery catalogs. Saved favorites remain ordered and survive temporary app/profile unavailability. This is **not** private-space support.
- ICU `Any-Latin; Latin-ASCII` supplies non-Latin index keys without changing displayed names. A distinct label from the same activity's English-configured resources is an optional search alias, or an index fallback if romanization has no Latin initial. It is not guaranteed to be an English translation. Managed-profile resource loading still needs device validation.

### App shortcuts and system app info (implemented)

- Use public `LauncherApps` shortcut APIs (available since API 25, below the app's API 35 floor), not arbitrary intent enumeration. Query enabled manifest/dynamic shortcuts belonging to the selected launcher activity; retain all published matches, ordered manifest-first and then by rank. Shortcut icons and results are menu-local, off-main-thread, and never persisted.
- Shortcut querying/launching requires `hasShortcutHostPermission()`, normally granted to the default Home launcher. Do not request extra package or shortcut permissions; explain missing access while keeping App info usable. Open system details with `startAppDetailsActivity()` so duplicate personal/work installs target the correct user.
- In favorites, hold-and-release opens the popover, while hold-and-drag retains reorder/edge scrolling. All apps/search open the menu on long press. Preserve left-swipe favorite actions, vertical scrolling, rightward paging, and accessibility equivalents. The menu itself does not pin shortcuts or migrate caches. Missing apps/profiles, unavailable shortcut icons, and changed Home roles degrade to fallback artwork/messages or failure toasts.
- Device validation of role changes, actual provider shortcuts, managed profiles, gesture arbitration, and TalkBack remains in [TODO](../TODO.md).

### Home-screen shortcut pinning (implemented)

- A separate `PinShortcutActivity` handles `LauncherApps.ACTION_CONFIRM_PIN_SHORTCUT`. Its exported manifest entry requires the system's `BIND_APPWIDGET` permission; this is an entry-point restriction, not a permission requested by Index Launcher. No legacy `INSTALL_SHORTCUT` broadcast receiver or raw-intent storage is added.
- Validate the system `PinItemRequest`, shortcut request type, default-Home shortcut access, and available personal/managed profile before showing confirmation and again before accepting. Cancel/Back do not pin. `PinShortcutConfirmation` provides a prefilled editable name, disables confirmation for blank names, and an **Also add to favorites** switch that starts off for every request. Draft name/toggle values survive recreation via `rememberSaveable`. Acceptance is synchronous and one-shot; the request survives confirmation activity recreation without automatic acceptance.
- Android retains shortcut metadata, launch intents, and icons. `PinnedShortcutsRepository` queries this launcher's `FLAG_MATCH_PINNED` items, hides disabled/unavailable pins, and merges them into the same romanized alphabetical/search catalog. `ShortcutNamesRepository` saves only edited display-name overrides in `shortcut_names` SharedPreferences, keyed by the same stable package/profile/shortcut IDs. Overrides drive labels, romanized indexing, sorting, and search without altering Android's launch targets or favorite identity; unedited names remain provider-owned. Pins from another launcher are not imported. Ordinary WebAPKs remain normal launcher activities.
- `AppEntry.shortcutId` distinguishes pinned items from activities. IDs include package/profile and a URL-safe Base64-encoded shortcut ID, preserving native app favorite IDs and preventing arbitrary shortcut IDs from corrupting newline-separated preferences. Label/activity changes do not alter shortcut identity.
- Acceptance adds the shortcut to all apps/search and returns to Home. Only when **Also add to favorites** is on does it idempotently append to the latest saved favorites order; leaving the switch off does not remove any existing favorite. Un-starring keeps the Android pin in all apps/search. Long-press **Remove shortcut** replaces only this launcher's package/profile pin list, preserving every other pin (including disabled ones), and removes that favorite ID and its local name override. Temporary role/profile/shortcut unavailability does not clear overrides.
- Saved shortcut rows offer **Rename** above **Remove shortcut** in their long-press menu; native app rows do not. `RenameShortcutDialog` is hosted above the lists, prefills the current display name, saves draft text across recreation, rejects blank names, and discards edits on Cancel/Back/Home. `PinnedShortcutsRepository.rename()` revalidates the current enabled pin and accessible profile/role off-main-thread, and compares the requested name with current Android provider metadata, not an already-customized row label. Saving unchanged overrides preserves them; entering the provider's name clears the override. Success refreshes the catalog without modifying pin/favorite identities or order; failure leaves the draft editable with a toast.
- Load shortcut icons off-main-thread through the existing shape/profile-aware memory cache; launch using `startShortcut()`, never by treating a shortcut as its owner's main activity. Default-Home role changes hide inaccessible pins without deleting saved favorites. Private profiles remain excluded.
- JVM identity/custom-name/index/favorites tests pass; Android form default/edit/blank-name/cancel/restoration, override persistence/isolation/cleanup, system confirmation, icon, launching, and removal tests compile but require device execution. See [TODO](../TODO.md) for Chrome and multi-version/profile validation.

### Private space (planned)

Initial support is intended for **API 36+**, while the launcher continues to support API 35 personal/work apps.

- Add `ACCESS_HIDDEN_PROFILES` and operate under the default HOME role for private-profile access. Identify the profile with `LauncherApps.getLauncherUserInfo()`; preserve existing profile-aware identities.
- When unlocked, place private apps in a **separate Private space section after ordinary alphabetical apps and before launcher tools**, never interleaved with the ordinary index. Provide a lock control and respond to profile availability and quiet-mode changes through `UserManager.isQuietModeEnabled()` / `requestQuietModeEnabled()`.
- When locked, hide private app names/icons/results in all apps, favorites, and search; immediately clear sensitive caches **without deleting saved favorites**. Guard against in-flight loads repopulating caches or results after locking. Keep an unlock entrypoint unless the system preference hides it; a “private space” search should offer the unlock entry without exposing app details.
- Respect the system's **hide Private space when locked** preference through `LauncherUserInfo.getUserConfig()` / `PRIVATE_SPACE_ENTRYPOINT_HIDDEN`, public starting at API 36. Do not use undocumented API 35 settings. Validate permission/role, lock, hiding, and search semantics on real API 36+ devices before claiming support.

References: [Android 15 private-space launcher requirements](https://developer.android.com/about/versions/15/behavior-changes-all#private-space), [LauncherUserInfo](https://developer.android.com/reference/android/content/pm/LauncherUserInfo).

## Icons and appearance

**Implemented:**

- `AppIconRepository` renders activity-specific icons off-main-thread into a memory-only LRU bitmap cache, budgeted at one-eighth of the app heap, clamped to 8–32 MiB. Rows read memory synchronously on first composition, avoiding a placeholder frame on cache hits. A single cancelable background worker preloads favorites first, then the remaining catalog, stopping at the memory budget rather than churning the cache; simultaneous loads for the same key are coalesced. Cache/load keys include catalog version, shape, and profile-aware app ID. Catalog refresh clears the cache and prevents already-rendering requests from repopulating it; work badging is applied after shape rendering. Cold, evicted, or unavailable icons still use the letter fallback. `AppIconStateTest` and `AppIconRepositoryTest` cover first-composition/reentry behavior, asynchronous misses, catalog/shape changes, key isolation, preloading, and invalidation.
- `IconShapeRepository` persists **Device default, Circle, Rounded square, or Squircle**. Device default lets Android draw the adaptive-icon mask. Custom presets draw adaptive foreground/background layers with launcher-owned masks; legacy single-image artwork stays unmasked to avoid cropping logos. Returning from settings refreshes all app views.
- There is no universal public preference for a user-selected *launcher icon shape* across devices. This launcher does not read or change Pixel's shape picker; Android's themed-icon setting is a separate concept. Third-party packs, per-app icon overrides, and themed app-icon rendering are not implemented. Index Launcher's **own** adaptive icon does include a monochrome variant.
- Settings is a separate dynamic-color `SettingsActivity` with Material 3 Expressive-style shapes and typography. Wallpaper selection is a **system picker action in settings**, not a Home control. Home uses `FLAG_SHOW_WALLPAPER`, with a contrast overlay for all apps/search that fades out while paging to widgets. Favorites and widget pages stay undimmed. No wallpaper pixel access or storage permission is needed.

### Icon packs (planned)

Android has no universal launcher icon-pack API. Choose supported common launcher-theme conventions before adding narrow intent `<queries>`; do not use `QUERY_ALL_PACKAGES`.

Start with component-to-drawable mappings in **`appfilter.xml`**, including resource XML and asset variants. Resolve resources from the selected pack, offer a persistent settings picker, and fall back to each app's original icon when a mapping is absent, loading fails, or the pack is removed. Keep activity/profile distinctions and apply work badges to the final icon.

Shape-vs-pack precedence is an **open decision**. Do not blindly mask arbitrary pack or legacy artwork. Test representative formats before declaring support; dynamic calendar/clock icons and per-app overrides need an explicit initial-release vs follow-up scope decision. Future private icons must obey the same lock-time cache rules as original icons.

Reference: [Adaptive icon design and masks](https://developer.android.com/develop/ui/views/launch/icon_design_adaptive).

## Favorites, widgets, and longer-term ideas

- Favorite toggling and long-press drag reordering are implemented, with persistent order, edge auto-scroll, and accessible Move up/down actions. Canceled drags do not write the preview. Preserve the ordered representation rather than replacing it with a set, keep unavailable favorites in their saved slots, and keep personal/work installations distinct.
- The shared two-column widget flow, Edit mode, app-grouped gallery, and home widgets above favorites are implemented. Sizing contracts and actual gaps are in [widget design](widgets-design.md). Work-provider enumeration does not bypass administrator allowlisting, and managed-profile hosting still needs device validation.
- Page counts are finite and left-only. Reducing the count retains hidden widgets; do not introduce wrapping. Wide windows pin apps on the physical right, with independently paged widgets on the left. Jetpack WindowManager supplies fold/hinge bounds; available pane space and font scale decide whether two panes fit. The `home` key remains independent of widget page count. Old right-side workspace data is intentionally not migrated.
- **Longer-term ideas, not current release commitments:** advanced search beyond app-name aliases, widget drag-to-reorder, and per-app icon overrides. The star remains the only swipe-revealed row action; shortcuts and system App info use a long-press popover instead. Any new row action must preserve vertical scrolling, rightward paging from apps, and accessibility equivalents.

## Validation policy

The existing suite covers JVM models, geometry/spacing logic, icon-shape persistence parsing, and widget packing/resizing/serialization. UI regression tests cover row/pager arbitration, rail-haptic requests, adaptive panes, search/state restoration, and shared home-widget/favorites scrolling. These tests and prior API 37 emulator checks do not establish complete API 35/36, managed-profile, provider-hosting, accessibility, or real-device foldable coverage. Keep these gaps in [TODO](../TODO.md) rather than treating implementation as release validation.

For each new feature, establish its API floor and visibility/permission requirements first; then specify persistence/cache migrations, unavailable-app/provider/pack fallbacks, focused tests, and on-device gesture/privacy checks. Update the behavior contract, design notes, active backlog, and changelog together.
