package io.github.magisk317.forward.db

import java.io.File
import java.lang.reflect.Proxy
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Guards the primary-key contract that v1/v2 of forward.db broke.
 *
 * The configuration tables lost `autoGenerate` in the split, Room then started binding
 * the view models' "0 means this is a new row" sentinel as a real primary key, and the
 * DAOs' REPLACE conflict strategy turned every second insert into a delete. These
 * assertions exist because the drift was invisible while reading the entity alone: the
 * schema Room emits is the contract, and the migration has to agree with it.
 */
class ForwardSchemaMigrationsTest {

    @Test
    fun configurationTables_keepAnAutoIncrementPrimaryKey() {
        val schema = exportedSchema(3)
        REPAIRED_TABLES.forEach { table ->
            val createSql = schema.getValue(table)
            assertTrue(
                createSql.contains("PRIMARY KEY AUTOINCREMENT", ignoreCase = true),
                "$table no longer generates its id: $createSql",
            )
        }
    }

    @Test
    fun migration4To5_rebuildsConfigurationTablesAndMapsLegacyValues() {
        val statements = mutableListOf<String>()
        val database = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java),
        ) { _, method, args ->
            if (method.name == "execSQL") statements += args!![0] as String
            null
        } as SupportSQLiteDatabase

        ForwardSchemaMigrations.MIGRATION_4_5.migrate(database)

        assertEquals(4, ForwardSchemaMigrations.MIGRATION_4_5.startVersion)
        assertEquals(5, ForwardSchemaMigrations.MIGRATION_4_5.endVersion)
        assertEquals(8, statements.size)

        val senderCreate = statements[0]
        assertTrue(senderCreate.contains("`subscriptions_mask` INTEGER NOT NULL DEFAULT 7"), senderCreate)
        assertTrue(senderCreate.contains("`active_schedule_json` TEXT NOT NULL DEFAULT ''"), senderCreate)
        assertTrue(senderCreate.contains("PRIMARY KEY AUTOINCREMENT"), senderCreate)
        val senderCopy = statements[1]
        listOf(
            "`id`", "`type`", "`name`", "`json_setting`", "`status`", "`time`",
            "`active_schedule_json`", "`priority`", "`custom_template`",
        ).forEach { assertTrue(senderCopy.contains(it), senderCopy) }
        listOf("receive_code", "receive_non_code", "receive_app_notify", "receive_call_notify")
            .forEach { assertTrue(senderCopy.contains(it), senderCopy) }
        assertTrue(senderCopy.contains("CASE WHEN `receive_code` = 1 THEN 1"), senderCopy)
        assertTrue(senderCopy.contains("CASE WHEN `receive_non_code` = 1 THEN 2"), senderCopy)
        assertTrue(senderCopy.contains("CASE WHEN `receive_app_notify` = 1 THEN 4"), senderCopy)
        assertTrue(senderCopy.contains("CASE WHEN `receive_call_notify` = 1 THEN 8"), senderCopy)
        assertTrue(senderCopy.endsWith("FROM `forward_sender`"), senderCopy)
        assertEquals("DROP TABLE `forward_sender`", statements[2])
        assertEquals("ALTER TABLE `forward_sender_v5` RENAME TO `forward_sender`", statements[3])

        val appInfoCreate = statements[4]
        assertTrue(appInfoCreate.contains("`source_mode` TEXT NOT NULL DEFAULT 'UNCONFIGURED'"), appInfoCreate)
        val appInfoCopy = statements[5]
        listOf("`package_name`", "`label`", "`blocked`", "`notify_template`")
            .forEach { assertTrue(appInfoCopy.contains(it), appInfoCopy) }
        assertTrue(appInfoCopy.contains("WHEN `forwarding` <> 0 THEN 'ENABLED'"), appInfoCopy)
        assertTrue(appInfoCopy.contains("WHEN `forwarding_configured` <> 0 THEN 'DISABLED'"), appInfoCopy)
        assertTrue(appInfoCopy.contains("WHEN 1 = 1 THEN 'UNCONFIGURED' END"), appInfoCopy)
        assertTrue(appInfoCopy.endsWith("FROM `forward_app_info`"), appInfoCopy)
        assertEquals("DROP TABLE `forward_app_info`", statements[6])
        assertEquals("ALTER TABLE `forward_app_info_v5` RENAME TO `forward_app_info`", statements[7])
    }

    @Test
    fun sourceModeBackfill_preservesEnabledForInconsistentLegacyFlags() {
        assertEquals("ENABLED", ForwardSchemaMigrations.sourceModeFromLegacyFlags(forwarding = true, configured = false))
        assertEquals("DISABLED", ForwardSchemaMigrations.sourceModeFromLegacyFlags(forwarding = false, configured = true))
        assertEquals("UNCONFIGURED", ForwardSchemaMigrations.sourceModeFromLegacyFlags(forwarding = false, configured = false))
    }

    @Test
    fun schemaV5_replacesLegacyConfigurationColumns() {
        val schema = exportedSchema(5)
        val senderSql = schema.getValue("forward_sender")
        assertTrue(senderSql.contains("`subscriptions_mask` INTEGER NOT NULL DEFAULT 7"), senderSql)
        listOf("receive_code", "receive_non_code", "receive_app_notify", "receive_call_notify")
            .forEach { assertFalse(senderSql.contains(it), senderSql) }

        val appInfoSql = schema.getValue("forward_app_info")
        assertTrue(appInfoSql.contains("`source_mode` TEXT NOT NULL DEFAULT 'UNCONFIGURED'"), appInfoSql)
        assertFalse(appInfoSql.contains("`forwarding`"), appInfoSql)
        assertFalse(appInfoSql.contains("`forwarding_configured`"), appInfoSql)
    }

    @Test
    fun scheduledTasksHaveStableSyncIdsInNextSchema() {
        val schemaFile = workspaceFile(
            "db/schemas/io.github.magisk317.forward.db.ForwardDatabase/5.json",
        )
        assertTrue(schemaFile.isFile, "ForwardDatabase v5 schema with stable task IDs is missing")

        val root = Json.parseToJsonElement(schemaFile.readText()).jsonObject
        val task = root.getValue("database").jsonObject.getValue("entities").jsonArray
            .map { it.jsonObject }
            .single { it.getValue("tableName").jsonPrimitive.content == "forward_scheduled_task" }
        val createSql = task.getValue("createSql").jsonPrimitive.content
        assertTrue(createSql.contains("`sync_id` TEXT NOT NULL"), createSql)
        assertTrue(createSql.contains("`conflict_id` TEXT"), createSql)
        assertTrue(createSql.contains("`conflict_side` TEXT NOT NULL"), createSql)
        assertTrue(createSql.contains("`conflict_previous_status` INTEGER"), createSql)
        assertTrue(createSql.contains("`sync_deleted` INTEGER NOT NULL"), createSql)
        val syncIndex = task.getValue("indices").jsonArray.map { it.jsonObject }
            .single { it.getValue("name").jsonPrimitive.content == "index_forward_scheduled_task_sync_id" }
        assertEquals("true", syncIndex.getValue("unique").jsonPrimitive.content)
    }

    @Test
    fun migrationGeneratesIdsOnlyForLegacyRowsWithoutOne() {
        val generated = missingScheduledTaskSyncIds(
            existingIds = listOf(1L to "", 2L to "already-stable"),
            createId = { "new-stable-id" },
        )

        assertEquals(listOf(1L to "new-stable-id"), generated)
    }

    @Test
    fun noTableDeclaresAPlainIdPrimaryKey() {
        val plainId = exportedSchema(3).filter { (_, createSql) ->
            PLAIN_ID_PRIMARY_KEY.containsMatchIn(createSql)
        }
        assertTrue(
            plainId.isEmpty(),
            "Tables with a non-generated id primary key collide on the new-row sentinel 0: ${plainId.keys}",
        )
    }

    @Test
    fun migrationDdl_matchesTheSchemaRoomGenerates() {
        val schema = exportedSchema(3)
        ForwardSchemaMigrations.autoIncrementRepairs.forEach { (table, repair) ->
            assertEquals(schema.getValue(table), repair.ddl, "Migration DDL drifted for $table")
        }
    }

    @Test
    fun repairCarriesEveryNonIdColumnOfTheTable() {
        val schema = exportedSchema(3)
        ForwardSchemaMigrations.autoIncrementRepairs.forEach { (table, repair) ->
            val body = schema.getValue(table).substringAfter("(").substringBeforeLast("(")
                .let { sql -> sql.substring(0, sql.lastIndexOf(")")) }
            val columns = COLUMN_NAMES.findAll(body).map { it.groupValues[1] }.filter { it != "id" }.toList()
            assertEquals(columns, repair.columns, "$table copy list does not match its columns")
        }
    }

    private fun exportedSchema(version: Int): Map<String, String> {
        val file = workspaceFile("db/schemas/io.github.magisk317.forward.db.ForwardDatabase/$version.json")
        val entities = Json.parseToJsonElement(file.readText())
            .jsonObject.getValue("database").jsonObject.getValue("entities").jsonArray
        return entities.associate { element ->
            val entity = element.jsonObject
            val name = entity.getValue("tableName").jsonPrimitive.content
            name to entity.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", name)
        }
    }

    /**
     * Walks up from the test working directory, the way the schema contract test does.
     * Two shapes: host workspace (the kit sits at forward/core/) and the kit's own
     * standalone build (schemas right under the repository root).
     */
    private fun workspaceFile(relativeToForwardCore: String): File {
        var directory: File? = File("").absoluteFile
        while (directory != null) {
            val hostCandidate = File(directory, "forward/core/$relativeToForwardCore")
            if (hostCandidate.isFile) return hostCandidate
            val standaloneCandidate = File(directory, relativeToForwardCore)
            if (standaloneCandidate.isFile) return standaloneCandidate
            directory = directory.parentFile
        }
        error("$relativeToForwardCore not found from ${File("").absolutePath}")
    }

    private companion object {
        val REPAIRED_TABLES = listOf(
            "forward_sender",
            "forward_route_rule",
            "forward_filter_rule",
            "forward_scheduled_task",
        )
        val PLAIN_ID_PRIMARY_KEY = Regex("`id` INTEGER NOT NULL")
        val COLUMN_NAMES = Regex("`([a-z_]+)`")
    }
}
