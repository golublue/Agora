package com.newoether.agora.data.local.migration

import android.app.Application
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.newoether.agora.data.local.ChatDatabase
import com.newoether.agora.data.local.ChatFolderEntity
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class Migration49To50Test {
    @Test fun upgradeAddsFoldersAndKeepsExistingChatsUnsorted() = runBlocking {
        var root = File(requireNotNull(System.getProperty("user.dir"))).absoluteFile
        while (!File(root, "app/schemas").isDirectory) root = requireNotNull(root.parentFile)
        val schema = Json.parseToJsonElement(
            File(
                root,
                "app/schemas/com.newoether.agora.data.local.ChatDatabase/49.json",
            ).readText(),
        ).jsonObject.getValue("database").jsonObject
        val context = ApplicationProvider.getApplicationContext<Application>()
        context.deleteDatabase(ChatDatabase.DB_NAME)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(ChatDatabase.DB_NAME)
                .callback(object : SupportSQLiteOpenHelper.Callback(49) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        schema.getValue("entities").jsonArray.forEach { entry ->
                            val table = entry.jsonObject
                            val name = table.getValue("tableName").jsonPrimitive.content
                            db.execSQL(
                                table.getValue("createSql").jsonPrimitive.content
                                    .replace("\${TABLE_NAME}", name),
                            )
                            table["indices"]?.jsonArray?.forEach {
                                db.execSQL(
                                    it.jsonObject.getValue("createSql").jsonPrimitive.content
                                        .replace("\${TABLE_NAME}", name),
                                )
                            }
                        }
                        db.execSQL(
                            """INSERT INTO conversations
                            (id,title,lastUpdated,dataChangedAt,isPinned,origin,graduated,draftText,hasUnreadGeneration,createdAt)
                            VALUES ('chat','Chat',7,7,1,'user',0,'',0,7)""",
                        )
                    }

                    override fun onUpgrade(
                        db: SupportSQLiteDatabase,
                        oldVersion: Int,
                        newVersion: Int,
                    ) = Unit
                }).build(),
        )
        try {
            helper.use { it.writableDatabase }
            val database = ChatDatabase.build(context)
            try {
                assertEquals(ChatDatabase.CURRENT_VERSION, database.openHelper.writableDatabase.version)
                database.openHelper.readableDatabase
                    .query("SELECT folderId, pinnedAt FROM conversations WHERE id = 'chat'")
                    .use {
                        assertTrue(it.moveToFirst())
                        assertTrue(it.isNull(0))
                        assertEquals(0L, it.getLong(1))
                    }

                val dao = database.chatDao()
                dao.upsertFolder(ChatFolderEntity(id = "f", name = "Folder", createdAt = 1))
                dao.setConversationFolder("chat", "f", 10)
                assertEquals(listOf("chat"), dao.getConversationIdsInFolder("f"))
                assertTrue(dao.setFolderPinned("f", true, 11) == 1)
                assertTrue(dao.getFolder("f")!!.isPinned)

                dao.detachConversationsFromFolder("f", 12)
                assertTrue(dao.getConversationIdsInFolder("f").isEmpty())
                assertEquals(1, dao.deleteFolderRow("f"))
            } finally {
                database.close()
            }
        } finally {
            context.deleteDatabase(ChatDatabase.DB_NAME)
        }
    }
}
