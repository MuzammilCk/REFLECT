package com.reflect.launcher

private fun requireCheck(condition: Boolean, message: () -> String) {
    if (!condition) {
        throw AssertionError(message())
    }
}

private fun scan(
    wallMs: Long,
    elapsedMs: Long,
    profiles: List<ProfileScanOutcome>,
    profilesAvailable: Boolean = true,
    forceSnapshot: Boolean = false,
    timezoneId: String = "Asia/Kolkata",
    utcOffsetMs: Int = 19_800_000,
    bootCount: Int? = 7,
): CatalogueScanInput = CatalogueScanInput(
    effectiveWallMs = wallMs,
    effectiveElapsedRealtimeMs = elapsedMs,
    timezoneId = timezoneId,
    utcOffsetMs = utcOffsetMs,
    bootCount = bootCount,
    profilesAvailable = profilesAvailable,
    profiles = profiles,
    forceSnapshot = forceSnapshot,
)

private fun entry(
    pkg: String,
    cls: String,
    label: String?,
    serial: Long? = 0L,
): RawCatalogueEntry = RawCatalogueEntry(
    packageName = pkg,
    className = cls,
    userSerial = serial,
    rawLabel = label,
)

private fun checkAppIdFormatAndSerialNormalization() {
    requireCheck(CatalogueLogic.buildAppId("com.example.a", "com.example.a.Main", 0L) == "com.example.a/com.example.a.Main@u0") {
        "Expected @u0 app_id"
    }
    requireCheck(CatalogueLogic.buildAppId("com.example.a", "com.example.a.Main", 10L) == "com.example.a/com.example.a.Main@u10") {
        "Expected @u10 app_id"
    }
    requireCheck(CatalogueLogic.buildAppId("com.example.a", "com.example.a.Main", null) == "com.example.a/com.example.a.Main@u_unknown") {
        "Null serial must map to @u_unknown"
    }
    requireCheck(CatalogueLogic.buildAppId("com.example.a", "com.example.a.Main", -1L) == "com.example.a/com.example.a.Main@u_unknown") {
        "Negative serial must map to @u_unknown"
    }
    requireCheck(CatalogueLogic.normalizeUserSerial(-5L) == null) {
        "Negative serial must normalize to null"
    }
}

private fun checkInitialAddedUpdatedRemovedAndNoOp() {
    val history = ArrayList<CatalogueEntryRecord>()

    // Scan 1: INITIAL
    val d1 = CatalogueLogic.diffCatalogue(
        previousHistory = history,
        scan = scan(
            wallMs = 1_000L,
            elapsedMs = 100L,
            profiles = listOf(
                ProfileScanOutcome(
                    userSerial = 0L,
                    entries = listOf(
                        entry("com.example.z", "com.example.z.Main", "zeta"),
                        entry("com.example.a", "com.example.a.Main", "Alpha"),
                        entry("com.example.m", "com.example.m.Main", "Middle"),
                    ),
                ),
            ),
        ),
    )
    requireCheck(d1.catalogueSeq == 1L && d1.changed && !d1.hasGap) { "Expected INITIAL seq=1 with no gap" }
    requireCheck(d1.rows.size == 3) { "Expected 3 INITIAL rows, got ${d1.rows.size}" }
    requireCheck(d1.rows.all { it.changeType == CatalogueLogic.CHANGE_INITIAL && it.isLaunchable == 1 }) {
        "All seq=1 rows must be INITIAL with isLaunchable=1"
    }
    requireCheck(d1.rows.map { it.historicalLabel } == listOf("Alpha", "Middle", "zeta")) {
        "Expected case-insensitive alphabetical ordering, got ${d1.rows.map { it.historicalLabel }}"
    }
    requireCheck(d1.rows.all { it.bootCount == 7 && it.timezoneId == "Asia/Kolkata" && it.utcOffsetMs == 19_800_000 }) {
        "Metadata fields must propagate to rows"
    }
    history.addAll(d1.rows)

    // Scan 2: unchanged no-op (no spurious seq bump)
    val d2 = CatalogueLogic.diffCatalogue(
        previousHistory = history,
        scan = scan(
            wallMs = 2_000L,
            elapsedMs = 200L,
            profiles = listOf(
                ProfileScanOutcome(
                    userSerial = 0L,
                    entries = listOf(
                        entry("com.example.a", "com.example.a.Main", "Alpha"),
                        entry("com.example.m", "com.example.m.Main", "Middle"),
                        entry("com.example.z", "com.example.z.Main", "zeta"),
                    ),
                ),
            ),
        ),
    )
    requireCheck(d2.catalogueSeq == null && d2.rows.isEmpty() && !d2.changed && !d2.hasGap) {
        "Unchanged scan must emit zero rows and not bump catalogueSeq"
    }

    // Scan 3: ADDED + UPDATED (label rename) + REMOVED
    val d3 = CatalogueLogic.diffCatalogue(
        previousHistory = history,
        scan = scan(
            wallMs = 3_000L,
            elapsedMs = 300L,
            profiles = listOf(
                ProfileScanOutcome(
                    userSerial = 0L,
                    entries = listOf(
                        entry("com.example.a", "com.example.a.Main", "Alpha Renamed"),
                        entry("com.example.b", "com.example.b.Main", "Beta"),
                        entry("com.example.z", "com.example.z.Main", "zeta"),
                    ),
                ),
            ),
        ),
    )
    requireCheck(d3.catalogueSeq == 2L && d3.changed && !d3.hasGap) { "Expected diff seq=2" }
    requireCheck(d3.rows.size == 3) { "Expected 3 delta rows, got ${d3.rows.size}" }
    val byPkg = d3.rows.associateBy { it.packageName }
    requireCheck(byPkg["com.example.a"]?.changeType == CatalogueLogic.CHANGE_UPDATED && byPkg["com.example.a"]?.historicalLabel == "Alpha Renamed" && byPkg["com.example.a"]?.isLaunchable == 1) {
        "Expected UPDATED Alpha Renamed"
    }
    requireCheck(byPkg["com.example.b"]?.changeType == CatalogueLogic.CHANGE_ADDED && byPkg["com.example.b"]?.isLaunchable == 1) {
        "Expected ADDED Beta"
    }
    requireCheck(byPkg["com.example.m"]?.changeType == CatalogueLogic.CHANGE_REMOVED && byPkg["com.example.m"]?.isLaunchable == 0 && byPkg["com.example.m"]?.historicalLabel == "Middle") {
        "Expected REMOVED Middle with isLaunchable=0"
    }
    history.addAll(d3.rows)

    // Scan 4: re-add previously removed app
    val d4 = CatalogueLogic.diffCatalogue(
        previousHistory = history,
        scan = scan(
            wallMs = 4_000L,
            elapsedMs = 400L,
            profiles = listOf(
                ProfileScanOutcome(
                    userSerial = 0L,
                    entries = listOf(
                        entry("com.example.a", "com.example.a.Main", "Alpha Renamed"),
                        entry("com.example.b", "com.example.b.Main", "Beta"),
                        entry("com.example.m", "com.example.m.Main", "Middle"),
                        entry("com.example.z", "com.example.z.Main", "zeta"),
                    ),
                ),
            ),
        ),
    )
    requireCheck(d4.catalogueSeq == 3L && d4.rows.size == 1 && d4.rows[0].changeType == CatalogueLogic.CHANGE_ADDED) {
        "Re-added app must emit ADDED"
    }
}

private fun checkDuplicateLabelsAndMissingLabelAndUnknownSerial() {
    val d1 = CatalogueLogic.diffCatalogue(
        previousHistory = emptyList(),
        scan = scan(
            wallMs = 1_000L,
            elapsedMs = 100L,
            bootCount = null,
            profiles = listOf(
                ProfileScanOutcome(
                    userSerial = 0L,
                    entries = listOf(
                        entry("com.example.one", "com.example.one.Main", "Notes", 0L),
                        entry("com.example.one", "com.example.one.Alt", "Notes", 0L),
                        entry("com.example.two", "com.example.two.Main", "Notes", 0L),
                        entry("com.example.blank", "com.example.blank.Main", "   ", 0L),
                        entry("com.example.null", "com.example.null.Main", null, 0L),
                    ),
                ),
                ProfileScanOutcome(
                    userSerial = 10L,
                    entries = listOf(
                        entry("com.example.one", "com.example.one.Main", "Notes", 10L),
                    ),
                ),
                ProfileScanOutcome(
                    userSerial = null,
                    entries = listOf(
                        entry("com.example.one", "com.example.one.Main", "Notes", null),
                        entry("com.example.neg", "com.example.neg.Main", "", -3L),
                    ),
                ),
            ),
        ),
    )

    requireCheck(d1.rows.size == 8) { "All 8 distinct identities must be preserved, got ${d1.rows.size}" }
    requireCheck(d1.rows.map { it.appId }.toSet().size == 8) { "All 8 app_ids must be unique" }
    requireCheck(d1.rows.all { it.bootCount == null }) { "Nullable bootCount must remain null" }

    val notesOrder = d1.rows.filter { it.historicalLabel == "Notes" }.map { it.appId }
    requireCheck(
        notesOrder == listOf(
            "com.example.one/com.example.one.Alt@u0",
            "com.example.one/com.example.one.Main@u0",
            "com.example.one/com.example.one.Main@u10",
            "com.example.one/com.example.one.Main@u_unknown",
            "com.example.two/com.example.two.Main@u0",
        ),
    ) {
        "Unexpected tie-break order for duplicate Notes label: $notesOrder"
    }

    val blankRow = d1.rows.single { it.packageName == "com.example.blank" }
    requireCheck(blankRow.historicalLabel == "com.example.blank" && blankRow.gapNote == CatalogueLogic.GAP_MISSING_LABEL) {
        "Blank label must fall back to packageName with missingLabel gap: $blankRow"
    }

    val nullLabelRow = d1.rows.single { it.packageName == "com.example.null" }
    requireCheck(nullLabelRow.historicalLabel == "com.example.null" && nullLabelRow.gapNote == CatalogueLogic.GAP_MISSING_LABEL) {
        "Null label must fall back to packageName with missingLabel gap: $nullLabelRow"
    }

    val unknownSerialRow = d1.rows.single { it.appId == "com.example.one/com.example.one.Main@u_unknown" }
    requireCheck(unknownSerialRow.userSerial == null && unknownSerialRow.gapNote == CatalogueLogic.GAP_PROFILE_SERIAL_UNKNOWN) {
        "Unknown serial must remain null (never 0) with profileSerialUnknown: $unknownSerialRow"
    }

    val negAndEmptyRow = d1.rows.single { it.packageName == "com.example.neg" }
    requireCheck(
        negAndEmptyRow.userSerial == null &&
            negAndEmptyRow.appId == "com.example.neg/com.example.neg.Main@u_unknown" &&
            negAndEmptyRow.historicalLabel == "com.example.neg" &&
            negAndEmptyRow.gapNote == "${CatalogueLogic.GAP_MISSING_LABEL},${CatalogueLogic.GAP_PROFILE_SERIAL_UNKNOWN}",
    ) {
        "Negative serial + empty label must emit both gap notes: $negAndEmptyRow"
    }

    // Re-scanning identical missing-label entry must NOT emit a spurious UPDATED.
    val dNoOp = CatalogueLogic.diffCatalogue(
        previousHistory = d1.rows,
        scan = scan(
            wallMs = 2_000L,
            elapsedMs = 200L,
            bootCount = null,
            profiles = listOf(
                ProfileScanOutcome(
                    userSerial = 0L,
                    entries = listOf(
                        entry("com.example.one", "com.example.one.Main", "Notes", 0L),
                        entry("com.example.one", "com.example.one.Alt", "Notes", 0L),
                        entry("com.example.two", "com.example.two.Main", "Notes", 0L),
                        entry("com.example.blank", "com.example.blank.Main", "", 0L),
                        entry("com.example.null", "com.example.null.Main", null, 0L),
                    ),
                ),
                ProfileScanOutcome(
                    userSerial = 10L,
                    entries = listOf(entry("com.example.one", "com.example.one.Main", "Notes", 10L)),
                ),
                ProfileScanOutcome(
                    userSerial = null,
                    entries = listOf(
                        entry("com.example.one", "com.example.one.Main", "Notes", null),
                        entry("com.example.neg", "com.example.neg.Main", null, -1L),
                    ),
                ),
            ),
        ),
    )
    requireCheck(dNoOp.rows.isEmpty() && dNoOp.catalogueSeq == null) { "Expected no-op after identical missing labels" }

    // The first complete known-boot scan replaces the earlier unknown-boot set.
    val dLabelFound = CatalogueLogic.diffCatalogue(
        previousHistory = d1.rows,
        scan = scan(
            wallMs = 3_000L,
            elapsedMs = 300L,
            profiles = listOf(
                ProfileScanOutcome(
                    userSerial = 0L,
                    entries = listOf(
                        entry("com.example.one", "com.example.one.Main", "Notes", 0L),
                        entry("com.example.one", "com.example.one.Alt", "Notes", 0L),
                        entry("com.example.two", "com.example.two.Main", "Notes", 0L),
                        entry("com.example.blank", "com.example.blank.Main", "Blank Now Named", 0L),
                        entry("com.example.null", "com.example.null.Main", null, 0L),
                    ),
                ),
            ),
        ),
    )
    check(dLabelFound.rows.size == 5 && dLabelFound.rows.all {
        it.changeType == CatalogueLogic.CHANGE_SNAPSHOT && it.userSerial == 0L &&
            "completeSnapshot:5" in it.gapNote.orEmpty()
    })
    check(dLabelFound.rows.single { it.historicalLabel == "Blank Now Named" }.gapNote == "completeSnapshot:5")
    // With a comparable baseline, regaining the label remains a single delta.
    val comparable = d1.rows.filter { it.userSerial == 0L }.map { it.copy(bootCount = 7) }
    val renamed = CatalogueLogic.diffCatalogue(comparable, scan(3_000L, 300L, listOf(
        ProfileScanOutcome(0, dLabelFound.rows.map {
            entry(it.packageName, it.className, it.historicalLabel, 0)
        })
    ))).rows.single()
    check(renamed.changeType == CatalogueLogic.CHANGE_UPDATED &&
        renamed.historicalLabel == "Blank Now Named" && renamed.gapNote == null)
}

private fun checkPartialProfileFailureAndUnavailableProfilesNeverRemoveApps() {
    val history = ArrayList<CatalogueEntryRecord>()

    // First scan fails completely (profilesUnavailable)
    val dFail0 = CatalogueLogic.diffCatalogue(
        previousHistory = history,
        scan = scan(wallMs = 500L, elapsedMs = 50L, profilesAvailable = false, profiles = emptyList()),
    )
    requireCheck(dFail0.catalogueSeq == 1L && dFail0.hasGap && !dFail0.changed) { "Expected GAP on initial unavailable scan" }
    requireCheck(
        dFail0.rows.size == 1 &&
            dFail0.rows[0].changeType == CatalogueLogic.CHANGE_GAP &&
            dFail0.rows[0].appId == CatalogueLogic.GAP_APP_ID &&
            dFail0.rows[0].packageName == "" &&
            dFail0.rows[0].className == "" &&
            dFail0.rows[0].historicalLabel == "" &&
            dFail0.rows[0].isLaunchable == null &&
            dFail0.rows[0].gapNote == CatalogueLogic.GAP_PROFILES_UNAVAILABLE,
    ) {
        "Unexpected GAP row shape: ${dFail0.rows}"
    }
    history.addAll(dFail0.rows)

    val beforeInitial = CatalogueLogic.reconstructAtWallMsWithStatus(history, 500L)
    requireCheck(beforeInitial.candidates.isEmpty() && beforeInitial.status == CatalogueLogic.STATUS_NO_CATALOGUE_AT_TIME) {
        "GAP-only history must report noCatalogueAtTime"
    }

    // First readable scan must still emit INITIAL.
    val d1 = CatalogueLogic.diffCatalogue(
        previousHistory = history,
        scan = scan(
            wallMs = 1_000L,
            elapsedMs = 100L,
            profiles = listOf(
                ProfileScanOutcome(
                    userSerial = 0L,
                    entries = listOf(
                        entry("com.example.p0a", "com.example.p0a.Main", "P0A", 0L),
                        entry("com.example.p0b", "com.example.p0b.Main", "P0B", 0L),
                    ),
                ),
                ProfileScanOutcome(
                    userSerial = 10L,
                    entries = listOf(
                        entry("com.example.w1", "com.example.w1.Main", "Work1", 10L),
                        entry("com.example.w2", "com.example.w2.Main", "Work2", 10L),
                    ),
                ),
            ),
        ),
    )
    requireCheck(d1.catalogueSeq == 2L && d1.rows.all { it.changeType == CatalogueLogic.CHANGE_INITIAL }) {
        "First readable scan after initial GAP must emit INITIAL"
    }
    history.addAll(d1.rows)

    // Profile 0 readable (p0b removed, p0c added); Profile 10 FAILS; unknown profile FAILS.
    val d2 = CatalogueLogic.diffCatalogue(
        previousHistory = history,
        scan = scan(
            wallMs = 2_000L,
            elapsedMs = 200L,
            profiles = listOf(
                ProfileScanOutcome(
                    userSerial = 0L,
                    entries = listOf(
                        entry("com.example.p0a", "com.example.p0a.Main", "P0A", 0L),
                        entry("com.example.p0c", "com.example.p0c.Main", "P0C", 0L),
                    ),
                ),
                ProfileScanOutcome(userSerial = 10L, readSucceeded = false),
                ProfileScanOutcome(userSerial = null, readSucceeded = false),
            ),
        ),
    )
    requireCheck(d2.catalogueSeq == 3L && d2.hasGap && d2.changed) { "Expected partial-failure diff with GAP and changes" }
    requireCheck(d2.rows.none { it.userSerial == 10L && it.changeType == CatalogueLogic.CHANGE_REMOVED }) {
        "CRITICAL: failed profile 10 must NEVER emit REMOVED rows"
    }
    val removed = d2.rows.filter { it.changeType == CatalogueLogic.CHANGE_REMOVED }
    val added = d2.rows.filter { it.changeType == CatalogueLogic.CHANGE_ADDED }
    val gaps = d2.rows.filter { it.changeType == CatalogueLogic.CHANGE_GAP }
    requireCheck(removed.map { it.packageName } == listOf("com.example.p0b")) { "Expected only p0b removed" }
    requireCheck(added.map { it.packageName } == listOf("com.example.p0c")) { "Expected only p0c added" }
    requireCheck(
        gaps.map { it.gapNote }.toSet() == setOf(
            "profileReadFailed:10",
            "profileReadFailed:unknown",
        ),
    ) {
        "Expected exact profileReadFailed GAP notes, got ${gaps.map { it.gapNote }}"
    }
    requireCheck(gaps.all { it.isLaunchable == null && it.appId == CatalogueLogic.GAP_APP_ID }) {
        "GAP rows must have isLaunchable=null and appId=__gap__"
    }
    history.addAll(d2.rows)

    // Reconstructed state must still contain Work1 and Work2!
    val recAfterPartial = CatalogueLogic.reconstructAtSeqWithStatus(history, 3L)
    requireCheck(recAfterPartial.status == CatalogueLogic.STATUS_OK_WITH_GAPS) { "Expected okWithGaps status" }
    requireCheck(
        recAfterPartial.candidates.map { it.packageName } == listOf(
            "com.example.p0a",
            "com.example.p0c",
            "com.example.w1",
            "com.example.w2",
        ),
    ) {
        "Work apps must remain preserved after failed read: ${recAfterPartial.candidates.map { it.packageName }}"
    }

    // Empty profiles list must emit profilesUnavailable and preserve all apps.
    val dEmpty = CatalogueLogic.diffCatalogue(
        previousHistory = history,
        scan = scan(wallMs = 2_500L, elapsedMs = 250L, profiles = emptyList()),
    )
    requireCheck(dEmpty.rows.size == 1 && dEmpty.rows[0].gapNote == CatalogueLogic.GAP_PROFILES_UNAVAILABLE) {
        "Empty profile list must emit profilesUnavailable GAP"
    }
    requireCheck(dEmpty.rows.none { it.changeType == CatalogueLogic.CHANGE_REMOVED }) {
        "Empty profile list must NEVER mark apps REMOVED"
    }
    history.addAll(dEmpty.rows)

    // Cleanly reading profile 10 with zero entries DOES remove Work1 and Work2.
    val dCleanEmptyP10 = CatalogueLogic.diffCatalogue(
        previousHistory = history,
        scan = scan(
            wallMs = 3_000L,
            elapsedMs = 300L,
            profiles = listOf(
                ProfileScanOutcome(userSerial = 10L, entries = emptyList(), readSucceeded = true),
            ),
        ),
    )
    requireCheck(
        dCleanEmptyP10.rows.size == 2 &&
            dCleanEmptyP10.rows.all { it.changeType == CatalogueLogic.CHANGE_REMOVED && it.userSerial == 10L },
    ) {
        "Cleanly enumerated empty profile 10 must remove its prior entries without touching profile 0"
    }
}

private fun checkPointInTimeReconstructionZeroFutureLeakage() {
    val history = ArrayList<CatalogueEntryRecord>()

    // seq 1 @ wall=10_000: Alpha, Beta
    val d1 = CatalogueLogic.diffCatalogue(
        previousHistory = history,
        scan = scan(
            wallMs = 10_000L,
            elapsedMs = 1_000L,
            profiles = listOf(
                ProfileScanOutcome(
                    userSerial = 0L,
                    entries = listOf(
                        entry("com.example.alpha", "com.example.alpha.Main", "Alpha", 0L),
                        entry("com.example.beta", "com.example.beta.Main", "Beta", 0L),
                    ),
                ),
            ),
        ),
    )
    history.addAll(d1.rows)

    // seq 2 @ wall=20_000: Alpha renamed to "Alpha v2", Beta removed, Gamma added
    val d2 = CatalogueLogic.diffCatalogue(
        previousHistory = history,
        scan = scan(
            wallMs = 20_000L,
            elapsedMs = 2_000L,
            profiles = listOf(
                ProfileScanOutcome(
                    userSerial = 0L,
                    entries = listOf(
                        entry("com.example.alpha", "com.example.alpha.Main", "Alpha v2", 0L),
                        entry("com.example.gamma", "com.example.gamma.Main", "Gamma", 0L),
                    ),
                ),
            ),
        ),
    )
    history.addAll(d2.rows)

    // Before INITIAL: strictly empty + noCatalogueAtTime (zero backward leakage!)
    val beforeSeq = CatalogueLogic.reconstructAtSeqWithStatus(history, 0L)
    requireCheck(beforeSeq.candidates.isEmpty() && beforeSeq.status == CatalogueLogic.STATUS_NO_CATALOGUE_AT_TIME && beforeSeq.targetSeq == null) {
        "seq=0 must return empty and noCatalogueAtTime"
    }
    val beforeWall = CatalogueLogic.reconstructAtWallMsWithStatus(history, 9_999L)
    requireCheck(beforeWall.candidates.isEmpty() && beforeWall.status == CatalogueLogic.STATUS_NO_CATALOGUE_AT_TIME && beforeWall.targetSeq == null) {
        "wallMs before INITIAL must never leak future catalogue"
    }

    // At seq 1 / wall 10_000..19_999: original labels, Beta present, Gamma absent
    val atSeq1 = CatalogueLogic.reconstructAtSeq(history, 1L)
    val atWallExact1 = CatalogueLogic.reconstructAtWallMs(history, 10_000L)
    val atWallMid = CatalogueLogic.reconstructAtWallMs(history, 19_999L)
    val expected1 = listOf("Alpha", "Beta")
    requireCheck(atSeq1.map { it.historicalLabel } == expected1) { "seq=1 leaked future data: $atSeq1" }
    requireCheck(atWallExact1 == atSeq1) { "wallMs==10_000 must match seq=1" }
    requireCheck(atWallMid == atSeq1) { "wallMs==19_999 must match seq=1" }

    // At seq 2 / wall 20_000+: renamed label, Beta removed, Gamma present
    val atSeq2 = CatalogueLogic.reconstructAtSeq(history, 2L)
    val atWall2 = CatalogueLogic.reconstructAtWallMs(history, 20_000L)
    val atWallLater = CatalogueLogic.reconstructAtWallMs(history, 99_999L)
    val expected2 = listOf("Alpha v2", "Gamma")
    requireCheck(atSeq2.map { it.historicalLabel } == expected2) { "Unexpected seq=2 candidates: $atSeq2" }
    requireCheck(atWall2 == atSeq2 && atWallLater == atSeq2) { "wallMs >= 20_000 must match seq=2" }
}

private fun checkSnapshotPreservesUnreadableProfileEntries() {
    val history = ArrayList<CatalogueEntryRecord>()

    val d1 = CatalogueLogic.diffCatalogue(
        previousHistory = history,
        scan = scan(
            wallMs = 1_000L,
            elapsedMs = 100L,
            profiles = listOf(
                ProfileScanOutcome(
                    userSerial = 0L,
                    entries = listOf(
                        entry("com.example.p0old", "com.example.p0old.Main", "P0Old", 0L),
                    ),
                ),
                ProfileScanOutcome(
                    userSerial = 10L,
                    entries = listOf(
                        entry("com.example.w1", "com.example.w1.Main", "Work1", 10L),
                    ),
                ),
            ),
        ),
    )
    history.addAll(d1.rows)

    // Explicit SNAPSHOT after recovery: profile 0 succeeded with P0New, profile 10 failed.
    val dSnap = CatalogueLogic.diffCatalogue(
        previousHistory = history,
        scan = scan(
            wallMs = 2_000L,
            elapsedMs = 200L,
            forceSnapshot = true,
            profiles = listOf(
                ProfileScanOutcome(
                    userSerial = 0L,
                    entries = listOf(
                        entry("com.example.p0new", "com.example.p0new.Main", "P0New", 0L),
                    ),
                ),
                ProfileScanOutcome(userSerial = 10L, readSucceeded = false),
            ),
        ),
    )
    requireCheck(dSnap.rows.any { it.changeType == CatalogueLogic.CHANGE_SNAPSHOT && it.packageName == "com.example.p0new" }) {
        "Expected SNAPSHOT row for p0new"
    }
    requireCheck(dSnap.rows.none { it.userSerial == 10L && it.changeType == CatalogueLogic.CHANGE_REMOVED }) {
        "SNAPSHOT must not mark unreadable profile 10 entries REMOVED"
    }
    history.addAll(dSnap.rows)

    val rec = CatalogueLogic.reconstructAtSeqWithStatus(history, dSnap.catalogueSeq!!)
    requireCheck(rec.status == CatalogueLogic.STATUS_OK_WITH_GAPS) { "Expected okWithGaps after partial SNAPSHOT" }
    requireCheck(rec.candidates.map { it.packageName } == listOf("com.example.p0new", "com.example.w1")) {
        "SNAPSHOT must replace profile 0 cleanly while preserving unreadable profile 10: ${rec.candidates}"
    }
}

private fun checkDeterminismAcrossPermutations() {
    val entriesP0 = listOf(
        entry("com.example.c", "com.example.c.Main", "Same", 0L),
        entry("com.example.a", "com.example.a.Main", "same", 0L),
        entry("com.example.b", "com.example.b.Alt", "Same", 0L),
        entry("com.example.b", "com.example.b.Main", "Same", 0L),
    )
    val entriesP10 = listOf(
        entry("com.example.a", "com.example.a.Main", "same", 10L),
        entry("com.example.z", "com.example.z.Main", null, 10L),
    )

    val forward = CatalogueLogic.diffCatalogue(
        previousHistory = emptyList(),
        scan = scan(
            wallMs = 1_000L,
            elapsedMs = 100L,
            profiles = listOf(
                ProfileScanOutcome(0L, entriesP0),
                ProfileScanOutcome(10L, entriesP10),
                ProfileScanOutcome(20L, readSucceeded = false),
            ),
        ),
    )
    val reversed = CatalogueLogic.diffCatalogue(
        previousHistory = emptyList(),
        scan = scan(
            wallMs = 1_000L,
            elapsedMs = 100L,
            profiles = listOf(
                ProfileScanOutcome(20L, readSucceeded = false),
                ProfileScanOutcome(10L, entriesP10.reversed()),
                ProfileScanOutcome(0L, entriesP0.reversed()),
            ),
        ),
    )
    requireCheck(forward.rows == reversed.rows) {
        "diffCatalogue must be identical regardless of input order"
    }

    val delta = CatalogueLogic.diffCatalogue(
        previousHistory = forward.rows,
        scan = scan(
            wallMs = 2_000L,
            elapsedMs = 200L,
            profiles = listOf(
                ProfileScanOutcome(
                    0L,
                    listOf(
                        entry("com.example.a", "com.example.a.Main", "Renamed A", 0L),
                        entry("com.example.d", "com.example.d.Main", "Added D", 0L),
                    ),
                ),
            ),
        ),
    )
    val combined = forward.rows + delta.rows
    val recForwardSeq = CatalogueLogic.reconstructAtSeq(combined, 2L)
    val recReversedSeq = CatalogueLogic.reconstructAtSeq(combined.reversed(), 2L)
    requireCheck(recForwardSeq == recReversedSeq) { "reconstructAtSeq must be deterministic across history order" }

    val recForwardWall = CatalogueLogic.reconstructAtWallMs(combined, 2_000L)
    val recReversedWall = CatalogueLogic.reconstructAtWallMs(combined.reversed(), 2_000L)
    requireCheck(recForwardWall == recReversedWall) { "reconstructAtWallMs must be deterministic across history order" }
    requireCheck(recForwardWall == recForwardSeq) { "reconstructAtWallMs and reconstructAtSeq must match at seq 2" }
}

private fun rawRecord(
    seq: Long,
    wallMs: Long,
    elapsedMs: Long,
    changeType: String,
    pkg: String,
    cls: String,
    label: String,
    serial: Long? = 0L,
    isLaunchable: Int? = 1,
    gapNote: String? = null,
): CatalogueEntryRecord = CatalogueEntryRecord(
    catalogueSeq = seq,
    effectiveWallMs = wallMs,
    effectiveElapsedRealtimeMs = elapsedMs,
    changeType = changeType,
    appId = CatalogueLogic.buildAppId(pkg, cls, serial),
    packageName = pkg,
    className = cls,
    userSerial = CatalogueLogic.normalizeUserSerial(serial),
    historicalLabel = label,
    isLaunchable = isLaunchable,
    timezoneId = "Asia/Kolkata",
    utcOffsetMs = 19_800_000,
    bootCount = 7,
    gapNote = gapNote,
)

private fun checkOutOfOrderFutureBatchExcludedAtWallMs() {
    // Exact V02 repro: (1, 100, A), (2, 300, B), (3, 150, C) queried at atWallMs = 200.
    val history = listOf(
        rawRecord(1L, 100L, 10L, CatalogueLogic.CHANGE_INITIAL, "com.example.a", "com.example.a.Main", "Alpha"),
        rawRecord(2L, 300L, 30L, CatalogueLogic.CHANGE_ADDED, "com.example.b", "com.example.b.Secret", "BetaSecret"),
        rawRecord(3L, 150L, 20L, CatalogueLogic.CHANGE_ADDED, "com.example.c", "com.example.c.Main", "Gamma"),
    )

    val rec = CatalogueLogic.reconstructAtWallMsWithStatus(history, 200L)
    requireCheck(rec.targetSeq == 3L) { "Expected targetSeq=3, got ${rec.targetSeq}" }
    requireCheck(rec.candidates.map { it.packageName } == listOf("com.example.a", "com.example.c")) {
        "V02: future batch (2, 300, B) must be excluded at wallMs=200, got ${rec.candidates}"
    }
    requireCheck(rec.status == CatalogueLogic.STATUS_OK_WITH_GAPS) {
        "Expected okWithGaps when an earlier-seq future batch is excluded, got ${rec.status}"
    }
    requireCheck(rec.gapNotes == listOf("outOfOrderFutureBatchExcluded")) {
        "Expected fixed gap note outOfOrderFutureBatchExcluded, got ${rec.gapNotes}"
    }
    val joinedNotes = rec.gapNotes.joinToString(",")
    requireCheck(
        !joinedNotes.contains("com.example.b") &&
            !joinedNotes.contains("Secret") &&
            !joinedNotes.contains("BetaSecret"),
    ) {
        "Gap notes must not leak excluded app identity: $joinedNotes"
    }

    // Order independence across reversed history rows.
    val recReversed = CatalogueLogic.reconstructAtWallMsWithStatus(history.reversed(), 200L)
    requireCheck(recReversed == rec) { "reconstructAtWallMsWithStatus must be order-independent" }

    // reconstructAtSeqWithStatus remains unchanged (seq=3 replays seq 1, 2, 3).
    val recBySeq = CatalogueLogic.reconstructAtSeqWithStatus(history, 3L)
    requireCheck(recBySeq.candidates.map { it.packageName } == listOf("com.example.a", "com.example.b", "com.example.c")) {
        "reconstructAtSeqWithStatus must remain unchanged and include seq 1..3"
    }
    requireCheck(recBySeq.status == CatalogueLogic.STATUS_OK && recBySeq.gapNotes.isEmpty()) {
        "reconstructAtSeqWithStatus must stay ok with empty gapNotes"
    }

    // Normal monotonic sequences still return status == ok with empty gapNotes.
    val monotonic = listOf(
        rawRecord(1L, 100L, 10L, CatalogueLogic.CHANGE_INITIAL, "com.example.a", "com.example.a.Main", "Alpha"),
        rawRecord(2L, 200L, 20L, CatalogueLogic.CHANGE_ADDED, "com.example.b", "com.example.b.Main", "Beta"),
        rawRecord(3L, 300L, 30L, CatalogueLogic.CHANGE_ADDED, "com.example.c", "com.example.c.Main", "Gamma"),
    )
    val monoAt200 = CatalogueLogic.reconstructAtWallMsWithStatus(monotonic, 200L)
    requireCheck(monoAt200.targetSeq == 2L) { "Expected monotonic targetSeq=2, got ${monoAt200.targetSeq}" }
    requireCheck(monoAt200.candidates.map { it.packageName } == listOf("com.example.a", "com.example.b")) {
        "Unexpected monotonic candidates: ${monoAt200.candidates}"
    }
    requireCheck(monoAt200.status == CatalogueLogic.STATUS_OK && monoAt200.gapNotes.isEmpty()) {
        "Normal monotonic sequence must return status=ok with empty gapNotes: $monoAt200"
    }

    // Before earliest eligible batch: noCatalogueAtTime.
    val beforeAll = CatalogueLogic.reconstructAtWallMsWithStatus(history, 99L)
    requireCheck(beforeAll.targetSeq == null && beforeAll.candidates.isEmpty() && beforeAll.status == CatalogueLogic.STATUS_NO_CATALOGUE_AT_TIME) {
        "Expected noCatalogueAtTime before earliest batch"
    }

    // Multi-row batch where one row is <= atWallMs and another is > atWallMs must be excluded as a whole.
    val mixedBatch = listOf(
        rawRecord(1L, 100L, 10L, CatalogueLogic.CHANGE_INITIAL, "com.example.a", "com.example.a.Main", "Alpha"),
        rawRecord(2L, 180L, 20L, CatalogueLogic.CHANGE_ADDED, "com.example.d", "com.example.d.Main", "Delta"),
        rawRecord(2L, 250L, 25L, CatalogueLogic.CHANGE_ADDED, "com.example.e", "com.example.e.Main", "Epsilon"),
        rawRecord(3L, 190L, 30L, CatalogueLogic.CHANGE_ADDED, "com.example.c", "com.example.c.Main", "Gamma"),
    )
    val recMixed = CatalogueLogic.reconstructAtWallMsWithStatus(mixedBatch, 200L)
    requireCheck(recMixed.candidates.map { it.packageName } == listOf("com.example.a", "com.example.c")) {
        "Mixed batch with max effectiveWallMs > atWallMs must be excluded atomically: ${recMixed.candidates}"
    }
    requireCheck(recMixed.status == CatalogueLogic.STATUS_OK_WITH_GAPS && recMixed.gapNotes == listOf("outOfOrderFutureBatchExcluded")) {
        "Expected okWithGaps with outOfOrderFutureBatchExcluded for mixed batch: $recMixed"
    }
}

private fun checkSkippedEntryCountEmitsGapAndNeverRemovesApps() {
    val history = ArrayList<CatalogueEntryRecord>()

    // Initial scan: profile 0 has A, unknown profile has U1.
    val d1 = CatalogueLogic.diffCatalogue(
        previousHistory = history,
        scan = scan(
            wallMs = 1_000L,
            elapsedMs = 100L,
            profiles = listOf(
                ProfileScanOutcome(
                    userSerial = 0L,
                    entries = listOf(entry("com.example.a", "com.example.a.Main", "Alpha", 0L)),
                ),
                ProfileScanOutcome(
                    userSerial = null,
                    entries = listOf(entry("com.example.u1", "com.example.u1.Main", "UnknownOne", null)),
                ),
            ),
        ),
    )
    requireCheck(d1.catalogueSeq == 1L && !d1.hasGap) { "Expected clean INITIAL seq=1" }
    history.addAll(d1.rows)

    // Exact V03 repro (normal diff): empty profile 0 with readSucceeded=true, skippedEntryCount=1.
    val dPartial = CatalogueLogic.diffCatalogue(
        previousHistory = history,
        scan = scan(
            wallMs = 2_000L,
            elapsedMs = 200L,
            profiles = listOf(
                ProfileScanOutcome(
                    userSerial = 0L,
                    entries = emptyList(),
                    readSucceeded = true,
                    skippedEntryCount = 1,
                ),
            ),
        ),
    )
    requireCheck(dPartial.catalogueSeq == 2L && dPartial.hasGap && !dPartial.changed) {
        "Expected hasGap=true and changed=false on skippedEntryCount=1: $dPartial"
    }
    requireCheck(dPartial.rows.size == 1) { "Expected exactly 1 GAP row, got ${dPartial.rows}" }
    val gap1 = dPartial.rows[0]
    requireCheck(
        gap1.changeType == CatalogueLogic.CHANGE_GAP &&
            gap1.appId == CatalogueLogic.GAP_APP_ID &&
            gap1.isLaunchable == null &&
            gap1.userSerial == 0L &&
            gap1.gapNote == "entriesUnreadable:1:0",
    ) {
        "Unexpected V03 GAP row: $gap1"
    }
    requireCheck(dPartial.rows.none { it.changeType == CatalogueLogic.CHANGE_REMOVED }) {
        "V03: skippedEntryCount > 0 must NEVER emit REMOVED"
    }
    history.addAll(dPartial.rows)

    val recAfterPartial = CatalogueLogic.reconstructAtSeqWithStatus(history, 2L)
    requireCheck(recAfterPartial.status == CatalogueLogic.STATUS_OK_WITH_GAPS) { "Expected okWithGaps" }
    requireCheck(recAfterPartial.candidates.map { it.packageName } == listOf("com.example.a", "com.example.u1")) {
        "App A must remain active after skipped-entry scan: ${recAfterPartial.candidates}"
    }

    // V03 with forceSnapshot=true: must NOT remove A from profile 0 or U1 from unknown profile.
    val dSnapPartial = CatalogueLogic.diffCatalogue(
        previousHistory = history,
        scan = scan(
            wallMs = 3_000L,
            elapsedMs = 300L,
            forceSnapshot = true,
            profiles = listOf(
                ProfileScanOutcome(
                    userSerial = 0L,
                    entries = emptyList(),
                    readSucceeded = true,
                    skippedEntryCount = 2,
                ),
                ProfileScanOutcome(
                    userSerial = null,
                    entries = emptyList(),
                    readSucceeded = true,
                    skippedEntryCount = 1,
                ),
            ),
        ),
    )
    requireCheck(dSnapPartial.hasGap && !dSnapPartial.changed) {
        "forceSnapshot with only skipped-entry profiles must emit GAPs only: $dSnapPartial"
    }
    requireCheck(dSnapPartial.rows.none { it.changeType == CatalogueLogic.CHANGE_REMOVED }) {
        "V03: forceSnapshot=true with skippedEntryCount > 0 must NEVER emit REMOVED"
    }
    requireCheck(dSnapPartial.rows.map { it.gapNote }.toSet() == setOf("entriesUnreadable:2:0", "entriesUnreadable:1:unknown")) {
        "Expected exact entriesUnreadable notes for profile 0 and unknown: ${dSnapPartial.rows.map { it.gapNote }}"
    }
    requireCheck(dSnapPartial.rows.all { it.appId == CatalogueLogic.GAP_APP_ID && it.isLaunchable == null }) {
        "All GAP rows must have appId=__gap__ and isLaunchable=null"
    }
    history.addAll(dSnapPartial.rows)

    val recAfterSnap = CatalogueLogic.reconstructAtSeqWithStatus(history, dSnapPartial.catalogueSeq!!)
    requireCheck(recAfterSnap.status == CatalogueLogic.STATUS_OK_WITH_GAPS) { "Expected okWithGaps after partial snapshot" }
    requireCheck(recAfterSnap.candidates.map { it.packageName } == listOf("com.example.a", "com.example.u1")) {
        "A and U1 must survive forceSnapshot with skipped entries: ${recAfterSnap.candidates}"
    }

    // V03 with partial profile 0 + clean second profile 10 (ADDED W1).
    val dMixedProfiles = CatalogueLogic.diffCatalogue(
        previousHistory = history,
        scan = scan(
            wallMs = 4_000L,
            elapsedMs = 400L,
            profiles = listOf(
                ProfileScanOutcome(
                    userSerial = 0L,
                    entries = emptyList(),
                    readSucceeded = true,
                    skippedEntryCount = 1,
                ),
                ProfileScanOutcome(
                    userSerial = 10L,
                    entries = listOf(entry("com.example.w1", "com.example.w1.Main", "Work1", 10L)),
                    readSucceeded = true,
                    skippedEntryCount = 0,
                ),
            ),
        ),
    )
    requireCheck(dMixedProfiles.hasGap && dMixedProfiles.changed) {
        "Expected hasGap=true and changed=true when clean profile adds W1"
    }
    requireCheck(dMixedProfiles.rows.none { it.userSerial == 0L && it.changeType == CatalogueLogic.CHANGE_REMOVED }) {
        "Partial profile 0 must NEVER emit REMOVED"
    }
    requireCheck(dMixedProfiles.rows.any { it.changeType == CatalogueLogic.CHANGE_ADDED && it.packageName == "com.example.w1" && it.userSerial == 10L }) {
        "Clean second profile 10 must still emit ADDED W1"
    }
    requireCheck(dMixedProfiles.rows.any { it.changeType == CatalogueLogic.CHANGE_GAP && it.appId == CatalogueLogic.GAP_APP_ID && it.isLaunchable == null && it.gapNote == "entriesUnreadable:1:0" }) {
        "Expected entriesUnreadable:1:0 GAP row alongside clean profile ADDED"
    }
    history.addAll(dMixedProfiles.rows)

    val recAfterMixed = CatalogueLogic.reconstructAtSeqWithStatus(history, dMixedProfiles.catalogueSeq!!)
    requireCheck(recAfterMixed.status == CatalogueLogic.STATUS_OK_WITH_GAPS) { "Expected okWithGaps" }
    requireCheck(recAfterMixed.candidates.map { it.packageName } == listOf("com.example.a", "com.example.u1", "com.example.w1")) {
        "Expected [A, U1, W1] after mixed scan, got ${recAfterMixed.candidates}"
    }

    // Cleanly read empty profile 0 (skippedEntryCount = 0) DOES remove A.
    val dCleanEmpty = CatalogueLogic.diffCatalogue(
        previousHistory = history,
        scan = scan(
            wallMs = 5_000L,
            elapsedMs = 500L,
            profiles = listOf(
                ProfileScanOutcome(
                    userSerial = 0L,
                    entries = emptyList(),
                    readSucceeded = true,
                    skippedEntryCount = 0,
                ),
            ),
        ),
    )
    requireCheck(!dCleanEmpty.hasGap && dCleanEmpty.changed) { "Clean empty read should not set hasGap" }
    requireCheck(dCleanEmpty.rows.size == 1 && dCleanEmpty.rows[0].changeType == CatalogueLogic.CHANGE_REMOVED && dCleanEmpty.rows[0].packageName == "com.example.a") {
        "Clean empty profile 0 with skippedEntryCount=0 must remove A: ${dCleanEmpty.rows}"
    }
}

fun runCatalogueChecks(): Int {
    val checks = listOf(
        "appIdFormatAndSerialNormalization" to ::checkAppIdFormatAndSerialNormalization,
        "initialAddedUpdatedRemovedAndNoOp" to ::checkInitialAddedUpdatedRemovedAndNoOp,
        "duplicateLabelsAndMissingLabelAndUnknownSerial" to ::checkDuplicateLabelsAndMissingLabelAndUnknownSerial,
        "partialProfileFailureAndUnavailableProfilesNeverRemoveApps" to ::checkPartialProfileFailureAndUnavailableProfilesNeverRemoveApps,
        "pointInTimeReconstructionZeroFutureLeakage" to ::checkPointInTimeReconstructionZeroFutureLeakage,
        "snapshotPreservesUnreadableProfileEntries" to ::checkSnapshotPreservesUnreadableProfileEntries,
        "determinismAcrossPermutations" to ::checkDeterminismAcrossPermutations,
        "outOfOrderFutureBatchExcludedAtWallMs" to ::checkOutOfOrderFutureBatchExcludedAtWallMs,
        "skippedEntryCountEmitsGapAndNeverRemovesApps" to ::checkSkippedEntryCountEmitsGapAndNeverRemovesApps,
    )
    for ((name, check) in checks) {
        try {
            check()
        } catch (e: Throwable) {
            throw AssertionError("CatalogueCheck failed [$name]: ${e.message}", e)
        }
    }
    return checks.size
}

fun main() {
    val count = runCatalogueChecks()
    println("CatalogueChecks: PASS ($count checks)")
}
