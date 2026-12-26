# context.md: Personal Android Launcher

## Idea

- A launcher built from scratch, to replace stock and third-party launchers.
- Only user and tester: me (Muzammil).
- **The idea:** The home screen is the face of the phone and a reflection of its owner. REFLECT is a personal, adaptive Android interface that learns how I use my phone and reduces the interaction needed to reach my intentions. It should be simple to use, expressive and not a typical launcher. The long-term vision is to turn permitted observations into meaningful experiences, learn routines and preferences, and express that understanding through an interactive home screen. A personal knowledge graph, continual learning and potentially reinforcement learning may support this vision if evidence justifies them. Semantic perception is preferred; visual perception is deferred. Keep navigation predictable, learning separate from acting, and intelligence local. The home screen should remain usable even if intelligence fails.
- The long-term vision is open to further design. Everything here is reference material, not implementation authorization; see `spec.md` for requirements and `STATE.md` for authorization.

## Direction agreed during Build 004

Design first for Muzammil and the 3 GB Realme C12. The launcher is the interface to a longer-term ambition of local personal intelligence. Keep navigation predictable and usable when inference, permissions or history are unavailable. Make data collection proportionate to a question. Defer market features and broad OEM support until they solve a real need.

**Prediction and intention are distinct.** A behavioural model estimates likely actions. Explicit preferences and goals express what the owner wants. A decision policy reconciles those inputs when deciding what to surface. A frequent distraction may be easy to predict and unwelcome. An infrequent action may be important. Never infer values or goals from frequency alone. Preserve control, reversibility and trust. Start with a simple explicit override when building the personal launcher. These responsibilities need no separate engines today.

### Provisional sequence

1. **Instrumentation, Builds 001–004.** A neutral fixed alphabetical Home measures explicit choices. Prioritize trustworthy historical reconstruction, observable gaps, safe recovery and measured cost on this phone.
2. **Behavioural discovery.** After acceptance, Experiment 001 and offline Lab evaluate the frozen alternatives on 14 days. A simple baseline winning is useful evidence. Investigate inconclusive results before adding signals.
3. **Personal daily driver, tentatively 005.** Aim for a launcher the owner would prefer even if development stopped here. Explore stable anchors, fast search and alphabetical fallback, personal aesthetics, software lock and explicit preference overrides. Consider a bounded suggestion area stable across a visit only if justified. A contextual win is unnecessary.
4. **Contextual understanding, tentatively 006 onward.** Explore routines and related transitions only when benefit and privacy costs are understood.
5. **Personal memory.** Retain meaningful experiences with owner direction. A graph is optional.
6. **Deeper intentional intelligence.** Extend early explicit controls to evolving goals only where evidence warrants continual learning or more complex models.
7. **Personal expression.** Express understanding through interactions the owner finds meaningful.

Offline HR@3 and MRR measure prediction under the alphabetical interface. Showing suggestions can itself change behaviour. Separately evaluate live benefit through time and interactions to intended launch, mistakes, stability, usefulness, perceived speed, effort, annoyance, trust, respect for preferences and resource cost. Avoid engagement optimization.

Use production-path regressions and independent challenges where conclusions can change. Investigate systematic errors even if rare. Disclose bounded uncertainty, reuse valid evidence and fix measurable bottlenecks before considering abstractions. These principles confer no build or data authorization.

## Components

### Core (any launcher needs these)

These are reference capabilities for a mature launcher, not implementation requirements.

| Component     | Job                              | Android pieces                                                                   | Watch out for                                                                |
| ------------- | -------------------------------- | -------------------------------------------------------------------------------- | ---------------------------------------------------------------------------- |
| Home entry    | Be the screen Home returns to    | `MAIN` + `HOME` + `DEFAULT` intent filter, `RoleManager.ROLE_HOME`, `singleTask` | Home pressed while already home arrives in `onNewIntent`. Back must not exit |
| App catalogue | Know what is installed           | `LauncherApps.getActivityList`, `LauncherApps.Callback`, `UserManager`           | Android 11+ package visibility (declare `<queries>`), cloned/work profiles   |
| Launching     | Open an app                      | `LauncherApps.startMainActivity`                                                 | The launcher only asks; Android creates the process                          |
| Icon pipeline | Load, resize, cache icons        | `LauncherActivityInfo.getIcon`, `AdaptiveIconDrawable`                           | Memory and first-frame cost                                                  |
| UI state      | Track which surface is showing   | One state machine                                                                | Interrupted animations, Home pressed mid-transition                          |
| Persistence   | Survive reboot and process death | Room (layout), DataStore (preferences)                                           | Store the user serial number, not the `UserHandle`. Add export/import        |
| Settings      | Change behaviour                 | A normal screen                                                                  | Don't make everything configurable: you can edit code                        |
| Diagnostics   | Find out why it broke            | Logs, crash capture                                                              | A crash-looping Home makes the phone hard to use                             |

The `singleTask` callback expectation is a design reference. A callback alone does not prove a new Home interaction; verify device-specific behavior. Room and DataStore are reference options.

### Depends on the idea

| Component           | Job                            | Android pieces                                               | Watch out for                                              |
| ------------------- | ------------------------------ | ------------------------------------------------------------ | ---------------------------------------------------------- |
| Workspace           | Home pages                     | Pager                                                        | Page and drag interaction                                  |
| Layout engine       | Place items by cell, not pixel | page, cellX, cellY, spanX, spanY                             | Density, insets, grid changes                              |
| Dock                | Pinned favourites              | Same layout model                                            | Little, if the engine is good                              |
| App drawer          | Browse all apps                | Lazy list                                                    | Scroll smoothness, keyboard                                |
| Search              | Find apps and more             | Local index                                                  | Contacts and files need permissions                        |
| Folders             | Group items                    | Layout containers                                            | Open/close animation, empty folders                        |
| Drag and drop       | Rearrange                      | Drag layer, hit testing                                      | Usually the hardest interaction                            |
| Widget host         | Show other apps' widgets       | `AppWidgetHost`, `AppWidgetManager`, `AppWidgetHostView`     | Bind consent, config screens, resizing, freeing widget IDs |
| Shortcuts           | App actions, "Add to Home"     | `LauncherApps.getShortcuts`, `getPinItemRequest`             | Shortcut access requires being default Home                |
| Badges              | Unread dots                    | `NotificationListenerService`                                | User grants access by hand                                 |
| Wallpaper and theme | Look and colour                | `windowShowWallpaper`, `WallpaperManager`, `WallpaperColors` | System dynamic colour needs Android 12+, themed icons 13+  |
| Gestures            | Turn touches into actions      | Touch handling, velocity tracking                            | Clashes with system edge gestures and scrolling            |

## Platform limits

- A launcher is an app that declares itself Home. Being the only user removes store rules, not Android's permission checks.
- SystemUI, not the launcher, owns the status bar, notification shade, quick settings, navigation bar and lock screen.
- Badges need notification access. Locking the screen from the launcher needs accessibility or device admin access. App usage data needs usage access.
- Owning the recents screen needs root or your own ROM, plus Android's internal Quickstep interfaces, which change between versions.

## Performance (applies to every component)

- Keep memory small: a heavy Home gets killed in the background and visibly reloads.
- Nothing slow on the main thread: disk, database, icon decoding.
- Decode each icon once, at the size drawn. Draw only what is visible.
- React to events. No polling or needless background work.
- Frame budget: 16.67 ms at 60 Hz, 8.33 ms at 120 Hz.

## Reference links (consult when relevant)

- Android Home role: https://developer.android.com/reference/android/app/role/RoleManager
- LauncherApps: https://developer.android.com/reference/android/content/pm/LauncherApps
- UsageEvents: https://developer.android.com/reference/android/app/usage/UsageEvents.Event
- Activity lifecycle: https://developer.android.com/guide/components/activities/activity-lifecycle
- AOSP Launcher3: https://android.googlesource.com/platform/packages/apps/Launcher3/
