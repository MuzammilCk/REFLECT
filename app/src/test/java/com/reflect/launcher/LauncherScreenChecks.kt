package com.reflect.launcher

/** JVM-only checks for the actual delivery guard and row helpers. */
fun main() {
    val delivered = mutableListOf<String>()
    val first = LauncherLoad()
    first.deliver { delivered += "initial list" }
    val oldClick = { first.deliver { delivered += "stale tap" } }
    first.invalidate()
    val second = LauncherLoad()
    oldClick()
    second.invalidate()
    val latest = LauncherLoad()
    second.deliver { delivered += "obsolete list" }
    latest.deliver { delivered += "current list" }
    oldClick()
    latest.deliver { delivered += "current tap" }
    latest.invalidate()
    latest.invalidate()
    latest.deliver { delivered += "after close" }
    check(delivered == listOf("initial list", "current list", "current tap"))

    val expected = listOf(
        LauncherRowSortKey("App", "p.a", "C", 0, 0),
        LauncherRowSortKey("app", "p.a", "C", 10, 10),
        LauncherRowSortKey("App", "p.a", "D", 0, 0),
        LauncherRowSortKey("APP", "p.b", "B", 0, 0),
        LauncherRowSortKey("Zen", "p.z", "A", 0, 0)
    )
    check(sortLauncherRows(expected.reversed()) { it } == expected)
    val duplicates = duplicateLauncherLabels(expected.map { it.label })
    check(launcherRowText("Zen", "p.z", "A", "Profile 0", duplicates) == "Zen")
    check(launcherRowText("app", "p.a", "C", "Profile 10", duplicates)
        == "app\np.a/C · Profile 10")
    check(launcherRowText(null, "p.a", "C", "Profile 0", duplicates)
        == "p.a\np.a/C · Profile 0")
    println("LauncherScreenChecks: PASS")
}
