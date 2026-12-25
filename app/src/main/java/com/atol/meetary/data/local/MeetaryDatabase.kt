package com.atol.meetary.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ProjectEntity::class,
        MeetingEntity::class,
        DocumentBreakdownEntity::class,
        AudioChunkEntity::class,
        ActionItemEntity::class,
        MeetingBookmarkEntity::class,
        MeetingQaEntity::class,
        MeetingPhotoEntity::class,
        TokenUsageEntity::class
    ],
    version = 8,
    exportSchema = false
)
@TypeConverters(MeetaryConverters::class)
abstract class MeetaryDatabase : RoomDatabase() {
    abstract fun meetingDao(): MeetingDao

    companion object {
        @Volatile
        private var instance: MeetaryDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE meetings ADD COLUMN projectTag TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE meetings ADD COLUMN template TEXT NOT NULL DEFAULT 'GENERAL'")
                db.execSQL("ALTER TABLE action_items ADD COLUMN reminderAtMillis INTEGER")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS meeting_bookmarks (
                        id TEXT NOT NULL PRIMARY KEY,
                        meetingId TEXT NOT NULL,
                        offsetMillis INTEGER NOT NULL,
                        note TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        FOREIGN KEY(meetingId) REFERENCES meetings(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_meeting_bookmarks_meetingId ON meeting_bookmarks(meetingId)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS meeting_qa (
                        id TEXT NOT NULL PRIMARY KEY,
                        meetingId TEXT NOT NULL,
                        question TEXT NOT NULL,
                        answer TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        FOREIGN KEY(meetingId) REFERENCES meetings(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_meeting_qa_meetingId ON meeting_qa(meetingId)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS token_usage (
                        id TEXT NOT NULL PRIMARY KEY,
                        meetingId TEXT,
                        modelId TEXT NOT NULL,
                        operation TEXT NOT NULL,
                        promptTokens INTEGER NOT NULL,
                        outputTokens INTEGER NOT NULL,
                        totalTokens INTEGER NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        FOREIGN KEY(meetingId) REFERENCES meetings(id) ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_token_usage_meetingId ON token_usage(meetingId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_token_usage_createdAtMillis ON token_usage(createdAtMillis)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE meetings ADD COLUMN participants TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE meetings ADD COLUMN agenda TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE meetings ADD COLUMN discussionTopics TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE meetings ADD COLUMN openIssues TEXT NOT NULL DEFAULT '[]'")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS projects (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        description TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        updatedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("ALTER TABLE meetings ADD COLUMN projectId TEXT")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_meetings_projectId ON meetings(projectId)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS document_breakdowns (
                        id TEXT NOT NULL PRIMARY KEY,
                        projectId TEXT,
                        title TEXT NOT NULL,
                        sourceFileName TEXT NOT NULL,
                        sourceMimeType TEXT NOT NULL,
                        sourceTextExcerpt TEXT NOT NULL,
                        documentSummary TEXT NOT NULL,
                        processSteps TEXT NOT NULL,
                        brainstormPrompts TEXT NOT NULL,
                        mindMapRoot TEXT NOT NULL,
                        status TEXT NOT NULL,
                        errorMessage TEXT,
                        modelUsed TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        updatedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_document_breakdowns_projectId ON document_breakdowns(projectId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_document_breakdowns_createdAtMillis ON document_breakdowns(createdAtMillis)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE meetings ADD COLUMN location TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS meeting_photos (
                        id TEXT NOT NULL PRIMARY KEY,
                        meetingId TEXT NOT NULL,
                        filePath TEXT NOT NULL,
                        caption TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        FOREIGN KEY(meetingId) REFERENCES meetings(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_meeting_photos_meetingId ON meeting_photos(meetingId)")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE document_breakdowns ADD COLUMN workflowMermaid TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE document_breakdowns ADD COLUMN brainstormItems TEXT NOT NULL DEFAULT '[]'")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE document_breakdowns ADD COLUMN sourceFilePath TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): MeetaryDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MeetaryDatabase::class.java,
                    "meetary.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
                    .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
