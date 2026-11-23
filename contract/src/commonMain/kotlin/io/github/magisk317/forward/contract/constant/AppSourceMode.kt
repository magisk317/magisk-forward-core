package io.github.magisk317.forward.contract.constant

import kotlinx.serialization.Serializable

@Serializable
enum class AppSourceMode {
    UNCONFIGURED,
    ENABLED,
    DISABLED,
}
