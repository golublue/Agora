package com.newoether.agora.data.local.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v50 adds drawer folders.
 *
 * Conversations gain `folderId` (null = unsorted list) and `pinnedAt`, which freezes the pinned
 * section order so new messages never move pinned rows. Existing pinned chats were ordered by
 * recency; pinnedAt 0 keeps them after newly pinned chats, which is stable without rewriting
 * their lastUpdated.
 *
 * Column additions are guarded: attachment-reference tests stage a current-schema database as an
 * older installed version and replay every migration, so a repeated `ADD COLUMN` must stay a
 * no-op instead of failing with "duplicate column name".
 */
val MIGRATION_49_50 = object : Migration(49, 50) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `chat_folders` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `isPinned` INTEGER NOT NULL DEFAULT 0,
                `pinnedAt` INTEGER NOT NULL DEFAULT 0,
                `positionAnchor` REAL,
                `createdAt` INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY(`id`)
            )
            """.trimIndent(),
        )
        if (!db.hasColumn("conversations", "folderId")) {
            db.execSQL("ALTER TABLE `conversations` ADD COLUMN `folderId` TEXT")
        }
        if (!db.hasColumn("conversations", "pinnedAt")) {
            db.execSQL("ALTER TABLE `conversations` ADD COLUMN `pinnedAt` INTEGER NOT NULL DEFAULT 0")
        }
    }
}

private fun SupportSQLiteDatabase.hasColumn(table: String, column: String): Boolean {
    query("PRAGMA table_info(`$table`)").use { cursor ->
        val nameIndex = cursor.getColumnIndex("name")
        while (cursor.moveToNext()) {
            if (cursor.getString(nameIndex) == column) return true
        }
    }
    return false
}
