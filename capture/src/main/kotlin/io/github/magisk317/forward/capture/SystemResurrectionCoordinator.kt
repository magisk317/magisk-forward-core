package io.github.magisk317.forward.capture

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.UserHandle
import io.github.magisk317.forward.contract.ForwardBroadcastContract
import io.github.magisk317.xposed.HookHelpers
import io.github.magisk317.xposed.capability.runtime.CoreRuntime
import io.github.magisk317.xposed.logging.XLog
import io.github.magisk317.xposed.runNonFatalCatching

/**
 * Privileged system-server resurrection and un-stopping coordinator.
 *
 * Allows system hooks running inside system_server (UID 1000) to clear
 * package STOPPED state in PackageManagerService and dispatch wake-up signals
 * to applications that would otherwise not receive standard broadcasts.
 */
object SystemResurrectionCoordinator {
    private const val TAG = "SystemResurrectionCoordinator"
    private const val DEFAULT_USER_ID = 0
    private const val EXPECTED_PARAM_COUNT = 3

    fun resolveUserId(userHandle: UserHandle): Int {
        return runCatching {
            val method = UserHandle::class.java.getMethod("getIdentifier")
            (method.invoke(userHandle) as? Int) ?: DEFAULT_USER_ID
        }.getOrDefault(DEFAULT_USER_ID)
    }

    fun isPackageStopped(systemContext: Context, packageName: String, userId: Int): Boolean {
        return runNonFatalCatching {
            val appInfo = getApplicationInfoForUser(systemContext, packageName, userId) ?: return false
            (appInfo.flags and ApplicationInfo.FLAG_STOPPED) != 0
        }.getOrElse { t ->
            XLog.w(
                message = "$TAG: isPackageStopped failed. pkg=%s user=%d err=%s",
                packageName,
                userId,
                t.message ?: t.javaClass.simpleName,
            )
            false
        }
    }

    fun getApplicationInfoForUser(systemContext: Context, packageName: String, userId: Int): ApplicationInfo? {
        val pm = systemContext.packageManager
        val asUser = runCatching {
            val method = pm.javaClass.methods.firstOrNull {
                it.name == "getApplicationInfoAsUser" && it.parameterTypes.size == EXPECTED_PARAM_COUNT
            } ?: return@runCatching null
            method.invoke(pm, packageName, CompatPackageManager.matchAllFlag(), userId) as? ApplicationInfo
        }.getOrNull()
        if (asUser != null) return asUser
        return CompatPackageManager.getApplicationInfo(pm, packageName)
    }

    fun clearPackageStoppedState(systemContext: Context, packageName: String, userId: Int): Boolean {
        val pm = systemContext.packageManager
        val reflected = runCatching {
            val method = pm.javaClass.methods.firstOrNull {
                it.name == "setPackageStoppedState" && it.parameterTypes.size == EXPECTED_PARAM_COUNT
            } ?: return@runCatching false
            method.invoke(pm, packageName, false, userId)
            true
        }.getOrDefault(false)
        if (reflected) return true

        val cmd = "cmd package set-stopped-state --user $userId $packageName false"
        return runShellCommand(cmd)
    }

    private fun runShellCommand(command: String): Boolean {
        return runCatching {
            val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
            val exitCode = process.waitFor()
            if (exitCode != 0) {
                XLog.w(message = "$TAG: shell command failed(%d): %s", exitCode, command)
            }
            exitCode == 0
        }.getOrElse {
            XLog.w(
                message = "$TAG: shell command exception: %s err=%s",
                command,
                it.message ?: it.javaClass.simpleName,
            )
            false
        }
    }

    fun wakeRecoveryService(
        systemContext: Context,
        modulePackage: String,
        serviceClassName: String?,
        userHandle: UserHandle,
        reason: String,
        eventId: String,
        token: String,
    ): Boolean {
        val className = serviceClassName?.takeIf { it.isNotBlank() } ?: return false
        val wakeIntent = Intent(ForwardBroadcastContract.recoveryWakeupAction(CoreRuntime.access.actionNamespace)).apply {
            setClassName(modulePackage, className)
            addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
            putExtra(ForwardBroadcastContract.EXTRA_FORCE_STOP_REASON, reason)
            putExtra(ForwardBroadcastContract.EXTRA_EVENT_ID, eventId)
            if (token.isBlank()) {
                XLog.w("$TAG: recovery wake token empty; receiver may use legacy compat bypass")
            } else {
                putExtra(ForwardBroadcastContract.EXTRA_IPC_TOKEN, token)
            }
        }
        val startedAsUser = runCatching {
            HookHelpers.callMethod(systemContext, "startServiceAsUser", wakeIntent, userHandle)
            true
        }.getOrElse { false }
        if (startedAsUser) return true
        return runCatching { systemContext.startService(wakeIntent) != null }.getOrDefault(false)
    }

    fun attemptForegroundRelaunch(
        systemContext: Context,
        modulePackage: String,
        activityClassName: String?,
        userHandle: UserHandle,
        sourcePackage: String,
        eventId: String,
    ): Boolean {
        val className = activityClassName?.takeIf { it.isNotBlank() } ?: return false
        val launchIntent = Intent(Intent.ACTION_MAIN).apply {
            setClassName(modulePackage, className)
            addCategory(Intent.CATEGORY_DEFAULT)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra("recovery_from_pkg", sourcePackage)
            putExtra("recovery_event_id", eventId)
        }

        return runCatching {
            HookHelpers.callMethod(systemContext, "startActivityAsUser", launchIntent, userHandle)
            true
        }.getOrElse {
            runCatching {
                systemContext.startActivity(launchIntent)
                true
            }.getOrDefault(false)
        }
    }
}
