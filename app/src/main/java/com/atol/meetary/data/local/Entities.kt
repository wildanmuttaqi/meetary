package com.atol.meetary.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import androidx.room.TypeConverter
import com.atol.meetary.data.remote.GeminiModelCatalog
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class MeetingStatus {
    RECORDING,
    FINALIZING,
    COMPLETED,
    ATTENTION_NEEDED
}

enum class ChunkStatus {
    QUEUED,
    PROCESSING,
    DONE,
    FAILED,
    SKIPPED_SILENT
}

enum class DocumentBreakdownStatus {
    ANALYZING,
    COMPLETED,
    FAILED
}

enum class MeetingTemplate {
    GENERAL,
    STANDUP,
    INTERVIEW,
    CLIENT,
    LECTURE
}

enum class TokenOperation {
    CHUNK,
    SUMMARY,
    QA,
    DOCUMENT,
    EDIT
}

enum class ThemePreference {
    SYSTEM,
    LIGHT,
    DARK
}

enum class AppLanguage {
    ID,
    EN
}

enum class SummaryLanguage {
    FOLLOW_UI,
    ID,
    EN,
    AUTO
}

@Serializable
data class DiscussionTopic(
    val topic: String = "",
    val summary: String = "",
    val outcome: String = ""
)

@Serializable
data class MindMapNode(
    val id: String = "root",
    val label: String = "",
    val note: String = "",
    val category: String = "",
    val children: List<MindMapNode> = emptyList()
)

@Serializable
data class BrainstormItem(
    val question: String = "",
    val purpose: String = "",
    val focusArea: String = ""
)

@Serializable
@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

data class ProjectListItem(
    @Embedded val project: ProjectEntity,
    val meetingCount: Int,
    val documentCount: Int
)

@Serializable
@Entity(
    tableName = "meetings",
    indices = [Index("projectId")]
)
data class MeetingEntity(
    @PrimaryKey val id: String,
    val title: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val durationMillis: Long = 0L,
    val status: MeetingStatus = MeetingStatus.RECORDING,
    val overview: String = "",
    val decisions: List<String> = emptyList(),
    val modelUsed: String = GeminiModelCatalog.DEFAULT_MODEL_ID,
    val lastError: String? = null,
    val projectTag: String = "",
    val template: MeetingTemplate = MeetingTemplate.GENERAL,
    val participants: List<String> = emptyList(),
    val agenda: List<String> = emptyList(),
    val discussionTopics: List<DiscussionTopic> = emptyList(),
    val openIssues: List<String> = emptyList(),
    val projectId: String? = null,
    val location: String = ""
)

@Serializable
@Entity(
    tableName = "document_breakdowns",
    indices = [Index("projectId"), Index("createdAtMillis")]
)
data class DocumentBreakdownEntity(
    @PrimaryKey val id: String,
    val projectId: String? = null,
    val title: String,
    val sourceFileName: String = "",
    val sourceMimeType: String = "text/plain",
    val sourceFilePath: String = "",
    val sourceTextExcerpt: String = "",
    val documentSummary: String = "",
    val processSteps: List<String> = emptyList(),
    val workflowMermaid: String = "",
    val brainstormPrompts: List<String> = emptyList(),
    val brainstormItems: List<BrainstormItem> = emptyList(),
    val mindMapRoot: MindMapNode = MindMapNode(id = "root", label = ""),
    val status: DocumentBreakdownStatus = DocumentBreakdownStatus.ANALYZING,
    val errorMessage: String? = null,
    val modelUsed: String = GeminiModelCatalog.DEFAULT_MODEL_ID,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Serializable
@Entity(
    tableName = "audio_chunks",
    foreignKeys = [
        ForeignKey(
            entity = MeetingEntity::class,
            parentColumns = ["id"],
            childColumns = ["meetingId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("meetingId")]
)
data class AudioChunkEntity(
    @PrimaryKey val id: String,
    val meetingId: String,
    val sequenceIndex: Int,
    val filePath: String,
    val startOffsetMillis: Long,
    val durationMillis: Long,
    val fileSizeBytes: Long,
    val status: ChunkStatus = ChunkStatus.QUEUED,
    val extractedJson: String? = null,
    val transcriptPreview: String = "",
    val errorMessage: String? = null,
    val attempts: Int = 0,
    val updatedAtMillis: Long
)

@Serializable
@Entity(
    tableName = "action_items",
    foreignKeys = [
        ForeignKey(
            entity = MeetingEntity::class,
            parentColumns = ["id"],
            childColumns = ["meetingId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("meetingId")]
)
data class ActionItemEntity(
    @PrimaryKey val id: String,
    val meetingId: String,
    val description: String,
    val owner: String = "",
    val dueHint: String = "",
    val isCompleted: Boolean = false,
    val sortOrder: Int = 0,
    val reminderAtMillis: Long? = null
)

@Serializable
@Entity(
    tableName = "meeting_bookmarks",
    foreignKeys = [
        ForeignKey(
            entity = MeetingEntity::class,
            parentColumns = ["id"],
            childColumns = ["meetingId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("meetingId")]
)
data class MeetingBookmarkEntity(
    @PrimaryKey val id: String,
    val meetingId: String,
    val offsetMillis: Long,
    val note: String,
    val createdAtMillis: Long
)

@Serializable
@Entity(
    tableName = "meeting_qa",
    foreignKeys = [
        ForeignKey(
            entity = MeetingEntity::class,
            parentColumns = ["id"],
            childColumns = ["meetingId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("meetingId")]
)
data class MeetingQaEntity(
    @PrimaryKey val id: String,
    val meetingId: String,
    val question: String,
    val answer: String,
    val createdAtMillis: Long
)

@Serializable
@Entity(
    tableName = "meeting_photos",
    foreignKeys = [
        ForeignKey(
            entity = MeetingEntity::class,
            parentColumns = ["id"],
            childColumns = ["meetingId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("meetingId")]
)
data class MeetingPhotoEntity(
    @PrimaryKey val id: String,
    val meetingId: String,
    val filePath: String,
    val caption: String = "",
    val createdAtMillis: Long
)

@Serializable
@Entity(
    tableName = "token_usage",
    foreignKeys = [
        ForeignKey(
            entity = MeetingEntity::class,
            parentColumns = ["id"],
            childColumns = ["meetingId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("meetingId"), Index("createdAtMillis")]
)
data class TokenUsageEntity(
    @PrimaryKey val id: String,
    val meetingId: String?,
    val modelId: String,
    val operation: TokenOperation,
    val promptTokens: Int,
    val outputTokens: Int,
    val totalTokens: Int,
    val createdAtMillis: Long
)

data class MeetingWithDetails(
    @Embedded val meeting: MeetingEntity,
    @Relation(parentColumn = "id", entityColumn = "meetingId")
    val chunks: List<AudioChunkEntity>,
    @Relation(parentColumn = "id", entityColumn = "meetingId")
    val actionItems: List<ActionItemEntity>,
    @Relation(parentColumn = "id", entityColumn = "meetingId")
    val bookmarks: List<MeetingBookmarkEntity> = emptyList(),
    @Relation(parentColumn = "id", entityColumn = "meetingId")
    val qaHistory: List<MeetingQaEntity> = emptyList(),
    @Relation(parentColumn = "id", entityColumn = "meetingId")
    val tokenUsages: List<TokenUsageEntity> = emptyList(),
    @Relation(parentColumn = "id", entityColumn = "meetingId")
    val photos: List<MeetingPhotoEntity> = emptyList()
)

data class MeetingListItem(
    @Embedded val meeting: MeetingEntity,
    val totalChunks: Int,
    val completedChunks: Int,
    val failedChunks: Int,
    val totalActionItems: Int,
    val completedActionItems: Int
)

data class OpenActionTaskItem(
    @Embedded val actionItem: ActionItemEntity,
    val meetingTitle: String,
    val projectTag: String,
    val meetingCreatedAtMillis: Long
)

data class TokenUsageAggregate(
    val promptTokens: Long,
    val outputTokens: Long,
    val totalTokens: Long,
    val requestCount: Int
)

class MeetaryConverters {
    private val json = Json { ignoreUnknownKeys = true }

    @TypeConverter
    fun fromStringList(items: List<String>): String = json.encodeToString(items)

    @TypeConverter
    fun toStringList(raw: String): List<String> =
        if (raw.isBlank()) emptyList() else runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())

    @TypeConverter
    fun fromDiscussionTopicList(items: List<DiscussionTopic>): String = json.encodeToString(items)

    @TypeConverter
    fun toDiscussionTopicList(raw: String): List<DiscussionTopic> =
        if (raw.isBlank()) emptyList() else runCatching { json.decodeFromString<List<DiscussionTopic>>(raw) }.getOrDefault(emptyList())

    @TypeConverter
    fun fromMindMapNode(node: MindMapNode): String = json.encodeToString(node)

    @TypeConverter
    fun toMindMapNode(raw: String): MindMapNode =
        if (raw.isBlank()) MindMapNode() else runCatching { json.decodeFromString<MindMapNode>(raw) }.getOrDefault(MindMapNode())

    @TypeConverter
    fun fromBrainstormItemList(items: List<BrainstormItem>): String = json.encodeToString(items)

    @TypeConverter
    fun toBrainstormItemList(raw: String): List<BrainstormItem> =
        if (raw.isBlank()) emptyList() else runCatching { json.decodeFromString<List<BrainstormItem>>(raw) }.getOrDefault(emptyList())

    @TypeConverter
    fun fromMeetingStatus(status: MeetingStatus): String = status.name

    @TypeConverter
    fun toMeetingStatus(raw: String): MeetingStatus =
        runCatching { MeetingStatus.valueOf(raw) }.getOrDefault(MeetingStatus.ATTENTION_NEEDED)

    @TypeConverter
    fun fromChunkStatus(status: ChunkStatus): String = status.name

    @TypeConverter
    fun toChunkStatus(raw: String): ChunkStatus =
        runCatching { ChunkStatus.valueOf(raw) }.getOrDefault(ChunkStatus.FAILED)

    @TypeConverter
    fun fromDocumentBreakdownStatus(status: DocumentBreakdownStatus): String = status.name

    @TypeConverter
    fun toDocumentBreakdownStatus(raw: String): DocumentBreakdownStatus =
        runCatching { DocumentBreakdownStatus.valueOf(raw) }.getOrDefault(DocumentBreakdownStatus.FAILED)

    @TypeConverter
    fun fromMeetingTemplate(template: MeetingTemplate): String = template.name

    @TypeConverter
    fun toMeetingTemplate(raw: String): MeetingTemplate =
        runCatching { MeetingTemplate.valueOf(raw) }.getOrDefault(MeetingTemplate.GENERAL)

    @TypeConverter
    fun fromTokenOperation(op: TokenOperation): String = op.name

    @TypeConverter
    fun toTokenOperation(raw: String): TokenOperation =
        runCatching { TokenOperation.valueOf(raw) }.getOrDefault(TokenOperation.CHUNK)
}
