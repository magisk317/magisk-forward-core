package io.github.magisk317.forward.sender

import io.github.magisk317.xposed.logging.DefaultLogSanitizer
import io.github.magisk317.xposed.logging.LogEvent
import io.github.magisk317.xposed.logging.LogFormatter
import io.github.magisk317.xposed.logging.LogLevel
import io.github.magisk317.xposed.logging.MagiskLogPolicy
import io.github.magisk317.xposed.logging.LogSanitizer
import io.github.magisk317.xposed.logging.LogSink

/**
 * Logging abstraction for sender implementations.
 * Relay-android provides the real implementation with sanitization and log storage.
 */
interface SenderLogSink : LogSink {
    override fun append(event: LogEvent) {
        append(event.priority, event.tag, event.message, event.force, event.route)
    }

    fun append(priority: Int, tag: String, message: String, force: Boolean = false, route: String? = null)

    companion object {
        const val ROUTE_SENDER = "sender"
    }
}

fun interface SenderLogSanitizer : LogSanitizer

/**
 * Default logger discards events until relay-android installs its diagnostic sink.
 */
object SenderLogger {
    private val BUILD_LOGGING_ENABLED = BuildConfig.DEBUG || BuildConfig.IS_CI_BUILD
    private var sink: SenderLogSink = NoopSink
    private var sanitizer: SenderLogSanitizer = DefaultSenderSanitizer

    fun install(sink: SenderLogSink, sanitizer: SenderLogSanitizer) {
        this.sink = sink
        this.sanitizer = sanitizer
    }

    fun install(sink: SenderLogSink) {
        this.sink = sink
        this.sanitizer = DefaultSenderSanitizer
    }

    fun d(tag: String, message: String) {
        log(LogLevel.DEBUG.priority, tag, message)
    }

    fun i(tag: String, message: String) {
        log(LogLevel.INFO.priority, tag, message)
    }

    fun w(tag: String, message: String) {
        log(LogLevel.WARN.priority, tag, message)
    }

    fun w(tag: String, message: String, throwable: Throwable) {
        log(LogLevel.WARN.priority, tag, message, throwable)
    }

    fun e(tag: String, message: String) {
        log(LogLevel.ERROR.priority, tag, message)
    }

    fun e(tag: String, message: String, throwable: Throwable) {
        log(LogLevel.ERROR.priority, tag, message, throwable)
    }

    internal fun resetForTest() {
        sink = NoopSink
        sanitizer = DefaultSenderSanitizer
    }

    private fun log(priority: Int, tag: String, message: String, throwable: Throwable? = null) {
        if (!BUILD_LOGGING_ENABLED) return
        if (!MagiskLogPolicy.current().loggingEnabled) return
        val formatted = if (throwable == null) {
            message
        } else {
            LogFormatter.format(message, throwable)
        }
        val safe = DefaultLogSanitizer.limitForLog(sanitizer.sanitize(formatted))
        sink.append(
            LogEvent(
                level = LogLevel.fromPriority(priority),
                tag = tag,
                message = safe,
                route = SenderLogSink.ROUTE_SENDER,
                force = shouldForce(priority),
                sensitive = false,
            ),
        )
    }

    private fun shouldForce(priority: Int): Boolean {
        return priority >= LogLevel.INFO.priority
    }

    private object NoopSink : SenderLogSink {
        override fun append(priority: Int, tag: String, message: String, force: Boolean, route: String?) {}
    }

    private object DefaultSenderSanitizer : SenderLogSanitizer {
        override fun sanitize(message: String): String = DefaultLogSanitizer.sanitizeIfEnabled(message)
    }
}
