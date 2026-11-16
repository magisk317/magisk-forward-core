package io.github.magisk317.forward.net

import com.sun.net.httpserver.HttpsConfigurator
import com.sun.net.httpserver.HttpsExchange
import com.sun.net.httpserver.HttpsParameters
import com.sun.net.httpserver.HttpsServer
import java.io.IOException
import java.net.InetSocketAddress
import java.net.SocketException
import java.security.KeyFactory
import java.security.KeyStore
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLException
import javax.net.ssl.TrustManagerFactory
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val CLIENT_CN = "CN=xinyi-test-client"
private const val NOT_PRESENT = "none"
private const val P12_PASSWORD = "changeit"

/**
 * Real handshakes against a local server that demands a client certificate, because a
 * sender configured for mTLS either completes the handshake or the forwarded message is
 * lost -- neither of which is provable by inspecting an [OkHttpClient].
 *
 * The fixtures in `src/jvmTest/resources/tls` are throwaway (see the README beside them),
 * and the server side is assembled with JDK APIs directly rather than with the code under
 * test, so a broken parser cannot make the server accept the wrong thing.
 */
class ClientTlsTest {

    private var server: MtlsServer? = null

    @AfterEach
    fun tearDown() {
        server?.stop()
        server = null
    }

    @Test
    fun `a client certificate reaches a server that requires one`() {
        server = MtlsServer.start(requireClientCert = true)
        val client = client(ConfigFixtures.pkcs12Client())

        val body = client.get(server!!.url)

        assertEquals(CLIENT_CN, body)
    }

    @Test
    fun `a server that requires a client certificate refuses a plain sender`() {
        server = MtlsServer.start(requireClientCert = true)
        // Same CA as the passing case, minus the client certificate: the only variable left
        // is the one this test is about.
        val unauthenticatedClient = client(ClientTlsConfig(caCert = ConfigFixtures.ca()))

        val endpoint = server!!
        assertEquals(CLIENT_CN, client(ConfigFixtures.pkcs12Client()).get(endpoint.url))
        assertEquals(1, endpoint.handledRequestCount)

        val failure = assertThrows(IOException::class.java) { unauthenticatedClient.get(endpoint.url) }
        assertTrue(
            failure.causeHasTlsRejection(),
            "expected a TLS rejection, got ${failure.javaClass.name}: ${failure.message}",
        )
        assertEquals(1, endpoint.handledRequestCount, "the unauthenticated request must not reach the HTTP handler")

        // A fresh authenticated connection still succeeds on the same listener. A dead
        // server or an arbitrary I/O failure cannot satisfy the rejection contract.
        assertEquals(CLIENT_CN, client(ConfigFixtures.pkcs12Client()).get(endpoint.url))
        assertEquals(2, endpoint.handledRequestCount)
    }

    @Test
    fun `a private CA is trusted only once the sender names it`() {
        server = MtlsServer.start(requireClientCert = false)
        val systemTrustOnly = OkHttpClient.Builder().build()

        // The leaf comes from the test CA, so the platform store must reject it. This is
        // what makes the next assertion meaningful: trust was widened, not ignored.
        assertThrows(Exception::class.java) { systemTrustOnly.get(server!!.url) }

        val withCa = client(ClientTlsConfig(caCert = ConfigFixtures.ca()))
        assertEquals(NOT_PRESENT, withCa.get(server!!.url))
    }

    @Test
    fun `a PEM bundle and a PKCS12 archive present the same identity`() {
        server = MtlsServer.start(requireClientCert = true)

        val fromPem = client(ConfigFixtures.pemBundleClient())
        val fromArchive = client(ConfigFixtures.pkcs12Client())

        assertEquals(CLIENT_CN, fromPem.get(server!!.url))
        assertEquals(CLIENT_CN, fromArchive.get(server!!.url))
    }

    @Test
    fun `an armored PKCS12 archive is read like its binary form`() {
        server = MtlsServer.start(requireClientCert = true)
        val armored = buildString {
            appendLine("-----BEGIN PKCS12-----")
            val encoded = Base64.getMimeEncoder(64, byteArrayOf('\n'.code.toByte()))
                .encodeToString(ConfigFixtures.readBytes("client.p12"))
            appendLine(encoded.trim())
            appendLine("-----END PKCS12-----")
        }

        val client = client(
            ClientTlsConfig(clientCert = armored, clientCertPassword = P12_PASSWORD, caCert = ConfigFixtures.ca()),
        )

        assertEquals(CLIENT_CN, client.get(server!!.url))
    }

    @Test
    fun `a wrong archive password is reported as a configuration failure`() {
        val config = ClientTlsConfig(clientCert = ConfigFixtures.pkcs12Base64(), clientCertPassword = "not-it")

        val failure = assertThrows(ClientTlsException::class.java) {
            OkHttpClient.Builder().applyClientTls(config)
        }

        assertTrue(failure.message!!.contains("口令"), "unexpected message: ${failure.message}")
    }

    @Test
    fun `a legacy PEM key shape is refused with the conversion hint`() {
        val config = ClientTlsConfig(
            clientCert = fixture("client-bundle.pem")
                .replace("-----BEGIN PRIVATE KEY-----", "-----BEGIN RSA PRIVATE KEY-----"),
        )

        val failure = assertThrows(ClientTlsException::class.java) {
            OkHttpClient.Builder().applyClientTls(config)
        }

        assertTrue(failure.message!!.contains("pkcs8"), "unexpected message: ${failure.message}")
    }

    @Test
    fun `an encrypted PEM key is refused instead of yielding an empty key manager`() {
        val config = ClientTlsConfig(
            clientCert = fixture("client.pem") +
                "-----BEGIN ENCRYPTED PRIVATE KEY-----\n" +
                "TGVhdmUgYSBwbGFpbnRleXQga2V5IHRvIGV4cG9ydCB0byBQSyM4Lg==\n" +
                "-----END ENCRYPTED PRIVATE KEY-----\n",
        )

        val failure = assertThrows(ClientTlsException::class.java) {
            OkHttpClient.Builder().applyClientTls(config)
        }

        assertTrue(failure.message!!.contains("加密"), "unexpected message: ${failure.message}")
    }

    @Test
    fun `a CA certificate alone is not mistaken for a client certificate`() {
        val config = ClientTlsConfig(clientCert = ConfigFixtures.ca())

        val failure = assertThrows(ClientTlsException::class.java) {
            OkHttpClient.Builder().applyClientTls(config)
        }

        assertTrue(failure.message!!.contains("私钥"), "unexpected message: ${failure.message}")
    }

    @Test
    fun `a blank configuration leaves the builder on the default path`() {
        val builder = OkHttpClient.Builder()

        assertSame(builder, builder.applyClientTls(ClientTlsConfig()))
    }

    @Test
    fun `a CA in DER Base64 is accepted where PEM is`() {
        val fromPem = parseCertificates(ConfigFixtures.ca())
        val der = Base64.getEncoder().encodeToString(pemToDer(fixture("ca.pem")))

        val fromDer = parseCertificates(der)

        assertEquals(fromPem.map { it.subjectX500Principal }, fromDer.map { it.subjectX500Principal })
    }

    private fun client(config: ClientTlsConfig): OkHttpClient =
        OkHttpClient.Builder().applyClientTls(config).build()

    private fun OkHttpClient.get(url: String): String {
        val response = newCall(Request.Builder().url(url).build()).execute()
        return response.use {
            assertTrue(it.isSuccessful, "HTTP ${it.code}")
            it.body.string().trim()
        }
    }

    private fun IOException.causeHasTlsRejection(): Boolean {
        var current: Throwable? = this
        while (current != null) {
            if (current is SSLException) return true
            // With TLS 1.3 the JDK server can reject the empty client certificate and
            // close before OkHttp reads the alert. Its HTTP write then sees the peer
            // close as a broken pipe/reset instead. The handler count and successful
            // authenticated controls above distinguish this from an unrelated failure.
            if (
                current is SocketException &&
                current.message?.lowercase() in setOf("broken pipe", "connection reset", "connection reset by peer")
            ) {
                return true
            }
            current = current.cause
        }
        return false
    }

    private fun fixture(name: String): String = fixtureBytes(name).toString(Charsets.UTF_8)

    private fun fixtureBytes(name: String): ByteArray =
        javaClass.getResourceAsStream("/tls/$name").use {
            it?.readBytes() ?: error("missing TLS fixture: $name")
        }

    /** `-----BEGIN CERTIFICATE-----` armor is a line-based Base64 body, nothing more. */
    private fun pemToDer(pem: String): ByteArray =
        Base64.getMimeDecoder().decode(pem.lines().filterNot { it.startsWith("-----") }.joinToString("\n"))

}

/** The mTLS material, built once per kind so every test configures a real archive/PEM. */
private object ConfigFixtures {
    fun readBytes(name: String): ByteArray = ClientTlsTest::class.java
        .getResourceAsStream("/tls/$name")
        ?.use { it.readBytes() }
        ?: error("missing TLS fixture: $name")

    fun ca(): String = String(readBytes("ca.pem"), Charsets.UTF_8)

    fun pkcs12Base64(): String = Base64.getEncoder().encodeToString(readBytes("client.p12"))

    fun pkcs12Client(): ClientTlsConfig = ClientTlsConfig(
        clientCert = pkcs12Base64(),
        clientCertPassword = P12_PASSWORD,
        caCert = ca(),
    )

    fun pemBundleClient(): ClientTlsConfig = ClientTlsConfig(
        clientCert = String(readBytes("client-bundle.pem"), Charsets.UTF_8),
        caCert = ca(),
    )
}

/**
 * A JDK `HttpsServer` with the fixture identity, optionally refusing clients that present
 * no certificate. The handler answers with the peer subject it saw, so a test can tell
 * "the certificate arrived" apart from "the handshake merely completed".
 */
private class MtlsServer(
    private val https: HttpsServer,
    private val handledRequests: AtomicInteger,
) {
    val handledRequestCount: Int get() = handledRequests.get()
    val url: String get() = "https://127.0.0.1:${https.address.port}/push"

    fun stop() = https.stop(0)

    companion object {
        fun start(requireClientCert: Boolean): MtlsServer {
            val context = serverSslContext()
            val https = HttpsServer.create(InetSocketAddress("127.0.0.1", 0), 0)
            https.httpsConfigurator = object : HttpsConfigurator(context) {
                override fun configure(parameters: HttpsParameters) {
                    super.configure(parameters)
                    // The boolean setters on HttpsParameters are deprecated and, on recent
                    // JDKs, the handshake is configured from the SSLParameters instead -- so
                    // build them from the context defaults and hand the whole thing over.
                    parameters.setSSLParameters(
                        sslContext.defaultSSLParameters.apply {
                            wantClientAuth = requireClientCert
                            needClientAuth = requireClientCert
                        },
                    )
                }
            }
            val handledRequests = AtomicInteger()
            https.createContext("/push") { exchange ->
                handledRequests.incrementAndGet()
                // getPeerPrincipal() throws when the client presented nothing, which is the
                // normal path for the "no certificate" server; treat it as absent.
                val session = (exchange as HttpsExchange).getSSLSession()
                val peer = runCatching { session.peerPrincipal?.name }.getOrNull()
                val body = (peer ?: NOT_PRESENT).substringAfterLast(",").ifBlank { NOT_PRESENT }
                val bytes = body.toByteArray()
                exchange.sendResponseHeaders(200, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
                exchange.close()
            }
            https.start()
            return MtlsServer(https, handledRequests)
        }

        private fun serverSslContext(): SSLContext {
            val certificate = CertificateFactory.getInstance("X.509")
                .generateCertificate(ClientTlsTest::class.java.getResourceAsStream("/tls/server.pem")) as X509Certificate
            val keyDer = Base64.getMimeDecoder().decode(
                String(ConfigFixtures.readBytes("server-key.pem"), Charsets.UTF_8)
                    .lines()
                    .filterNot { it.startsWith("-----") }
                    .joinToString(""),
            )
            val privateKey = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(keyDer))
            val store = KeyStore.getInstance("PKCS12").apply {
                load(null, null)
                setKeyEntry("server", privateKey, SERVER_PASSWORD, arrayOf(certificate))
            }
            val keyManagers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
                .apply { init(store, SERVER_PASSWORD) }
                .keyManagers
            // Client authentication is checked against the server's trust managers, so the
            // test CA -- not the system store -- has to be the anchor here.
            val anchorStore = KeyStore.getInstance("PKCS12").apply { load(null, null) }
            CertificateFactory.getInstance("X.509")
                .generateCertificates(ClientTlsTest::class.java.getResourceAsStream("/tls/ca.pem"))
                .forEachIndexed { index, certificate -> anchorStore.setCertificateEntry("ca-$index", certificate) }
            val trustManagers = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
                .apply { init(anchorStore) }
                .trustManagers
            return SSLContext.getInstance("TLS").apply { init(keyManagers, trustManagers, null) }
        }

        private val SERVER_PASSWORD = "changeit".toCharArray()
    }
}
