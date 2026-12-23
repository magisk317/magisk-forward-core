package io.github.magisk317.forward.sender

import java.io.File
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

/**
 * Plaintext hygiene contract for the sender logging surface.
 *
 * This contract moved here from the xinyi-relay host's LogChannelContractTest
 * when the sender started shipping inside this kit (artifact-first Wave 3):
 * the scanned sources live in this repository, so the check runs wherever this
 * module's unit tests run - kit CI on every change, and the host's
 * source-shaped (`-PforwardCoreSource`) builds.
 */
class SenderLogChannelContractTest {

    @Test
    fun senderLogs_neverContainRequestOrResponseBodies() {
        val source = mainSourcesRoot().walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .joinToString("\n") { it.readText() }

        assertFalse(source.contains("SLog.i(TAG, \"requestMsg:"))
        assertFalse(source.contains("SLog.i(TAG, \"Response:"))
        val bodyValueInLog = Regex(
            "SLog\\.[diwe]\\([^\\n]*(?:\\$\\{?(?:\\w+\\.)*(?:body|respBody|responseBody)\\b|[+,]\\s*(?:\\w+\\.)*(?:body|respBody|responseBody)\\b)",
        )
        assertFalse(bodyValueInLog.containsMatchIn(source))
    }

    @Test
    fun senderLogger_neverPrintsDirectlyToLogcat() {
        val logger = File(mainSourcesRoot(), "io/github/magisk317/forward/sender/SenderLogger.kt")
        check(logger.isFile) { "SenderLogger moved without updating this contract: ${logger.absolutePath}" }

        assertFalse(Regex("Log\\.(v|d|i|w|e|wtf|println)\\(").containsMatchIn(logger.readText()))
    }

    private fun mainSourcesRoot(): File = File("src/main/kotlin").also {
        check(it.isDirectory) { "sender main sources missing without updating this contract: ${it.absolutePath}" }
    }
}
