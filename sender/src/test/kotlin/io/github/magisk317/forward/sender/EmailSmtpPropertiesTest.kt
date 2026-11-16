package io.github.magisk317.forward.sender

import jakarta.mail.Message
import jakarta.mail.MessagingException
import jakarta.mail.Session
import jakarta.mail.Transport
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeMessage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.runBlocking

class EmailSmtpPropertiesTest {
    @Test
    fun `creates SMTP properties with finite socket timeouts`() {
        val properties = EmailSmtpProperties.create(
            host = "smtp.example.com",
            port = "465",
            ssl = true,
            startTls = false,
        )

        assertEquals("smtp.example.com", properties.getProperty("mail.smtp.host"))
        assertEquals("465", properties.getProperty("mail.smtp.port"))
        assertEquals("true", properties.getProperty("mail.smtp.ssl.enable"))
        assertEquals("false", properties.getProperty("mail.smtp.starttls.enable"))
        assertEquals("true", properties.getProperty("mail.smtp.auth"))
        assertEquals(
            EmailSmtpProperties.CONNECTION_TIMEOUT_MS.toString(),
            properties.getProperty("mail.smtp.connectiontimeout"),
        )
        assertEquals(
            EmailSmtpProperties.READ_TIMEOUT_MS.toString(),
            properties.getProperty("mail.smtp.timeout"),
        )
        assertEquals(
            EmailSmtpProperties.WRITE_TIMEOUT_MS.toString(),
            properties.getProperty("mail.smtp.writetimeout"),
        )
    }

    @Test
    fun `SMTP read timeout bounds a server that never sends its greeting`() {
        val server = ServerSocket(0)
        val acceptedConnection = CountDownLatch(1)
        val releaseServer = CountDownLatch(1)
        val serverSocket = AtomicReference<Socket?>()
        val serverThread = Thread({
            try {
                server.accept().use { socket ->
                    serverSocket.set(socket)
                    acceptedConnection.countDown()
                    releaseServer.await()
                }
            } catch (_: Exception) {
                // The test closes the socket and releases the latch during cleanup.
            }
        }, "smtp-stalled-greeting-test").apply {
            isDaemon = true
            start()
        }
        val executor = Executors.newSingleThreadExecutor { task ->
            Thread(task, "smtp-read-timeout-test").apply { isDaemon = true }
        }
        var sendTask: java.util.concurrent.Future<*>? = null

        try {
            val properties = EmailSmtpProperties.create(
                host = "127.0.0.1",
                port = server.localPort.toString(),
                ssl = false,
                startTls = false,
            ).apply {
                setProperty("mail.smtp.auth", "false")
                setProperty("mail.smtp.connectiontimeout", "1000")
                setProperty("mail.smtp.timeout", "100")
                setProperty("mail.smtp.writetimeout", "1000")
            }
            val session = Session.getInstance(properties)
            val message = MimeMessage(session).apply {
                setFrom(InternetAddress("sender@example.com"))
                setRecipients(Message.RecipientType.TO, arrayOf(InternetAddress("recipient@example.com")))
                subject = "timeout test"
                setText("timeout test")
            }
            val startedAt = System.nanoTime()
            sendTask = executor.submit { Transport.send(message) }
            val failure = assertThrows(ExecutionException::class.java) {
                sendTask?.get(3, TimeUnit.SECONDS)
            }
            val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt)

            assertTrue(acceptedConnection.await(1, TimeUnit.SECONDS), "SMTP server should accept the connection")
            assertTrue(elapsedMs < 2_000, "SMTP send took $elapsedMs ms despite a 100 ms read timeout")
            val sendFailure = failure.cause as? Exception
            assertTrue(sendFailure is MessagingException, "Expected a Jakarta Mail error, got $sendFailure")
            assertTrue(SenderRetryPolicy.isTransient(sendFailure ?: error("SMTP send did not return an exception")))
        } finally {
            sendTask?.cancel(true)
            releaseServer.countDown()
            serverSocket.get()?.close()
            server.close()
            serverThread.interrupt()
            executor.shutdownNow()
        }
    }

    @Test
    fun `sender retry policy retries timeouts nested in Jakarta Mail exceptions`() = runBlocking {
        val attempts = AtomicInteger()
        val result = SenderRetryPolicy.withRetry("email-timeout-test-${System.nanoTime()}") {
            if (attempts.incrementAndGet() == 1) {
                throw MessagingException("SMTP send failed", SocketTimeoutException("Read timed out"))
            }
            "sent"
        }

        assertEquals("sent", result)
        assertEquals(2, attempts.get())
    }
}
