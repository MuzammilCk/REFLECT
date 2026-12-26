package com.reflect.launcher

import java.math.BigInteger

// Small exact examples only. No tolerance for breaking ties, no floating-point rounding.
internal class Share private constructor(n: BigInteger, d: BigInteger) : Comparable<Share> {
    constructor(n: Int, d: Int = 1) : this(n.toBigInteger(), d.toBigInteger())

    init { require(d.signum() > 0) }
    private val numerator = n / n.gcd(d)
    private val denominator = d / n.gcd(d)

    operator fun plus(other: Share) =
        Share(numerator * other.denominator + other.numerator * denominator, denominator * other.denominator)
    operator fun div(k: Int) = Share(numerator, denominator * k.toBigInteger())
    operator fun div(other: Share) = Share(numerator * other.denominator, denominator * other.numerator)
    override fun compareTo(other: Share) = (numerator * other.denominator).compareTo(other.numerator * denominator)
    override fun equals(other: Any?) = other is Share && compareTo(other) == 0
    override fun hashCode() = 31 * numerator.hashCode() + denominator.hashCode()
    override fun toString() = "$numerator/$denominator"
}

internal enum class Rule { B0, B1, B2, B3, M1, M2 }

internal data class Example(val block: Int, val previous: String, val target: String)
internal typealias Forecast = Map<Rule, Map<String, Share>>

internal const val DAY_MS = 86_400_000L
internal fun localBlock(wall: Long, offset: Long) = (Math.floorMod(wall + offset, DAY_MS) / 21_600_000L).toInt()

// Input keys use package/class@uSerial. A residual profile tie is OPEN, never rank by serial.
internal fun referenceAtEntry(
    labels: Map<String, String>, block: Int, previous: String, past: List<Example>
): Forecast {
    val k = labels.size
    if (k == 0) return emptyMap()
    val prior = past.filter { it.target in labels }
    fun counts(samples: List<Example>) = labels.keys.associateWith { app ->
        Share(k * samples.count { it.target == app } + 1, k * (samples.size + 1))
    }
    val recent = prior.asReversed().map { it.target }.distinct()
    val weights = recent.mapIndexed { i, app -> app to Share(1, i + 1) }.toMap()
    val total = weights.values.fold(Share(0), Share::plus)
    val rules = linkedMapOf(
        Rule.B0 to counts(prior),
        Rule.B1 to if (recent.isEmpty()) counts(emptyList()) else labels.keys.associateWith {
            (weights[it] ?: Share(0)) / total
        },
        Rule.B2 to counts(prior.filter { it.block == block }),
        Rule.B3 to counts(prior.filter { it.previous == previous }),
        Rule.M1 to counts(prior.filter { it.previous == previous && it.block == block })
    )
    rules[Rule.M2] = labels.keys.associateWith { app ->
        rules.values.map { it.getValue(app) }.reduce(Share::plus) / 5
    }
    val tie = compareBy<String>({ labels.getValue(it).lowercase() }, { it.substringBefore('/') },
        { it.substringAfter('/').substringBefore("@u") })
    return rules.mapValues { (_, probabilities) ->
        check(probabilities.keys == labels.keys && probabilities.values.all { it >= Share(0) })
        check(probabilities.values.reduce(Share::plus) == Share(1))
        val order = compareByDescending<String> { probabilities.getValue(it) }.then(tie)
        val ranked = labels.keys.sortedWith(order)
        check(ranked.zipWithNext().none { (a, b) -> order.compare(a, b) == 0 }) { "OPEN profile tie" }
        ranked.associateWith(probabilities::getValue)
    }
}

internal data class Mark(val day: Long, val ranks: Map<Rule, Int>, val unseen: Boolean)
private data class Rates(val hr1: Share, val hr3: Share, val hr5: Share, val mrr: Share)

private fun rates(ranks: List<Int>): Rates {
    fun hit(k: Int) = Share(ranks.count { it <= k }, ranks.size)
    return Rates(hit(1), hit(3), hit(5), ranks.map { Share(1, it) }.reduce(Share::plus) / ranks.size)
}

// Illustrative whole-day, launch-weighted HR@3 difference. Empty draws have no estimate.
private fun pairedGain(days: Map<Long, List<Mark>>, vararg sample: Long): Share? {
    val paired = sample.flatMap { days.getValue(it) }
    if (paired.isEmpty()) return null
    fun hits(rule: Rule) = paired.count { it.ranks.getValue(rule) <= 3 }
    return Share(hits(Rule.B3) - hits(Rule.B0), paired.size)
}

internal fun checkIllustrativeScores(marks: List<Mark>, visits: List<Long>, requests: Int) {
    check(marks.map { it.unseen } == listOf(true, true, true, false))
    check(Share(marks.count { it.unseen }, marks.size) == Share(3, 4))
    // Fixture coverage only. Keep denominators for visits and taps separately.
    check(Share(marks.size, requests) == Share(4, 7) && Share(marks.size, visits.size) == Share(4, 10))
    check(marks.all { it.ranks.keys == Rule.entries.toSet() })
    val days = visits.distinct().associateWith { day -> marks.filter { it.day == day } }
    check(days.mapValues { it.value.size } == mapOf(0L to 3, 1L to 1, 2L to 0))
    // At visit 5, F has been selected. The renamed AA and newly added Able
    // precede Alpha in the remaining tie, putting Alpha fourth for all rules.
    for (rule in Rule.entries) {
        val ranks = marks.map { it.ranks.getValue(rule) }
        val (expectedRanks, expectedRates) = when (rule) {
            Rule.B0, Rule.B1, Rule.B2 -> listOf(6, 4, 4, 1) to Rates(Share(1,4), Share(1,4), Share(3,4), Share(5,12))
            Rule.B3, Rule.M1 -> listOf(6, 4, 2, 4) to Rates(Share(0), Share(1,4), Share(3,4), Share(7,24))
            Rule.M2 -> listOf(6, 4, 4, 3) to Rates(Share(0), Share(1,4), Share(3,4), Share(1,4))
        }
        check(ranks == expectedRanks) { "$rule ranks $ranks" }
        check(rates(ranks) == expectedRates)
        check(rates(days.getValue(0).map { it.ranks.getValue(rule) }) == rates(expectedRanks.take(3)))
        check(rates(days.getValue(1).map { it.ranks.getValue(rule) }) == rates(expectedRanks.takeLast(1)))
    }
    check(pairedGain(days, 0, 0, 1) == Share(1, 7))
    check(pairedGain(days, 0, 1, 1) == Share(-1, 5))
    check(pairedGain(days, 0, 1, 2) == Share(0))
    check(pairedGain(days, 2, 2, 2) == null)
}

fun main() {
    for (offset in listOf(0L, -18_000_000L, 19_800_000L)) {
        for (i in 0..4) {
            val boundary = i * 21_600_000L - offset
            check(localBlock(boundary, offset) == i % 4)
            check(localBlock(boundary - 1, offset) == (i + 3) % 4)
        }
    }
    check(referenceAtEntry(emptyMap(), 0, "p", emptyList()).isEmpty())
    val thirty = (1..30).associate { "app$it/M@u0" to "Label$it" }
    val first = thirty.keys.first()
    val one = referenceAtEntry(thirty, 0, "p", listOf(Example(0, "p", first)))
    for (rule in listOf(Rule.B0, Rule.B2, Rule.B3, Rule.M1)) {
        val p = one.getValue(rule).getValue(first)
        check(p == Share(31, 60) && p / 5 == Share(31, 300))
    }
    check(one.getValue(Rule.M2).getValue(first) == Share(46, 75))

    val a = "a/A@u0"
    val b = "a/B@u0"
    val c = "c/C@u0"
    val labels = mapOf(c to "Same", b to "same", a to "SAME")
    val cold = referenceAtEntry(labels, 0, "p", emptyList())
    check(cold.size == 6 && cold.values.all { it.keys.toList() == listOf(a, b, c) && it.values.all { p -> p == Share(1,3) } })
    val history = listOf(Example(0,"p",a), Example(1,"p",b), Example(0,"q",c),
        Example(0,"p",b), Example(0,"p","removed"))
    val known = referenceAtEntry(labels, 0, "p", history)
    fun shares(rule: Rule) = listOf(a,b,c).map(known.getValue(rule)::getValue)
    check(shares(Rule.B0) == listOf(Share(4,15), Share(7,15), Share(4,15)))
    check(shares(Rule.B1) == listOf(Share(2,11), Share(6,11), Share(3,11)))
    check(shares(Rule.B2) == List(3) { Share(1,3) })
    check(shares(Rule.B3) == listOf(Share(1,3), Share(7,12), Share(1,12)))
    check(shares(Rule.M1) == listOf(Share(4,9), Share(4,9), Share(1,9)))
    val unseen = referenceAtEntry(labels, 3, "new", history)
    for (rule in listOf(Rule.B2, Rule.B3, Rule.M1)) check(unseen.getValue(rule) == cold.getValue(rule))
    val tied = runCatching { referenceAtEntry(labels + ("a/A@u1" to "same"), 0, "p", emptyList()) }
    check(tied.exceptionOrNull()?.message == "OPEN profile tie")
    // Synthetic lower bounds only. No choice of bootstrap interval convention.
    fun wins(lower95: Share) = lower95 > Share(0)
    check(wins(Share(1,100)) && !wins(Share(0)) && !wins(Share(-1,100)))
    println("ReplayReferenceChecks: PASS (synthetic exact fractions, time boundaries, tie and lower-bound cases)")
}
