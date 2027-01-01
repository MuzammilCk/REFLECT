# Build 005 · One REFLECT Home with modular ARC Spaces

31 December 2026 · Codex engineering plan against `55b0c08`. [STATE](../STATE.md) controls authorization. The initial planning-only handoff is preserved in Git at `7699e64`. The founder subsequently delegated native implementation. The numbered stages describe the intended sequence. See §8 for current delivery and validation boundaries.

## 1. What is settled

- The [founder direction](../design/01_Founder_Direction_Modular_ARC_Spaces.md) and [register revision 3](../design/03_Design_Decision_Register_v3.md) supersede the earlier one-versus-two question. FD-DC003-01–04, FD-ARC-001 and FD-SPACES-001–004 establish a personal launcher first, equal personal objects, optional intelligence, and open asymmetric thumb-oriented ARC. STROKE and CURRENT each retain their own Home. Switching is manual. Themes vary independently. No default Space, production geometry or winning experience has been chosen. DRIFT and FLOW stay archived.
- The [assessment](../design/02_Latest_Architectural_Assessment.md) proposes boundaries. The [Constitution](../design/REFLECT_Architectural_Constitution_v1.0.md) remains proposed beyond ratified decisions. [DC-004B](../design/REFLECT_DC004B_Shared_Spec_and_Gemini_Assignment.md) supplies common journeys, fixtures and tests. Its P0 and P1 are prototype priorities. The native contracts below are recommendations for review.
- Build 005 succeeds if Muzammil would keep it even if research ended. Everyday launch, retrieval, personalization and recovery must work locally without history, extra grants, prediction or a productivity workflow. Explicit preferences prevail. No Experiment 001 result is required to build this.

## 2. Repository fit and gaps

The only Android module is `:app` in [settings.gradle.kts](../../settings.gradle.kts). [Its build](../../app/build.gradle.kts) uses AGP 8.7.3, Kotlin 2.0.21, Java 17, min 30 and compile/target 35 for `com.reflect.launcher` 4/004. [Its manifest](../../app/src/main/AndroidManifest.xml) declares one exported singleTask Home, scoped launcher discovery and the Usage access permission. Automatic backup is disabled. No product module, product database, widget host, ARC implementation or existing product layouts were found.

All Kotlin paths below are under [app/src/main/java/com/reflect/launcher](../../app/src/main/java/com/reflect/launcher/). Reuse experience and bounded algorithms in new product code. Leave the validated files in place.

| Existing source | Carry forward | Required change |
|---|---|---|
| `HomeActivity.kt` 15–104, 171 and `LauncherScreen.kt` 455–553 | Home entry, lifecycle and Settings recovery patterns | Replace probe/coordinator wiring, Tools and research-specific reset with product navigation. Back must unwind layers and keep root usable. |
| `LauncherScreen.kt` 26–79, 202–347 and `CatalogueTracker.kt` 49–169 | Stale delivery guard, sorting, duplicate-label handling, background enumeration, callback registration/coalescing | One current inventory. Drop eager text-button binding and duplicate historical scans. Unknown serial, hash and partial profile results cannot establish durable identity or removal. |
| `AppLaunch.kt` 158–188 and `Selection.kt` | Component + current user dispatch, request/failure distinctions | Separate action resolution from logging, session IDs, writer and toasts. Support non-app actions and accessible retry. |
| `CollectorStore.kt`, `CollectorSchema.kt`, `CatalogueLogic.kt` | Transaction, rollback and missing-evidence test patterns | New product schema. No reuse of historical candidate reconstruction, export tables or collector migration logic. |
| `ProbeLog.kt`, `HomeSession.kt`, `SessionEvents.kt`, both coordinator and usage files, `CsvExporter.kt`, [Lab](../../lab/) | Interruption scenarios and limits inform tests only | Exclude all research code, logs, labels, events, models and datasets from the product build. |
| [Kotlin checks](../../app/src/test/java/com/reflect/launcher/) and [host harness](../../app/src/test/host/) | Adapt LauncherScreen, Selection, HomeSession and catalogue scenarios. Reuse failure injection ideas. | New tests must exercise the product's real reducer, database, UI and adapters. Existing standalone mains and host substitutes cannot certify Android behavior. |

Historical evidence at `git show d0714fe:docs/STATE.md` records ten standalone checks and three host mains passing on `f006cd8`, followed by supervised C12 validation with [accepted limits](../STATE.md#independent-readiness-review-and-responses). Lab has 28 synthetic checks at `3ad1739`. These are inherited results. No Build 005 result exists.

### Prototype lessons from source inspection

The founder-supplied references live locally in `docs/design/` with integrity recorded in `SHA256SUMS.txt`. The design links require that supplied folder. Both HTML files use independent localStorage, synthetic identities, simulated launches and mock authentication. Neither provides shared durable state or Android authority. Preserve the interaction ideas and recreate the failure cases in tests.

| Reference | Consequence |
|---|---|
| [STROKE](../design/REFLECT_STROKE_DC004B.html) 1631–1653, 1729–1758, 2416–2444 | Policy follows the primary action. Locked private activation can return before clearing context. The register reports Phone → private Camera → Notes creating a false Phone → Notes transition. Check every selected reference, including aborts. |
| [CURRENT](../design/REFLECT_CURRENT_DC004B.html) 1669–1677, 1724–1745, 2261–2293, 2415–2422 | Selected-action checks improve that case, but policy identity still depends on the first reference and the sheet enumerates actions. Test changing defaults and independently restricted alternates before exposing labels. |
| STROKE 1589–1609, 1818–1835, 3838, 3861–3869 and CURRENT 1627–1654, 1851–1869, 3687–3712 | Corrupt state can fall back to fixtures. Whole-user undo risks restoring stale data. STROKE's audit directly writes storage and its glide toggle cannot establish safe gestures. Test actual denial, reload, cancellation and selective undo. |
| STROKE 1895–1929, 2100–2118 and CURRENT 2036–2080 | CURRENT reuses sweep/dock arrays under a nine-seat field. Never use those indices as a shared layout. Verify STROKE brush-tip/label clearance, real hit rectangles and reflow on both. |

The register reports CURRENT 15/15 sampled Chromium checks, STROKE rendering and a storage-denial audit failure. No independent runtime cross-review, complete raw suite or contact sheet is in the delivered bundle. No browser execution claimed here.

## 3. Smallest native architecture

**Proposal.** Use an isolated sibling Gradle build under `product/` with one Android application module `:launcher`, application ID `com.reflect.home` subject to collision check, private storage and separate outputs/signing identity. Start with the existing toolchain, native Kotlin and Views. Invoke future builds explicitly against that root. No change to the collector build graph, dependency on `:app`, shared UID, WebView, script engine, dynamic plugins or separate APK per Space.

| Logical package within the product | Owns | Boundary |
|---|---|---|
| `core` | Objects, references, policy, health, explicit rules, commands and authorized snapshots | Pure decisions testable without Android. Sole route for reads, edits and action requests. |
| `store` | One product-private SQLite database, serialized writes, transactions, schema upgrades and recovery | Off UI thread. Publish only committed revisions. No automatic cloud backup. |
| `platform` | Home role, catalogue, profiles, app info, intents, pickers, shortcuts, authentication, widgets | Resolve supported capabilities at use. No raw provider data forwarded to Spaces. |
| `home` | One Home activity, navigation, Everything, Actions, capture, collections, settings, recovery and widget surface | Share behavior and accessibility while allowing distinct paths and composition. |
| `spaces/stroke`, `spaces/current` | Geometry, hand configuration, hit testing, accessible order, edit preview, transient interaction and cancellation | Each consumes authorized views and emits typed commands. No independent store, policy check substitute or direct launch. |
| `appearance` | Shared colour, typography, icon treatment, focus, contrast and motion tokens | Apply either theme to either Space. Reflow on metrics changes without writing positions. |

A small internal Space contract supplies a stable ID and format version, validates and lays out a snapshot for bounds, insets, scale and hand, exposes semantic focus order and cancels gestures on exit. Core owns durable commits. Exercise it against both implementations before generalizing. Use revision-tagged callbacks to reject stale selections after edits, role loss or Space changes. Theme and Space changes are independent commands.

## 4. Storage, switching and recovery

| Durable record | Invariant |
|---|---|
| Object and action | Stable local ObjectId, owner label, aliases and type hint. One or more RefIds and one chosen default belonging to that object. Store typed operation, provider, canonical target and profile, grant dependency and repair state. Keep unavailable defaults explicit. |
| Library and collections | Discovered apps can be transient. Save an object before placing or referencing it. CollectionId with ordered membership points to shared objects. Deleting a collection leaves its members. |
| Layout | SpaceId, schema version, revision, selected hand and local preferences. Stable PlacementId points to an object or collection and a unique seat within its Space/container. Store logical order and per-hand geometry separately from display pixels. |
| Product settings | Active Space, global theme, accessibility settings, explicit preferences, rules and refusals. Policy keys span aliases within canonical target/profile and any stricter provider/profile scope. |
| Platform resources | Track provider/profile, pending operation ID, resource ownership and completion. Widget host IDs and URI grants are installation-local. Never persist authentication success, active pointers, raw reach traces or pending launch instructions. |

**Edit semantics.** Move, swap and remove affect the specified placement. Renaming the saved object updates its uses without renaming the source. Membership edits affect the shared collection. A full Home offers swap, explicit replacement retaining the displaced object in Everything, or library-only save. Global delete previews affected placements across both Spaces and memberships under authorized disclosure, then requires confirmation. Separate deletion from uninstall. Use bounded revision-checked inverse edits. Invalidate stale undo after delete, privacy changes or migration. Never resurrect purged data.

**Switch transaction.**

1. Explicitly choose a destination. Cancel gesture, pending tap and modal state. Offer save, discard or cancel for dirty edits. Finish or cancel external acquisition safely before switching.
2. Check the current revision and validate outgoing edits and incoming layout/version. Only an explicitly uninitialized destination may offer an owner-chosen starter. Never infer missing state from an empty layout or clone the other Space automatically.
3. In one serialized transaction commit agreed edits, any confirmed seed and active Space. Validate seat uniqueness and references. Failed validation, conflict, disk failure or cancellation preserves the prior usable Home. No launch, duplicate object, widget bind or behavioural event.
4. Re-read the committed revision through current policy, restore destination hand, geometry and focus, discard late callbacks. Death before commit restores the old state, death after commit restores the new one. On render failure expose safe recovery and a switch back without resetting either layout.

**Migration and rollback.** Start fresh. No collector, Lab, HTML localStorage, prototype presets or live data import. Version the database separately from each layout. Test upgrades on synthetic copies, including both Spaces populated, deliberately empty and missing targets. Validate IDs, defaults, memberships, privacy, resource references and placement counts before atomic commit. Refuse unknown newer versions and destructive downgrade. On invalid policy/storage fail closed with a minimal Settings/stock Home escape, preserve the original and offer retry. Never expose an unfiltered library. Roll back an uncommitted migration directly. After commit prefer a forward repair or compatible binary. Never restore older privacy, deleted history or stale grants from a backup. Any future configuration transfer needs separate protected export and explicit rebinding.

Grant and widget acquisition or release outside SQLite need a pending resource record and idempotent reconciliation on return/restart. Release only orphaned grants or host IDs after the final owner is gone. Never replay a launch, send, bind or permission prompt automatically.

## 5. Proposed interaction and adapter contracts

**One tap.** For either Space, resolve the placement and exact chosen RefId against current profile, policy and availability. A normal tap requests that action once. A collection opens its members. A missing target opens repair. Visible Actions/More exposes authorized alternates without changing the default. Reject stale or rapid duplicate activation. Android accepting a request does not imply rendering, delivery or completion. Restore focus to the same logical seat on return.

**Everything and recovery.** Provide visible alphabetical browsing, A–Z jumps, local name/alias search, clear, no-result and retry states without learned ranking. Support Home, Back, keyboard dismissal, visible cancel and focus restoration. Proposed Back order is keyboard, sheet, edit confirmation, collection or secondary view, then stable Home. Repeated Home cancels transient selection without moving placements. Pause, shade, Recents and rotation cannot replay actions. Lock, role loss and recreation invalidate sensitive views. Expose system Settings and stock Home selection even if catalogue or layout fails.

**Space-specific baseline.** Preserve STROKE's single open sweep, calm upper area, fixed everyday row and collection curve with list overflow. Preserve CURRENT's two-dimensional Outer/Near Banks, any object in any seat, explicit Shape moves, collision preview and invalid-move rejection. Maintain logical focus order independently of coordinates. No auto-rearrangement or automatic mirroring. Six plus three versus nine occupied seats are matched study settings only. Keep tap-only and visible alternatives first. Defer glide, LENS, Periscope, density and variable footprints. Any later gesture needs opt-in, preview, threshold, safe release and cancellation on scroll, Back, wrong target, pointer loss or inset conflict.

**Capture and repair.** Preview minimal name, actual action, profile, durability, health and library/seat destination before confirmation. Cancel without residue. Persist identity across temporary loss. Re-pick, re-grant, explicitly replace or remove. Never substitute a different recipient, account, app, document or method. Recheck policy on replacement. Proposed adapter paths require native verification.

| Path | Validation and failure behavior |
|---|---|
| Apps and app info | Register `LauncherApps` callbacks while active. Rescan off the UI thread on resume, package/profile changes and role changes. Decode only visible icons off-thread, bound the cache and invalidate on package, profile and policy changes. Resolve exact package, activity and serial to a current user. Preserve seats after removal or incomplete scans. |
| Published shortcuts | Verify host role, provider, profile, shortcut ID, pin consent, enabled state and ability to open after restart. Handle revoked/disabled shortcuts without launching the parent app instead. |
| Shared and manually entered links | Validate inbound data and allowed schemes. Confirm supported destination for links, places and media. No arbitrary intent execution, network preview or assumed deep-link support. |
| Documents | Use a system document picker. Check actual retained read access. Treat transient shares as temporary, reselect if needed. Handle moved files, revoked grants and shared references. |
| People | Use a scoped contact/number selection with consent for minimal saved data. Flag stale copies. Dial or open a composer explicitly. No broad contact sync, automatic call or send. |
| Widgets | Propose one shared dedicated surface pending residence decision. Own host IDs centrally. Test listening lifecycle, bind allow/deny, configure/cancel, size, provider loss, restart and removal. No duplicate binding on switch, Home displacement or inspection of provider internals. |

**Privacy and control.** Filter before retrieval, indexing, search, rendering, accessibility descriptions, editing, previews, widget exposure, diagnostics and execution. Use the actual reference and strongest applicable object, target, provider and profile rules. Do not merge unrelated targets by package. Revalidate returning callbacks, cached icons and pending actions after revocation. Private and locked content gets neutral reserved seats and no ordinary aliases. Require verified authentication for private management, relock on interruption and disclose Android/provider limits. Until policy can be evaluated safely, show recovery only.

Keep Hide (presentation), Private (protected access), Never observe, Never suggest and optional opening pause distinct. No default pause or emergency obstruction. No INTERNET, Usage access, broad visibility, sensitive observation, telemetry or background polling in the proposed product baseline. Inspect merged permissions and exported entry points. Keep Observe and Assist off and absent from active behavior. Avoid nonfunctional switches.

If later independently authorized, gate ingestion, inference and suggestions as strictly as manual views. Break context on exclusions, unknowns and revocation. Private purges relevant evidence. Never observe blocks both directions and offers separate prior deletion. Never suggest suppresses learned cues. History deletion stops ingestion and atomically clears events, derived state, proposals, previous context and pending imports, strips evidence from rules and advances a durable generation and time floor. Preserve user configuration, refusals and exclusions. Reject stale/reissued events after restart. No undo of purge. No history tables or prediction engine needed for the first product.

## 6. Delivery order and exit evidence

These are dependency stages within one product. No stage self-authorizes. Stages 1–3 deliver one approved launch and recovery journey. Later stages require approval of their corresponding interactions. Continue independent work within scope while unrelated design decisions remain open.

| Stage | Depends on | Deliverable and exit check |
|---|---|---|
| 0 · Reconcile and resolve gates | Current scope | This plan, provenance, design questions and evidence ledger. Resolve the pre-native evidence conflict below before native work. |
| 1 · Isolate and prove recovery | Separate founder production authorization, agreed gate order and first launch/repair flow approved in STATE | Create only the product build, minimal Home shell and recovery path. Verify package, manifest, build outputs, privacy defaults and absence of collector dependencies. Record reproducible artifact and exit path. |
| 2 · Shared Core | 1 | Establish identity, selected-action policy, committed snapshots, persistence and migration fixtures. Test two layouts against one library with injected write failures and restart. No real observations. |
| 3 · First useful path | 2 and approved common launch/repair flows | Integrate catalogue, Everything, direct app launch, broken seat, role loss, Back, stock escape and safe mode. Run success, cancellation, stale tap and recovery through the production path. Use this accessible path throughout later stages. |
| 4 · Personal objects | 3 | Add scoped capture paths incrementally, collection editing, aliases, alternates, explicit defaults, privacy enforcement, repair and undo. Exercise consent denial and interrupted acquisition per adapter. |
| 5 · Two Spaces | 3 and shared command/placement contracts from 4 | Develop independent tap-first Home renderers against identical authorized fixtures. Validate both hands, logical reading order and theme matrix. Integrate shared library edits as 4 lands. Implementation order selects no default. |
| 6 · Switching and compatibility | 4–5 | Deliver first-use choice, transactional switching, theme changes, shared and local editing, recovery and widget lifecycle after residence decision. Repeat failure tests across Spaces. Optional lock needs separate permission and wake review. |
| 7 · Daily-driver candidate | 6 and required evidence | Freeze an identifiable candidate. Independent review, supervised device checks, stock comparison and owner preference decision. Repair material failures and recheck affected paths. P1 only after baseline passes and owner chooses it. No release or study by implication. |

## 7. Evidence, limitations and decisions

**Gate conflict.** DC-004B §07 places the 20-object and native checks before separate native authorization. Constitution §9 describes pre-production evidence. At the planning baseline there was no product to exercise. Keep the independent 55+ mobile-launcher research requirement open, tracking unique version, link, mechanism, limitations and evidence type without pooling inherited counts. Keep the 20 desired-object audit open on authorized pre-experiment Android hardware, recording provider version, mechanism, capture, open, restart, revoke and repair including contacts and widgets. The existing min SDK 30 baseline covers Android 11. Prefer Android 11 for product checks. Android 10 compatibility requires a separate scope decision.

**Sequence adopted under the subsequent delegation.** Proceed with isolated native development. Retain the independent research, feasibility and product-specific evidence requirements for acceptance. No gate is waived or considered met. No dependency on a Claude or Gemini reply.

**Prototype evidence first.** Independently cross-test both offline references through their UI, including denied storage, real reload and focus restoration. Correct blocking P0 defects and rerun before equal-content browser trials on approved non-research hardware. Use identical synthetic content, tap-only, neutral palette, equal practice, alternating order and Observe/Assist off. Assess hand fit while stationary, save only confirmed geometry, and keep optional gesture trials separate. None of this substitutes for the native comparison below.

**Per stage.** Run focused unit and integrated regressions, inspect the actual diff and obtain independent read-only review of consequential changes. Record revision, artifact when available, commands, limitations and disposition. Fix material findings and independently recheck affected paths.

**Regression matrix.** Carry DC-004B T01–T16 forward as cases, with synthetic fixtures only in development. Record candidate, environment, steps, expected/actual, pass, fail, blocked, not tested or reasoned deferral.

- T01–05 and T15 — six-app day one without permissions or prompts, nine matched items, all six capture paths, browse Pay, search storage → Files, Family alternate and ordinary Camera → Weekend → Reading list. Verify exactly one correct request, cancellation and restored focus.
- T06–08 and T14 — swap, full Home, broken documents, shortcuts, profiles and packages, multi-placement deletion preview, undo and real reload. Add STROKE → CURRENT → STROKE, different hands, theme changes, switch during edit, late picker results, process loss on each side of commit, low storage, unknown schema, migration failure and rollback.
- T09–11 — protected aliases, alternates with stricter policies, different profiles and revoked access across all surfaces. Test no events by default. Use synthetic-only gap and stale-generation cases for optional behavior. Record deferred paths explicitly.
- T12 — real provider lifecycle with cancellation, missing provider and cross-Space ownership. T13 — 320/360/412 widths × 100/135/170% text, both hands and themes, real insets, TalkBack, keyboard, focus, reduced motion, contrast, visible alternatives, no clipping or overlap. Target ≥48 dp hit regions and attached tappable rows in stable order where geometry fails. CSS pixels are a proxy only. T16 requires actual pointer cancellation tests for any enabled gesture.
- Before physical testing require fresh independent read-only review of exact commit, artifact digest, manifest, evidence and recovery plan. Before any device action require explicit owner approval, supervision and USB. For this pre-experiment phase the owner expressly authorized the C12 directly. No product on the study device during observation. Verify stock recovery before selecting Home and restore stock Home, verify the product has stopped and undo changed settings afterward. No physical power button, reboot, unsafe kill or OEM bypass.
- On suitable hardware compare like-for-like against configured stock over ten ordinary tasks, including casual use. Alternate order, equal practice, tap-only neutral style and matched available content. Record time, actions, errors, recovery, setup effort, grip shifts, comfort, recall after one and seven days and preference separately. Measure cold/warm usability, jank, CPU, PSS, storage and idle energy on matched windows. Set thresholds after baseline, separate request latency from destination rendering and report measurement limits. C12 target is 3 GB, 360 × 800 dp before insets and 60 Hz. No performance claim from browser timing.

Any privacy leak, destructive edit, unreachable essential path or overlapping actionable targets blocks acceptance. Address broken stock escape, failed accessibility, persistence and consequential resource regressions before daily use. Record unfinished evidence honestly. Experiment 002 needs its own protocol.

### Design handoff still needed

ChatGPT leads CURRENT and Gemini leads STROKE. For each supply a normal launch and a failed or revoked target recovery with initial state, actions, feedback, focus, cancellation, Home/Back, lock, rotation, Recents, keyboard, stable elements and observable checks. Mark founder decisions separately from options. Use fictional content.

| Decision | Suggested starting point | Needed before |
|---|---|---|
| First use, empty layout and switching | Explicit choice with neutral previews, reversible starter per Space, no forced mapping | First-use and switch UI |
| Layout, hand profiles, capacity and editing | Share placements within a Space across manual hand geometries. Persist only confirmed geometry. Decide if hands instead need independent arrangements. Separate global rename/delete from local edits visibly. | Schema freeze and Shape |
| Retrieval, privacy and repair | Visible Everything and Actions, neutral protected seats, authenticated reveal, clear scope of Hide and optional pause. Confirm relock and replacement behavior. | Personal-object UI |
| Widgets and screen lock | Shared dedicated host first. Decide if residence must be local. Keep optional lock separate from recovery. | Widget ownership and permission design |
| Appearance and reach | Global tokens first. Decide defaults, per-Space overrides, motion, labels, seated reach and calibration after personal testing. | Visual acceptance |

The founder retains the production, physical validation and acceptance decisions. Research collection remains separately gated in [spec §7.3](../spec.md#73-collection-and-recovery-protocol).

## 8. Delivered candidate and supervised validation

**Build 005 · validation candidate.** The isolated Gradle root is [product](../../product/) and the application is `com.reflect.home` (5/005, Android 11+). Build from the repository root with `product/check.sh` using the cached toolchain recorded in STATE. It targets only the product build. A debug signature is for supervised validation only. Keep the separate test APK off normal installations. No schema predecessor exists. There is no collector or prototype data migration.

### First use

- Launch REFLECT from the current launcher before considering the Home role. Choose STROKE or CURRENT. Preview a six-app alphabetical starter when available, or start empty. **Everything** works before setup. Use **More** for the other Space, left/right arrangement, paper/night/system appearance, shared widgets, protected items, refresh and both Settings exits.
- Tap a seat to open its default or a collection. Tap an empty seat to add an object. **Shape** then two seats moves or swaps. Select the same occupied seat twice to edit. A held press or the visible Actions button in Everything also opens object controls. Ordinary reversible edits expose one undo until interruption or another edit.
- Use **Add** to save to the library or a seat. A shortcut requires Home access. Personal links use HTTPS, places can also use coordinates. Contacts are copied numbers with dial and message actions. Documents need retained read access. Review every replacement. Removing one seat leaves the object available. Deletion from REFLECT is global. Unavailable targets remain for repair.
- **Hide** is a presentation choice. **Private** requires a configured device credential and masks protected items within REFLECT. The system chooser, providers and destination apps are outside this boundary. **Pause** asks before opening. Neither Space observes behaviour. Optional screen locking is described below. Other gesture experiments, prediction and automated continuity remain deferred.

### Recovery and test order · supervised pre-experiment C12

1. Owner authorized this pre-experiment session on the primary C12 (RMX2189, Android 11). Pin the confirmed USB transport and stop on disconnect. Keep Build 004 stopped and Usage access off. Never launch, replace or clear the collector. Verify stock software lock and double-tap wake with the owner, exact reviewed product APK hashes and no prior product data at risk. Record original Home, settings and baseline. Verify the system Home picker and independent Settings route before installing or switching. Abort on any missing recovery route.
2. Keep stock selected. Only on a disposable fresh test install, verify both packages belong to the same active Android user with separate app UIDs and only disposable test data and run the separate synthetic test instrumentation targeting the product. It runs in the target process, so never run it while REFLECT is default Home. Require the exact message `PASS · 36 Android layouts and isolated SQLite recovery` from `com.reflect.home.test/com.reflect.home.test.ArcChecks`. Stop on any missing or failed result before role changes. For a reviewed in-place correction on that populated installation, leave stock selected, verify both processes stopped, confirm matching signer and hashes and update only the product. Reuse applicable unchanged suite evidence and retest affected paths. The fixture uses detached Android Views and a unique temporary database. It cannot verify real screen composition or TalkBack.
3. From stock Home open REFLECT as an app, choose each Space, place a harmless app, verify switching and both Settings routes. Check profile loss and interruption handling with synthetic fixtures wherever possible. Require a working exit after returning. Only then consider explicit owner selection of REFLECT in the system picker. Distinguish REFLECT from REFLECT Data Collector by label and verify the exact resolved component before automation. Keep stock available.
4. Rehearse §7 journeys, with cancellations, Home repeats, unlock, text and keyboard changes, named profile states, service availability, real grants, pinning, denied widget bind, reconfiguration, restart and stock comparisons. Use only consented disposable objects. Record non-sensitive counts, duration, frame and resource summaries. No screenshots, raw content, device IDs, or private provider details in Git.
5. On a dead end, privacy leak, lost state, instability, owner request or disconnection, stop. Restore the original Home through system Settings or the external Home picker. Confirm visually and twice by resolution before stopping REFLECT. Restore changed settings, verify shutdown and remove only authorized disposable fixtures. No forced teardown of active Home, power button, reboot, OEM bypass or automatic uninstall. Follow the same restoration at normal close. If the product PID persists after repeated stock checks, use the verified product App info page for owner-supervised Force stop and check again. On USB loss use shade → Settings → Default apps → Home app → System Launcher and reconnect to verify. The stock lock shortcut may be unavailable from REFLECT. Keep the shade accessible and double-tap wake verified. With owner approval remove the separate test packages before future study setup and reconcile the catalogue under spec §7.3. All validation precedes the future approved cut.

### Optional screen lock · 1 January 2027

The stock Home gesture belongs to stock. The owner-confirmed separate lock app did not put this phone to sleep in the test. No app is trusted by name. The owner authorized only an optional [force-lock policy](https://developer.android.com/reference/android/app/admin/DevicePolicyManager#lockNow()). It requires strong authentication after locking. No screen reading, activation on launch, automated locks or grant via ADB. Android protects the empty receiver with BIND_DEVICE_ADMIN. [Deactivate before uninstalling](https://developer.android.com/work/device-admin).

- Stock stays default. Reconfirm USB, sufficient battery, shade Settings, credential knowledge and double-tap wake. Verify the product-only update, inactive admin and exact compiled policy. Abort on any extra policy, unclear confirmation or lost recovery path.
- More → Screen lock → Review activation in Android. Owner approves Android's prompt personally. One permitted lock test by double-tapping the clock, or use the visible Lock screen now option instead. Never use the power button. Owner double-taps wake and enters the credential privately. No device automation during credential entry.
- Deactivate immediately in More → Screen lock. On any failure use Settings → Security → Device admin apps → REFLECT screen lock → Deactivate. Verify inactive in Android and in the launcher before safe close under §8. Do not leave admin enabled, uninstall or replace an active admin. No change to the collector or research.
