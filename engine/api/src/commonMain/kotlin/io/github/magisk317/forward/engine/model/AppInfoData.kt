package io.github.magisk317.forward.engine.model

import io.github.magisk317.forward.contract.constant.AppSourceMode

interface AppInfoData {
    val packageName: String
    val label: String?
    val blocked: Boolean
    val sourceMode: AppSourceMode
    val notifyTemplate: String
}