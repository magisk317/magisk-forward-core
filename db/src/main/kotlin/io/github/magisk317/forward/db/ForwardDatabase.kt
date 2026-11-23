package io.github.magisk317.forward.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import java.util.UUID

/**
 * The forward-domain database. Owns everything the forwarding pipeline
 * records: events, sender dispatch logs, and the sender/route/filter/scheduled-task
 * configuration the UI edits.
 *
 * Version 3 repairs configuration primary keys; version 4 adds stable task identities;
 * version 5 replaces legacy sender/app flags with explicit control-plane state.
 */
@TypeConverters(ForwardDateConverter::class)
@Database(
    entities = [
        ForwardEventEntity::class,
        SenderDispatchLogEntity::class,
        ForwardSenderEntity::class,
        ForwardRouteRuleEntity::class,
        ForwardFilterRuleEntity::class,
        ForwardScheduledTaskEntity::class,
        ForwardAppInfoEntity::class,
        ForwardRuleEntity::class,
        ForwardMetaEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
abstract class ForwardDatabase : RoomDatabase() {

    abstract fun forwardEventDao(): ForwardEventDao

    abstract fun senderDispatchLogDao(): SenderDispatchLogDao

    abstract fun forwardScheduledTaskDao(): ForwardScheduledTaskDao

    abstract fun forwardFilterRuleDao(): ForwardFilterRuleDao

    abstract fun forwardRouteRuleDao(): ForwardRouteRuleDao

    abstract fun forwardSenderDao(): ForwardSenderDao

    abstract fun forwardAppInfoDao(): ForwardAppInfoDao

    abstract fun forwardRuleDao(): ForwardRuleDao

    abstract fun forwardMetaDao(): ForwardMetaDao

    companion object {
        const val NAME = "forward.db"

        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS forward_app_info (" +
                        "package_name TEXT NOT NULL PRIMARY KEY, label TEXT, blocked INTEGER NOT NULL, " +
                        "forwarding INTEGER NOT NULL, forwarding_configured INTEGER NOT NULL, " +
                        "notify_template TEXT NOT NULL)",
                )
                db.execSQL(
                    "ALTER TABLE forward_scheduled_task ADD COLUMN created_at INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS forward_meta (" +
                        "\"key\" TEXT NOT NULL, \"value\" TEXT NOT NULL, PRIMARY KEY(\"key\"))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS forward_rule (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "type TEXT NOT NULL DEFAULT 'sms', " +
                        "filed TEXT NOT NULL DEFAULT 'transpond_all', " +
                        "\"check\" TEXT NOT NULL DEFAULT 'is', " +
                        "value TEXT NOT NULL DEFAULT '', " +
                        "sender_id INTEGER NOT NULL DEFAULT 0, " +
                        "sms_template TEXT NOT NULL DEFAULT '', " +
                        "regex_replace TEXT NOT NULL DEFAULT '', " +
                        "sim_slot TEXT NOT NULL DEFAULT 'ALL', " +
                        "status INTEGER NOT NULL DEFAULT 1, " +
                        "time INTEGER NOT NULL, " +
                        "sender_list_json TEXT NOT NULL DEFAULT '[]', " +
                        "sender_logic TEXT NOT NULL DEFAULT 'ALL', " +
                        "silent_period_start INTEGER NOT NULL DEFAULT 0, " +
                        "silent_period_end INTEGER NOT NULL DEFAULT 0, " +
                        "silent_day_of_week TEXT NOT NULL DEFAULT '', " +
                        "title TEXT NOT NULL DEFAULT '')",
                )
            }
        }

        private val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE forward_scheduled_task ADD COLUMN sync_id TEXT NOT NULL DEFAULT ''",
                )
                db.execSQL("ALTER TABLE forward_scheduled_task ADD COLUMN conflict_id TEXT")
                db.execSQL(
                    "ALTER TABLE forward_scheduled_task ADD COLUMN conflict_side TEXT NOT NULL DEFAULT ''",
                )
                db.execSQL("ALTER TABLE forward_scheduled_task ADD COLUMN conflict_previous_status INTEGER")
                db.execSQL(
                    "ALTER TABLE forward_scheduled_task ADD COLUMN sync_deleted INTEGER NOT NULL DEFAULT 0",
                )

                val existingIds = mutableListOf<Pair<Long, String>>()
                db.query("SELECT id, sync_id FROM forward_scheduled_task").use { cursor ->
                    while (cursor.moveToNext()) existingIds.add(cursor.getLong(0) to cursor.getString(1))
                }
                missingScheduledTaskSyncIds(existingIds) { UUID.randomUUID().toString() }.forEach { (taskId, syncId) ->
                    db.execSQL(
                        "UPDATE forward_scheduled_task SET sync_id = ? WHERE id = ?",
                        arrayOf<Any>(syncId, taskId),
                    )
                }
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_forward_scheduled_task_sync_id " +
                        "ON forward_scheduled_task(sync_id)",
                )
            }
        }

        fun build(context: Context, name: String = NAME): ForwardDatabase =
            Room.databaseBuilder(context.applicationContext, ForwardDatabase::class.java, name)
                .addMigrations(
                    MIGRATION_1_2,
                    ForwardSchemaMigrations.MIGRATION_2_3,
                    MIGRATION_3_4,
                    ForwardSchemaMigrations.MIGRATION_4_5,
                )
                .build()

        fun buildInMemory(context: Context): ForwardDatabase =
            Room.inMemoryDatabaseBuilder(context.applicationContext, ForwardDatabase::class.java)
                .allowMainThreadQueries()
                .build()
    }
}

internal fun missingScheduledTaskSyncIds(
    existingIds: List<Pair<Long, String>>,
    createId: () -> String,
): List<Pair<Long, String>> = existingIds.filter { it.second.isBlank() }.map { (id, _) -> id to createId() }
