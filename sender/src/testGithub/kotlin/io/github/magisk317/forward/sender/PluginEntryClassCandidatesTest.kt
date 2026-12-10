package io.github.magisk317.forward.sender

import io.github.magisk317.forward.sender.plugin.E2eePluginLoader
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Guards the plugin entry class names the loader resolves.
 *
 * The forwarding domain package rename moved the entry to `...forward...`, but
 * every plugin APK published before it still ships `...relay...` and published
 * artifacts are immutable, so dropping the legacy spelling silently breaks the
 * install of every already-released plugin.
 */
class PluginEntryClassCandidatesTest {
    @Test
    fun entryClassCandidatesLeadWithTheCurrentPackage() {
        assertEquals(
            "io.github.magisk317.forward.matrix.e2ee.plugin.PluginEntry",
            E2eePluginLoader.PLUGIN_ENTRY_CLASSES.first(),
        )
    }

    @Test
    fun entryClassCandidatesKeepThePackageOfPublishedPlugins() {
        assertTrue(
            "io.github.magisk317.relay.matrix.e2ee.plugin.PluginEntry" in
                E2eePluginLoader.PLUGIN_ENTRY_CLASSES,
            "plugins published before the package rename must keep loading",
        )
    }
}
