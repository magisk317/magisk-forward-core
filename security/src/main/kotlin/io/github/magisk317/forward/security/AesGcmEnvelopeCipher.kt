package io.github.magisk317.forward.security

/**
 * The envelope cipher is hosted once, in magisk-xposed-kit:backup
 * (`io.github.magisk317.xposed.backup.security`); these aliases keep the
 * forward-core API surface — and the sender module's imports and tests —
 * unchanged. The envelope format ("v1"/"v2" AES-256-GCM envelopes sealed by a
 * non-exportable AndroidKeyStore key) must stay byte-compatible with values
 * already stored on devices: change the kit implementation, never re-fork a copy.
 */
typealias AesGcmKeyProvider = io.github.magisk317.xposed.backup.security.AesGcmKeyProvider

typealias AndroidKeystoreKeyProvider = io.github.magisk317.xposed.backup.security.AndroidKeystoreEnvelopeKeyProvider

typealias AesGcmEnvelopeCipher = io.github.magisk317.xposed.backup.security.AesGcmEnvelopeCipher
