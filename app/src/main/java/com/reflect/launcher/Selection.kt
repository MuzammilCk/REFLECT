package com.reflect.launcher

internal enum class LaunchFailureCategory(val logValue: String) {
    TARGET_NOT_FOUND("targetNotFound"),
    ACCESS_DENIED("accessDenied"),
    INVALID_TARGET("invalidTarget"),
    SERVICE_UNAVAILABLE("serviceUnavailable"),
    REQUEST_FAILED("requestFailed")
}

internal sealed interface LaunchRequestResult {
    // Normal API return only; not proof that an external Activity rendered.
    data object Requested : LaunchRequestResult
    data class Failed(val category: LaunchFailureCategory) : LaunchRequestResult
}

internal data class LaunchTarget(
    val componentRef: String,
    val userSerial: Long?
)

internal data class SelectionRecord(
    val selectionId: Long,
    val sessionId: Long?,
    val wallMs: Long,
    val elapsedRealtimeMs: Long,
    val pid: Int,
    val event: String,
    // componentRef and userSerial stay strictly in memory for local SQLite persistence;
    // Logcat output must never emit package names, class names, labels, or profile serials.
    val componentRef: String? = null,
    val userSerial: Long? = null,
    val result: LaunchRequestResult? = null
) {
    fun formatLogLine(): String {
        val sessionToken = sessionId?.toString() ?: UNKNOWN
        val base = "wallMs=$wallMs elapsedRealtimeMs=$elapsedRealtimeMs pid=$pid " +
            "selectionId=$selectionId sessionId=$sessionToken event=$event"
        return when (event) {
            EVENT_APP_TAP -> {
                val hasTarget = !componentRef.isNullOrBlank() && componentRef != UNKNOWN
                "$base hasTarget=$hasTarget"
            }
            EVENT_LAUNCH_RESULT -> when (val outcome = result) {
                LaunchRequestResult.Requested -> "$base result=requested"
                is LaunchRequestResult.Failed ->
                    "$base result=failed failureCategory=${outcome.category.logValue}"
                null ->
                    "$base result=failed failureCategory=${LaunchFailureCategory.REQUEST_FAILED.logValue}"
            }
            else -> base
        }
    }

    companion object {
        const val EVENT_APP_TAP = "appTap"
        const val EVENT_LAUNCH_RESULT = "launchResult"
        const val UNKNOWN = "unknown"
    }
}

internal class SelectionClock(
    val wallMs: () -> Long,
    val elapsedRealtimeMs: () -> Long
)

// Pure Kotlin selection coordinator; no Android types, retries, timers or deduplication.
internal class SelectionDispatcher(
    private val nextSelectionId: () -> Long,
    private val pidProvider: () -> Int,
    private val clock: SelectionClock,
    private val log: (SelectionRecord) -> Unit
) {
    fun select(
        target: LaunchTarget,
        sessionId: Long?,
        requestLaunch: (LaunchTarget) -> LaunchRequestResult
    ): LaunchRequestResult {
        val selectionId = nextSelectionId()
        val pid = pidProvider()
        val sanitizedComponent = sanitizeLogToken(target.componentRef)
        val normalizedUserSerial = target.userSerial?.takeIf { it >= 0L }

        val tapRecord = SelectionRecord(
            selectionId = selectionId,
            sessionId = sessionId,
            wallMs = clock.wallMs(),
            elapsedRealtimeMs = clock.elapsedRealtimeMs(),
            pid = pid,
            event = SelectionRecord.EVENT_APP_TAP,
            componentRef = sanitizedComponent,
            userSerial = normalizedUserSerial
        )
        log(tapRecord)

        val outcome = try {
            requestLaunch(target)
        } catch (_: RuntimeException) {
            LaunchRequestResult.Failed(LaunchFailureCategory.REQUEST_FAILED)
        }

        val resultRecord = SelectionRecord(
            selectionId = selectionId,
            sessionId = sessionId,
            wallMs = clock.wallMs(),
            elapsedRealtimeMs = clock.elapsedRealtimeMs(),
            pid = pid,
            event = SelectionRecord.EVENT_LAUNCH_RESULT,
            result = outcome
        )
        log(resultRecord)

        return outcome
    }
}

internal fun sanitizeLogToken(raw: String): String {
    if (raw.isBlank()) return SelectionRecord.UNKNOWN
    return buildString(raw.length) {
        for (ch in raw) {
            if (ch.isWhitespace() || ch == '=' || ch.isISOControl()) {
                append('_')
            } else {
                append(ch)
            }
        }
    }
}
