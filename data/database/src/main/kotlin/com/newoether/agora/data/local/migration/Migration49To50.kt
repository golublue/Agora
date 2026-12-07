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
        db.execSQL("ALTER TABLE `conversations` ADD COLUMN `folderId` TEXT")
        db.execSQL("ALTER TABLE `conversations` ADD COLUMN `pinnedAt` INTEGER NOT NULL DEFAULT 0")
    }
}
