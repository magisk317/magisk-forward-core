package io.github.magisk317.forward.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * forward.db schema repairs that change a primary key, kept next to the entities they fix.
 */
internal object ForwardSchemaMigrations {

    /**
     * Tables whose `id` lost `autoGenerate` when the forward domain moved out of the
     * product database, mapped to the DDL Room generates for them from version 3 on and
     * to their non-`id` columns.
     *
     * Without `autoGenerate` Room binds the caller's `0` instead of NULL, so every
     * "insert a new row" lands on the same primary key, and the DAOs'
     * `OnConflictStrategy.REPLACE` then deletes the row that was there: saving a second
     * forwarding channel made the first one disappear (and the same for filter rules,
     * route rules and scheduled tasks). The pre-split tables were
     * `INTEGER PRIMARY KEY AUTOINCREMENT`, so this restores the shipped contract rather
     * than inventing a new one.
     */
    val autoIncrementRepairs: Map<String, TableRepair> = linkedMapOf(
        "forward_sender" to TableRepair(
            ddl = "CREATE TABLE IF NOT EXISTS `forward_sender` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`type` INTEGER NOT NULL DEFAULT 1, `name` TEXT NOT NULL DEFAULT '', `json_setting` TEXT NOT NULL DEFAULT '', " +
                "`status` INTEGER NOT NULL DEFAULT 1, `time` INTEGER NOT NULL, `receive_code` INTEGER NOT NULL DEFAULT 1, " +
                "`receive_non_code` INTEGER NOT NULL DEFAULT 0, `receive_app_notify` INTEGER NOT NULL DEFAULT 1, " +
                "`receive_call_notify` INTEGER NOT NULL DEFAULT 0, `active_schedule_json` TEXT NOT NULL DEFAULT '', " +
                "`priority` INTEGER NOT NULL DEFAULT 0, `custom_template` TEXT NOT NULL DEFAULT '')",
            columns = listOf(
                "type", "name", "json_setting", "status", "time", "receive_code", "receive_non_code",
                "receive_app_notify", "receive_call_notify", "active_schedule_json", "priority", "custom_template",
            ),
        ),
        "forward_route_rule" to TableRepair(
            ddl = "CREATE TABLE IF NOT EXISTS `forward_route_rule` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`scope` INTEGER NOT NULL, `package_name` TEXT NOT NULL, `sender_id` INTEGER NOT NULL, " +
                "`update_time` INTEGER NOT NULL DEFAULT 0)",
            columns = listOf("scope", "package_name", "sender_id", "update_time"),
        ),
        "forward_filter_rule" to TableRepair(
            ddl = "CREATE TABLE IF NOT EXISTS `forward_filter_rule` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`msg_type` TEXT NOT NULL, `scope_type` TEXT NOT NULL, `scope_key` TEXT NOT NULL DEFAULT '', " +
                "`sender_id` INTEGER NOT NULL DEFAULT 0, `policy` TEXT NOT NULL, `match_mode` TEXT NOT NULL, " +
                "`pattern` TEXT NOT NULL, `enabled` INTEGER NOT NULL DEFAULT 1, `update_time` INTEGER NOT NULL DEFAULT 0)",
            columns = listOf(
                "msg_type", "scope_type", "scope_key", "sender_id", "policy", "match_mode", "pattern",
                "enabled", "update_time",
            ),
        ),
        "forward_scheduled_task" to TableRepair(
            ddl = "CREATE TABLE IF NOT EXISTS `forward_scheduled_task` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL DEFAULT '', `task_type` TEXT NOT NULL DEFAULT 'sms', `cron_expression` TEXT NOT NULL DEFAULT '', " +
                "`sim_slot` INTEGER NOT NULL DEFAULT 0, `mobiles` TEXT NOT NULL DEFAULT '', `content` TEXT NOT NULL DEFAULT '', " +
                "`status` INTEGER NOT NULL DEFAULT 1, `last_run_time` INTEGER NOT NULL DEFAULT 0, " +
                "`next_run_time` INTEGER NOT NULL DEFAULT 0, `created_at` INTEGER NOT NULL DEFAULT 0)",
            columns = listOf(
                "name", "task_type", "cron_expression", "sim_slot", "mobiles", "content", "status",
                "last_run_time", "next_run_time", "created_at",
            ),
        ),
    )

    /** One rebuilt table: the target DDL plus the columns carried over unchanged. */
    internal data class TableRepair(val ddl: String, val columns: List<String>)

    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            autoIncrementRepairs.forEach { (table, repair) -> rebuild(db, table, repair) }
        }
    }

    /**
     * Rebuild [table] with an auto-increment primary key and re-key whatever was
     * collapsed onto id 0.
     *
     * Order matters: rows that already carry a real id are copied first, which advances
     * the new table's sequence past them, and only then is the id-0 row copied without an
     * id so SQLite hands it the next free value. Reversing the two would let the re-keyed
     * row take an id that another row still owns.
     *
     * References are deliberately left alone: `sender_id = 0` in a route or filter rule
     * is also the column's "not bound" default, so rewriting it would invent a binding
     * the user never made. A rule that pointed at a channel lost to this bug stays
     * unbound and is re-picked in the UI.
     */
    private fun rebuild(db: SupportSQLiteDatabase, table: String, repair: TableRepair) {
        val staging = "${table}_autoincrement"
        val carried = repair.columns.joinToString(", ") { "`$it`" }
        db.execSQL(repair.ddl.replaceFirst("`$table`", "`$staging`"))
        db.execSQL("INSERT INTO `$staging` (`id`, $carried) SELECT `id`, $carried FROM `$table` WHERE `id` <> 0")
        db.execSQL("INSERT INTO `$staging` ($carried) SELECT $carried FROM `$table` WHERE `id` = 0")
        db.execSQL("DROP TABLE `$table`")
        db.execSQL("ALTER TABLE `$staging` RENAME TO `$table`")
    }
}
