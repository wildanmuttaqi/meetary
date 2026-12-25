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
        MeetingEntity::class,
        AudioChunkEntity::class,
        ActionItemEntity::class,
        MeetingBookmarkEntity::class,
        MeetingQaEntity::class,
        TokenUsageEntity::class
    ],
    version = 3,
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

        fun getInstance(context: Context): MeetaryDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MeetaryDatabase::class.java,
                    "meetary.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
