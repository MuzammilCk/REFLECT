package com.reflect.launcher

private val alpha = RawCatalogueEntry("A", "Main", 0, "Notes")
private val work = alpha.copy(userSerial = 10)
private val beta = RawCatalogueEntry("B", "Main", 0, "Notes")
private val renamed = alpha.copy(rawLabel = "New, \"Notes\"\nΩ")
private val personal = ProfileScanOutcome(0, listOf(alpha))
private val managed = ProfileScanOutcome(10, listOf(work))
private val both = listOf(personal, managed)

private fun observation(
    wall: Long, elapsed: Long, boot: Int?,
    profiles: List<ProfileScanOutcome> = both, force: Boolean = false
) = CatalogueScanInput(wall, elapsed, "UTC", 0, boot, profiles = profiles, forceSnapshot = force)

private fun checkUnchangedReboot() {
    val first = CatalogueLogic.diffCatalogue(emptyList(), observation(100, 100, 7)).rows
    val recovery = CatalogueLogic.diffCatalogue(first, observation(200, 20, 8))
    val history = first + recovery.rows
    val link = CatalogueLogic.reconstructForEntry(history, 210, 30, 8)
    check(recovery.rows.size == 2 && link?.targetSeq == 2L) {
        "unchanged reboot scan emitted ${recovery.rows.size} rows, later link=${link?.targetSeq}"
    }
}

fun main() {
    checkUnchangedReboot()
}
