# context.md: Personal Android Launcher

## Idea

- A launcher built from scratch, to replace stock and third-party launchers.
- Only user and tester: me (Muzammil).
- **The idea:** The home screen is the face of the phone and a reflection of its owner. REFLECT is a personal, adaptive Android interface that learns how I use my phone and reduces the interaction needed to reach my intentions. It should be simple to use, expressive and not a typical launcher. The long-term vision is to turn permitted observations into meaningful experiences, learn routines and preferences, and express that understanding through an interactive home screen. A personal knowledge graph, continual learning and potentially reinforcement learning may support this vision if evidence justifies them. Semantic perception is preferred; visual perception is deferred. Keep navigation predictable, learning separate from acting, and intelligence local. The home screen should remain usable even if intelligence fails.
- The long-term vision is open to further design. Everything here is reference material, not implementation authorization; see `spec.md` for requirements and `STATE.md` for authorization.

## Direction agreed during Build 004

Design first for Muzammil and the 3 GB Realme C12. The launcher is the interface to a longer-term ambition of local personal intelligence. Keep navigation predictable and usable when inference, permissions or history are unavailable. Make data collection proportionate to a question. Defer market features and broad OEM support until they solve a real need.

**Prediction and intention are distinct.** A behavioural model estimates likely actions. Explicit preferences and goals express what the owner wants. A decision policy reconciles those inputs when deciding what to surface. A frequent distraction may be easy to predict and unwelcome. An infrequent action may be important. Never infer values or goals from frequency alone. Preserve control, reversibility and trust. Start with a simple explicit override when building the personal launcher. These responsibilities need no separate engines today.

### Parallel development after Build 004

The roadmap shows which decisions depend on evidence. Synthetic Lab work, Android feasibility and product design proceed in parallel. The independent design team develops philosophy, navigation, gestures, intelligence presentation, visual identity and implementation-ready UX. The initial native candidate is available for review. Follow the current scope in STATE. Changes that affect touch targets, navigation, timing or choice stability need interaction review.

Build 004 remains the observational instrument. Lab can exercise the six frozen models and paired comparisons on generated histories before collection. The scientific verdict informs whether and where to try behavioural adaptation. Neither a contextual win nor completion of collection is a prerequisite for designing a fast, dependable launcher.

### Committed near-term path

1. **Scientific instrumentation, Builds 001–004 · complete.** The accepted neutral alphabetical Home is frozen for observation.
2. **Behavioural discovery.** Experiment 001 and REFLECT Lab evaluate the frozen alternatives on 14 valid days after separate start approval. Synthetic engineering proceeds now.
3. **Build 005 · first complete personal daily driver.** Would the owner prefer it if development ended here? Fast, reliable access, muscle memory, recovery, personal aesthetics and lightweight intentional intelligence matter even without prediction. Explicit preferences take priority over learned likelihood. The founder selected STROKE as the sole spatial foundation. The native candidate includes optional screen locking. Final layouts, additional gestures and any adaptive presentation remain open.

**After Experiment 001**, use the simplest supported winner if an approved interaction benefits from prediction. A simple baseline winning is a useful result. If context adds little, investigate why before seeking more signals. If the comparison is inconclusive, prioritize deterministic access and control and examine sparsity and variance. None of these outcomes prevents a complete daily driver.

### After Build 005 · provisional Experiment 002

Evaluate live benefit before expanding the scope of intelligence. Showing suggestions can change behaviour, so offline HR@3 and MRR cannot establish product value. Consider intended-launch time, actions, errors, stability, effort, annoyance, trust, preference adherence and resource cost. Decide duration, comparators, exposure, carryover, metrics and privacy separately after Experiment 001. Require owner approval before a live study. Keep intervention observations separate from Experiment 001.

### Exploratory research horizons · stages 4–7

These depend on lived needs and evidence after the daily-driver evaluation. No build numbers, sensors or technologies are committed.

4. **Contextual understanding.** Explore routines and transitions only when their expected benefits and privacy costs are understood.
5. **Personal memory.** Retain meaningful experiences with owner direction. A graph is optional.
6. **Deeper intentional intelligence.** Extend explicit controls only where evidence warrants more complex learning.
7. **Personal expression.** Express understanding through interactions the owner finds meaningful.

Reuse proven REFLECT components and native APIs first. Assess outside implementations on evidence, obligations, privacy and fit for the C12. The lead owns adoption decisions. Independent research can inform a workstream without delaying routine work. Use production-path regressions and independent challenges where conclusions can change. Investigate systematic errors even if rare. Disclose bounded uncertainty, reuse valid evidence and fix measurable bottlenecks before considering abstractions. These principles confer no build or data authorization.

### ARC · founder direction of 1 January 2027

One personal launcher, one spatial foundation. ARC is open, asymmetric and thumb-oriented. STROKE should let the owner shape the experience without editing code, from a familiar sweep to multiple independently scrollable paths traced against a personal wallpaper. Keep a fast, usable default even with no customization, extra grants or prediction.

The [register amendment](design/03_Design_Decision_Register_v4.md) supersedes the dual-Space decision. Stage 1 retains CURRENT as historical references and inactive storage only. The previously installed APK still offers both. No device upgrade has occurred. The earlier design handoff is preserved at `5bc8828:docs/context.md`.

Core owns identity, actions, privacy and recovery for apps, people, media, places, documents and collections. Shapes describe geometry. Looks describe appearance. Bindings select actions. A profile combines explicit choices. Changing a Look never reorders objects. Applying a composition that changes placement requires a visible comparison, confirmation and a way back. Keep original Paper and Night available exactly. No automatic rearrangement or behaviour collection.

### Build 005 engineering brief for the design team

ChatGPT and Gemini can explore independently. Claude is optional. Use fictional objects and local synthetic images. The founder decides the experience. See the [native audit and roadmap](build005/PLAN.md) for all approved objectives and evidence limits.

- **Starting point.** The native STROKE has six sweep seats and three everyday seats. Tap to launch, tap an empty seat to place, use Shape then two taps to swap or the same occupied seat twice to edit. Everything offers search and Actions. A missing target retains its seat for repair. A protected seat stays neutral. Today Shape edits placements. Distinguish it from reusable curve designs. Widgets live on a separate page with a text picker.
- **Constraints.** C12, Android 11, 3 GB, 360 × 800 dp before insets, 60 Hz. Protect gesture edges, both hands, ordered large-text fallback, Malayalam, visible tap alternatives, and the two Settings exits. The power button is broken. Preserve the optional clock double-tap and visible screen-lock action without making activation a prerequisite. Avoid expensive redraws while adjusting a control.
- **First design input.** Show one reversible change from Night to a personal wallpaper with a manually locked accent. Include live preview, Apply, Cancel, undo, unreadable text and a missing image. Show the same nine objects before and after. Compare one interactive widget on Home with the existing page, including resize, denial and a lost provider. Identify what the owner meant by text-only using a fictional provider.
- **Parallel exploration.** Trace an ARC against a crop, smooth and refine it, then change the crop. Show explicit realignment versus keeping existing geometry, independent scrolling, conflict with a widget or system gesture and an accessible fallback. Explore discoverable Held Widgets, temporary Ghost Positions, binding conflicts and a safe command vocabulary as those decisions approach.

Return annotated interaction states and observable checks for the specific question at hand. Geometry limits, widget residence, exact file syntax, gestures and artwork remain open. No new dual-Space comparison or waiting for a full design package.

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
| Settings      | Change behaviour                 | A normal screen                                                                  | Keep essentials simple and advanced controls reversible                        |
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
- Badges need notification access. The separate lock app failed on this C12. The [privacy candidate](build005/PLAN.md#validation-lab-handoff--privacy-and-locking) offers opt-in clock locking via the system accessibility action. The owner confirmed fingerprint unlock after clock and button locking on the C12. Android can still require a device credential. Device admin requires a strong credential and remains an explicit alternative. App usage data needs usage access.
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
