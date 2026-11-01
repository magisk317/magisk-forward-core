package io.github.magisk317.forward.net

import java.io.ByteArrayInputStream
import java.security.KeyFactory
import java.security.KeyStore
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64
import javax.net.ssl.KeyManager
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509KeyManager
import javax.net.ssl.X509TrustManager
import okhttp3.OkHttpClient
import kotlin.random.Random

/**
 * Per-sender mutual-TLS (mTLS) material, as pasted into the sender's own JSON config.
 *
 * The material is carried inline rather than as a device file path on purpose: a sender
 * config is exported, imported and edited from the console, and a path only means
 * something on the one device that happens to hold the file. Blank means "do not
 * touch TLS" -- see [applyClientTls] for what each non-blank field buys.
 *
 * @param clientCert client certificate plus its private key: a PEM bundle (certificate
 *   blocks and one PKCS#8 key block) or a Base64-encoded PKCS#12 archive.
 * @param clientCertPassword password of the PKCS#12 archive; ignored for a plaintext PEM key.
 * @param caCert additional certificate authority to trust for this sender only, as PEM or
 *   DER (Base64). A self-hosted server whose leaf comes from a private CA cannot be verified
 *   by the system store, so mTLS usually needs this next to [clientCert].
 */
data class ClientTlsConfig(
    val clientCert: String = "",
    val clientCertPassword: String = "",
    val caCert: String = "",
) {
    val enabled: Boolean
        get() = clientCert.isNotBlank() || caCert.isNotBlank()
}

/** Configuration-level TLS failure: the message is meant to be shown to the user. */
class ClientTlsException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Install the sender's mTLS material on this builder.
 *
 * The default path is never widened: a blank [ClientTlsConfig] returns the builder
 * untouched, so a sender that did not opt in keeps the shared client, the system trust
 * store and OkHttp's hostname verification. When a CA is supplied it is *added* to the
 * system anchors through a composite trust manager -- it does not replace them, so one
 * sender's private CA cannot silently become a trust anchor for a chain the system would
 * have rejected, and hostname verification still runs against the leaf.
 *
 * @throws ClientTlsException when the material cannot be parsed, or its password is wrong.
 */
fun OkHttpClient.Builder.applyClientTls(config: ClientTlsConfig): OkHttpClient.Builder {
    if (!config.enabled) return this
    val trustManager = compositeTrustManager(config.caCert)
    val keyManagers = if (config.clientCert.isBlank()) {
        null
    } else {
        arrayOf<KeyManager>(loadKeyManager(config.clientCert, config.clientCertPassword))
    }
    val context = SSLContext.getInstance("TLS").apply {
        init(keyManagers, arrayOf<TrustManager>(trustManager), SecureRandom())
    }
    return sslSocketFactory(context.socketFactory, trustManager)
}

/** The platform trust manager, i.e. the system anchor store OkHttp would use anyway. */
internal fun systemTrustManager(): X509TrustManager {
    val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
    factory.init(null as KeyStore?)
    return factory.x509TrustManagerOrNull()
        ?: throw ClientTlsException("平台没有提供 X.509 信任管理器")
}

/**
 * System anchors, plus [caCert]'s when it is given. Blank material yields the plain
 * system manager, so the only way to widen trust is to name the certificate.
 */
internal fun compositeTrustManager(caCert: String): X509TrustManager {
    val system = systemTrustManager()
    if (caCert.isBlank()) return system
    val custom = trustManagerOfAnchors(parseCertificates(caCert))
    return object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = Unit

        override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
            try {
                system.checkServerTrusted(chain, authType)
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") systemRejection: Exception) {
                try {
                    custom.checkServerTrusted(chain, authType)
                } catch (@Suppress("TooGenericExceptionCaught") customRejection: Exception) {
                    // Report the system verdict: it is the one that explains a public CA
                    // mistake, and the private-CA rejection is the interesting extra.
                    throw chainNotTrusted(chain, systemRejection, customRejection)
                }
            }
        }

        override fun getAcceptedIssuers(): Array<X509Certificate> =
            system.acceptedIssuers + custom.acceptedIssuers
    }
}

/** Neither the system store nor the configured private CA accepted the chain. */
private fun chainNotTrusted(
    chain: Array<X509Certificate>,
    systemRejection: Exception,
    customRejection: Exception,
): ClientTlsException {
    val subject = chain.lastOrNull()?.subjectX500Principal?.name ?: "<unknown>"
    return ClientTlsException("服务端证书未被系统信任库或所选 CA 接受：$subject（系统：${systemRejection.message}；CA：${customRejection.message}）")
}

/** The JDK/Android trust manager list only ever carries one X.509 entry, but it is a list. */
private fun TrustManagerFactory.x509TrustManagerOrNull(): X509TrustManager? =
    trustManagers.filterIsInstance<X509TrustManager>().firstOrNull()

private fun trustManagerOfAnchors(anchors: List<X509Certificate>): X509TrustManager {
    val store = newEmptyKeyStore()
    anchors.forEachIndexed { index, certificate ->
        store.setCertificateEntry("ca-$index", certificate)
    }
    val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
    factory.init(store)
    return factory.x509TrustManagerOrNull()
        ?: throw ClientTlsException("平台没有提供 X.509 信任管理器")
}

/**
 * Load client certificate + key from either a PEM bundle or a PKCS#12 archive (Base64,
 * optionally armored as PEM).
 *
 * A PEM key is already plaintext, so its keystore entry is protected with a throwaway
 * password that never leaves this call; the caller's password only matters for an archive.
 * Whatever ends up protecting the entry is what the key manager is initialised with --
 * initialising it with the wrong one would build a manager that silently offers no
 * certificate, and the handshake failure would look like a server problem.
 */
internal fun loadKeyManager(material: String, password: String): X509KeyManager {
    // Armor has to come off before decoding: the PEM header words are themselves made of
    // Base64 alphabet characters, so a MIME decoder would feed them in as key material.
    val archive = if (material.contains("-----BEGIN")) {
        pemBlocks(material).firstOrNull { it.label.endsWith("PKCS12") }?.body
    } else {
        material
    }
    val loaded = archive?.let { parsePkcs12(it, password) } ?: parsePemBundle(material)
    val factory = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
    try {
        factory.init(loaded.keyStore, loaded.keyPassword)
    } catch (@Suppress("TooGenericExceptionCaught") failure: Exception) {
        throw ClientTlsException("客户端证书口令无法解开密钥条目：${failure.message ?: failure.javaClass.simpleName}", failure)
    }
    return factory.keyManagers.filterIsInstance<X509KeyManager>().firstOrNull()
        ?: throw ClientTlsException("密钥库中没有可用的客户端证书条目")
}

/** A keystore plus the password that actually unlocks its private-key entry. */
private class LoadedKeyStore(val keyStore: KeyStore, val keyPassword: CharArray)

/** PKCS#12 as Base64 text, which is how a p12 survives a JSON config field. */
private fun parsePkcs12(material: String, password: String): LoadedKeyStore {
    val bytes = try {
        Base64.getMimeDecoder().decode(material)
    } catch (failure: IllegalArgumentException) {
        throw ClientTlsException("客户端证书不是合法的 Base64 PKCS#12，也不是 PEM：${failure.message}", failure)
    }
    val store = newEmptyKeyStore()
    // An unprotected archive is written by some tooling with no password at all, and the
    // JDK distinguishes "absent" (null) from "empty" (zero-length) when checking integrity.
    val candidates = listOf(password.toCharArray(), null, CharArray(0))
    var lastFailure: Exception? = null
    var openedWith: CharArray? = password.toCharArray()
    for (candidate in candidates) {
        try {
            ByteArrayInputStream(bytes).use { store.load(it, candidate) }
            openedWith = candidate
            lastFailure = null
            break
        } catch (@Suppress("TooGenericExceptionCaught") failure: Exception) {
            lastFailure = failure
        }
    }
    lastFailure?.let {
        throw ClientTlsException("无法读取 PKCS#12 证书（口令不正确，或文件不是 PKCS#12）：${it.message ?: it.javaClass.simpleName}", it)
    }
    return LoadedKeyStore(store, entryPasswordOf(store, storePassword = openedWith ?: password.toCharArray()))
}

/**
 * The private-key entry password, which a PKCS#12 archive may keep equal to (or distinct
 * from) the store password. Verified by unlocking rather than assumed: a wrong guess here
 * yields a key manager that presents nothing.
 */
private fun entryPasswordOf(store: KeyStore, storePassword: CharArray): CharArray {
    val alias = store.aliases().asSequence().firstOrNull { store.isKeyEntry(it) }
        ?: throw ClientTlsException("证书里没有私钥条目（这更像是一张 CA 证书）")
    for (candidate in listOf(storePassword, CharArray(0))) {
        runCatching { store.getKey(alias, candidate) }.getOrNull()?.let { return candidate }
    }
    // A null password means "the store password", which is what most export tools write.
    runCatching { store.getKey(alias, null) }.getOrNull()?.let { return storePassword }
    throw ClientTlsException("私钥条目的口令与证书口令不一致，请核对 PKCS#12 的导出参数")
}

/**
 * Assemble an in-memory keystore from a PEM bundle: certificate blocks become the chain
 * (leaf first), the first PKCS#8 key block becomes the entry key.
 */
private fun parsePemBundle(material: String): LoadedKeyStore {
    val blocks = pemBlocks(material)
    val certificates = blocks.filter { it.label == "CERTIFICATE" }
        .map { certificateFromDer(it.body) }
    if (certificates.isEmpty()) {
        throw ClientTlsException("PEM 中没有找到证书块（BEGIN CERTIFICATE）")
    }
    val keyBlock = blocks.firstOrNull { it.label.endsWith("PRIVATE KEY") }
        ?: throw ClientTlsException("PEM 中没有找到私钥块；请把证书和私钥放在同一个文件里")
    if (keyBlock.label.startsWith("ENCRYPTED")) {
        throw ClientTlsException("不支持加密的 PEM 私钥；请先解密，或改用 PKCS#12 证书")
    }
    if (keyBlock.label != "PRIVATE KEY") {
        throw ClientTlsException(
            "不支持的私钥格式 ${keyBlock.label}；请用 openssl pkcs8 -topk8 -nocrypt 转成 PKCS#8，或改用 PKCS#12 证书",
        )
    }
    val privateKey = privateKeyFromPkcs8(keyBlock.body)
    val store = newEmptyKeyStore()
    // Internal only: the key was already decrypted by the user, and this password is never
    // written anywhere, so a throwaway one is used rather than the caller's.
    val entryPassword = Random.Default.nextBytes(16).joinToString("") { "%02x".format(it) }.toCharArray()
    store.setKeyEntry("client", privateKey, entryPassword, certificates.toTypedArray())
    return LoadedKeyStore(store, entryPassword)
}

/** Split `-----BEGIN LABEL----- base64 -----END LABEL-----` blocks out of a PEM document. */
internal fun pemBlocks(material: String): List<PemBlock> {
    val result = mutableListOf<PemBlock>()
    val pattern = Regex("-----BEGIN ([A-Z0-9 ]+)-----([^-]*)-----END [A-Z0-9 ]+-----", RegexOption.DOT_MATCHES_ALL)
    pattern.findAll(material).forEach { match ->
        val body = match.groupValues[2].filter { !it.isWhitespace() }
        if (body.isNotBlank()) {
            result += PemBlock(label = match.groupValues[1].trim(), body = body)
        }
    }
    return result
}

internal data class PemBlock(val label: String, val body: String)

private val KEY_ALGORITHMS = listOf("RSA", "EC", "DSA", "Ed25519", "X25519")

private fun privateKeyFromPkcs8(body: String): PrivateKey {
    val der = base64ToDer(body, "私钥")
    val spec = PKCS8EncodedKeySpec(der)
    var lastFailure: Exception? = null
    for (algorithm in KEY_ALGORITHMS) {
        val keyFactory = runCatching { KeyFactory.getInstance(algorithm) }.getOrNull() ?: continue
        try {
            return keyFactory.generatePrivate(spec)
        } catch (@Suppress("TooGenericExceptionCaught") failure: Exception) {
            lastFailure = failure
        }
    }
    throw ClientTlsException(
        "无法解析 PKCS#8 私钥（不支持的密钥算法）：${lastFailure?.message ?: "没有可用的 KeyFactory"}",
        lastFailure,
    )
}

/** Parse one or more X.509 certificates from PEM text or from a Base64-encoded DER blob. */
internal fun parseCertificates(material: String): List<X509Certificate> {
    if (material.contains("-----BEGIN")) {
        val blocks = pemBlocks(material).filter { it.label.contains("CERTIFICATE") }
        if (blocks.isEmpty()) throw ClientTlsException("CA 证书 PEM 中没有证书块")
        return blocks.map { certificateFromDer(it.body) }
    }
    val der = base64ToDer(material.filter { !it.isWhitespace() }, "CA 证书")
    val factory = CertificateFactory.getInstance("X.509")
    return ByteArrayInputStream(der).use { factory.generateCertificates(it).map { certificate -> certificate as X509Certificate } }
        .ifEmpty { throw ClientTlsException("CA 证书内容不是 X.509 证书") }
}

private fun certificateFromDer(body: String): X509Certificate {
    val der = base64ToDer(body, "证书")
    val factory = CertificateFactory.getInstance("X.509")
    return ByteArrayInputStream(der).use { factory.generateCertificate(it) } as? X509Certificate
        ?: throw ClientTlsException("证书内容不是 X.509 证书")
}

private fun base64ToDer(body: String, what: String): ByteArray = try {
    Base64.getMimeDecoder().decode(body)
} catch (failure: IllegalArgumentException) {
    throw ClientTlsException("$what 的 Base64 内容无法解码：${failure.message}", failure)
}

/**
 * A password-less in-memory keystore. `KeyStore.getDefaultType()` is the hardware
 * AndroidKeyStore on Android, so PKCS#12 is asked for first and only falls back when the
 * provider really lacks it.
 */
private fun newEmptyKeyStore(): KeyStore {
    var lastFailure: Exception? = null
    for (type in listOf("PKCS12", KeyStore.getDefaultType())) {
        try {
            return KeyStore.getInstance(type).apply { load(null, null) }
        } catch (@Suppress("TooGenericExceptionCaught") failure: Exception) {
            lastFailure = failure
        }
    }
    throw ClientTlsException("无法创建内存密钥库：${lastFailure?.javaClass?.simpleName}: ${lastFailure?.message}", lastFailure)
}
