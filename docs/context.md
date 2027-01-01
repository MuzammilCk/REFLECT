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

The roadmap shows which decisions depend on evidence. Synthetic Lab work, Android feasibility and product design proceed in parallel. The independent design team develops philosophy, navigation, gestures, intelligence presentation, visual identity and implementation-ready UX. The founder authorized native implementation alongside refinement of typography, colours and motion. Changes that affect touch targets, navigation, timing or choice stability need interaction review.

Build 004 remains the observational instrument. Lab can exercise the six frozen models and paired comparisons on generated histories before collection. The scientific verdict informs whether and where to try behavioural adaptation. Neither a contextual win nor completion of collection is a prerequisite for designing a fast, dependable launcher.

### Committed near-term path

1. **Scientific instrumentation, Builds 001–004 · complete.** The accepted neutral alphabetical Home is frozen for observation.
2. **Behavioural discovery.** Experiment 001 and REFLECT Lab evaluate the frozen alternatives on 14 valid days after separate start approval. Synthetic engineering proceeds now.
3. **Build 005 · first complete personal daily driver.** Would the owner prefer it if development ended here? Fast, reliable access, muscle memory, recovery, personal aesthetics and lightweight intentional intelligence matter even without prediction. Explicit preferences take priority over learned likelihood. The founder selected modular ARC Spaces. The native candidate includes optional screen locking. Final layouts, additional gestures and any adaptive presentation remain open.

**After Experiment 001**, use the simplest supported winner if an approved interaction benefits from prediction. A simple baseline winning is a useful result. If context adds little, investigate why before seeking more signals. If the comparison is inconclusive, prioritize deterministic access and control and examine sparsity and variance. None of these outcomes prevents a complete daily driver.

### After Build 005 · provisional Experiment 002

Evaluate live benefit before expanding the scope of intelligence. Showing suggestions can change behaviour, so offline HR@3 and MRR cannot establish product value. Consider intended-launch time, actions, errors, stability, effort, annoyance, trust, preference adherence and resource cost. Decide duration, comparators, exposure, carryover, metrics and privacy separately after Experiment 001. Require owner approval before a live study. Keep intervention observations separate from Experiment 001.

### Exploratory research horizons · stages 4–7

These depend on lived needs and evidence after the daily-driver evaluation. No build numbers, sensors or technologies are committed.

4. **Contextual understanding.** Explore routines and transitions only when their expected benefits and privacy costs are understood.
5. **Personal memory.** Retain meaningful experiences with owner direction. A graph is optional.
6. **Deeper intentional intelligence.** Extend explicit controls only where evidence warrants more complex learning.
7. **Personal expression.** Express understanding through interactions the owner finds meaningful.

Use production-path regressions and independent challenges where conclusions can change. Investigate systematic errors even if rare. Disclose bounded uncertainty, reuse valid evidence and fix measurable bottlenecks before considering abstractions. These principles confer no build or data authorization.

### ARC Spaces · founder direction of 31 December 2026

One installed REFLECT product launcher. ARC is its signature interaction, open, asymmetric and oriented to the thumb. Curvature should serve reach and spatial memory. Avoid a centred radial wheel or compulsory rings. The founder owns placement. Intelligence never moves objects.

- **Shared Core** handles discovery, durable objects and their actions, collection membership, explicit preferences, privacy and Android services. People, apps, documents, places and media are peers. Everyday use works with Usage access and intelligence off. Productivity and continuity remain optional.
- **STROKE** explores one curved sweep and a fixed everyday row. **CURRENT** explores two-dimensional Outer and Near Banks with editable seats. Each owns its Home arrangement, geometry, hand profiles and interactions. Switching is manual and restores the destination layout. Neither Space has production acceptance or default status.
- **Appearance** is independent of Space. Explore either Space in either palette. Future Spaces can follow the same boundaries. DRIFT and FLOW remain archived.

ChatGPT leads CURRENT and Gemini leads STROKE. Claude is an optional reviewer. The [Build 005 plan](build005/PLAN.md) reconciles the handoff and evidence limits. DC-004B supplies experimental references. Exact geometry, navigation, gesture thresholds and native widget residence still require decisions.

### Build 005 engineering brief for the design team

Design for the C12 first. Its 720 × 1600 screen at density 320 gives roughly 360 × 800 dp **before** system insets. Keep system edge gestures clear. At 60 Hz a frame is about 16.7 ms. App lookup, storage, icon decoding and any model work belong off the UI thread. The physical power button is broken. Keep a reachable recovery route, support the proven wake path and never depend on a new locking permission for basic access.

| Collector baseline | Product engineering direction | Interaction review |
|---|---|---|
| HomeActivity wires ProbeLog, CollectorCoordinator and LauncherScreen. Home callbacks can repeat within one visit. | Retain one Home activity and a simple state holder in the separate product. Keep entry, focus, pause, lock and recreation distinct. | What survives Home again, Back, unlock, rotation, Recents, keyboard dismissal and a failed launch? |
| LauncherScreen loads LauncherApps asynchronously and rejects stale callbacks. CatalogueTracker separately records research history. | Derive one current snapshot from LauncherApps with package, component and profile serial. Preserve duplicate labels and unavailable profiles. Keep collection and historical storage out of product runtime. | Which path always reaches every launchable app? How should duplicates, profile loss and empty/loading states behave? |
| AppLaunch calls startMainActivity with component and current user, then records a request outcome. | Reuse launch handling and failure classification without the research writer. Resolve a current user from stable identity and invalidate obsolete targets. Never claim rendering from a successful request. | Specify rapid taps, retry, feedback, and how removal or replacement affects an active interaction. |
| Current list eagerly binds text buttons. The device has 3 GB RAM and showed cold-start costs. | Benchmark only the approved product surface. If icons are required, load visible items with bounded caching and invalidate changed entries. | What must be usable first? Provide the smallest and largest layouts, text scaling, motion limits and one-handed reach expectations. |
| The collector has no adaptive UI or goal representation. | Keep explicit preferences separate from prediction. Start with a deterministic local override rule and a working manual path. No online training or shared behavioural store. | What can be fixed, suppressed, restored or overridden? When may suggestions change? What happens without evidence or after a conflict? |

#### Native review handoff · ChatGPT and Gemini

Review the actual tap-first product on a 360 × 800 dp gesture phone with 3 GB RAM and a broken power button. Use these invented seat diagrams for discussion. They approximate the right-hand arrangements.

```text
Gemini · STROKE                 ChatGPT · CURRENT
                 1 Trail          2 Maps         1 Trail
              2 Maps
           3 Books                  4 Private     3 Books
         4 Private
       5 Jazz                    9 Clock    8 Notes   7 Lens
      6 Repair
   7 Lens  8 Notes  9 Clock       6 Repair        5 Jazz

 Everything  Add  More           Everything  Add  More
```

Both Spaces start empty or with an editable six-app preview. Tap to open, tap an empty seat to place, use Shape then two taps to swap or the same seat twice to edit. Long press or Everything → Actions exposes alternatives. Try moving Jazz, cancelling a missing document repair and finding Books after switching Spaces. Placements and handedness are local. Edits to the object itself, privacy, widgets and appearance are shared. A protected item must stay masked. A failed target keeps its place. No adaptive movement.

- **Gemini** — Does the single sweep guide the thumb into the everyday row? Review the top seat and the jump into a collection, which currently uses a list. Would a curved collection improve retrieval enough to lose the familiar list?
- **ChatGPT** — Are the two banks legible with the everyday trio above the lower pair? Review the mirrored layout and tell us whether swap needs an explicit preview before commit. Current behavior uses selection feedback and Undo.
- **Both** — Compare with enlarged text, where both Spaces reflow into ordered rows. Mark hard reaches and check whether replacing Add with Undo is predictable. Optional lock uses a double-tap on the Space title, clock and date block outside Shape, or More → Screen lock → Lock screen now. Is that discoverable and easy to reach without accidental locks? Keep the independent recovery exits and visible tap alternatives. Glide, LENS, Periscope, per-Space widgets and behavioural suggestions are outside this candidate.

Return one annotated launch and one failed-target flow per Space, including cancellation, focus restoration, what stays fixed and one observable acceptance check. Use synthetic objects only. Rank fixes by impact on one-handed daily use.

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
- Badges need notification access. The separate lock app failed on this C12. REFLECT offers the reviewed, optional force-lock-only device admin with manual activation and deactivation. App usage data needs usage access.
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
