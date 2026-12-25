package com.atol.meetary.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MeetingDao {

    @Query(
        """
        SELECT p.*,
            (SELECT COUNT(*) FROM meetings m WHERE m.projectId = p.id) AS meetingCount,
            (SELECT COUNT(*) FROM document_breakdowns d WHERE d.projectId = p.id) AS documentCount
        FROM projects p
        ORDER BY p.updatedAtMillis DESC
        """
    )
    fun observeProjects(): Flow<List<ProjectListItem>>

    @Query("SELECT * FROM projects WHERE id = :projectId")
    fun observeProject(projectId: String): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :projectId")
    suspend fun getProject(projectId: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ProjectEntity)

    @Update
    suspend fun updateProject(project: ProjectEntity)

    @Query("UPDATE meetings SET projectId = NULL WHERE projectId = :projectId")
    suspend fun clearProjectFromMeetings(projectId: String)

    @Query("UPDATE document_breakdowns SET projectId = NULL WHERE projectId = :projectId")
    suspend fun clearProjectFromDocuments(projectId: String)

    @Query("DELETE FROM projects WHERE id = :projectId")
    suspend fun deleteProjectById(projectId: String)

    @Transaction
    suspend fun deleteProjectKeepingItems(projectId: String) {
        clearProjectFromMeetings(projectId)
        clearProjectFromDocuments(projectId)
        deleteProjectById(projectId)
    }

    @Query(
        """
        SELECT m.*,
            (SELECT COUNT(*) FROM audio_chunks c WHERE c.meetingId = m.id) AS totalChunks,
            (SELECT COUNT(*) FROM audio_chunks c WHERE c.meetingId = m.id AND c.status IN ('DONE', 'SKIPPED_SILENT')) AS completedChunks,
            (SELECT COUNT(*) FROM audio_chunks c WHERE c.meetingId = m.id AND c.status = 'FAILED') AS failedChunks,
            (SELECT COUNT(*) FROM action_items a WHERE a.meetingId = m.id) AS totalActionItems,
            (SELECT COUNT(*) FROM action_items a WHERE a.meetingId = m.id AND a.isCompleted = 1) AS completedActionItems
        FROM meetings m
        WHERE m.projectId = :projectId
        ORDER BY m.createdAtMillis DESC
        """
    )
    fun observeMeetingsForProject(projectId: String): Flow<List<MeetingListItem>>

    @Query("SELECT * FROM document_breakdowns ORDER BY createdAtMillis DESC")
    fun observeAllDocumentBreakdowns(): Flow<List<DocumentBreakdownEntity>>

    @Query("SELECT * FROM document_breakdowns WHERE projectId = :projectId ORDER BY createdAtMillis DESC")
    fun observeDocumentBreakdownsForProject(projectId: String): Flow<List<DocumentBreakdownEntity>>

    @Query("SELECT * FROM document_breakdowns WHERE id = :docId")
    fun observeDocumentBreakdown(docId: String): Flow<DocumentBreakdownEntity?>

    @Query("SELECT * FROM document_breakdowns WHERE id = :docId")
    suspend fun getDocumentBreakdown(docId: String): DocumentBreakdownEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocumentBreakdown(doc: DocumentBreakdownEntity)

    @Update
    suspend fun updateDocumentBreakdown(doc: DocumentBreakdownEntity)

    @Query("DELETE FROM document_breakdowns WHERE id = :docId")
    suspend fun deleteDocumentBreakdown(docId: String)

    @Query("UPDATE meetings SET projectId = :projectId, updatedAtMillis = :updatedAt WHERE id = :meetingId")
    suspend fun updateMeetingProjectId(meetingId: String, projectId: String?, updatedAt: Long)

    @Query(
        """
        SELECT m.*,
            (SELECT COUNT(*) FROM audio_chunks c WHERE c.meetingId = m.id) AS totalChunks,
            (SELECT COUNT(*) FROM audio_chunks c WHERE c.meetingId = m.id AND c.status IN ('DONE', 'SKIPPED_SILENT')) AS completedChunks,
            (SELECT COUNT(*) FROM audio_chunks c WHERE c.meetingId = m.id AND c.status = 'FAILED') AS failedChunks,
            (SELECT COUNT(*) FROM action_items a WHERE a.meetingId = m.id) AS totalActionItems,
            (SELECT COUNT(*) FROM action_items a WHERE a.meetingId = m.id AND a.isCompleted = 1) AS completedActionItems
        FROM meetings m
        ORDER BY m.createdAtMillis DESC
        """
    )
    fun observeMeetingList(): Flow<List<MeetingListItem>>

    @Transaction
    @Query("SELECT * FROM meetings WHERE id = :meetingId")
    fun observeMeetingDetails(meetingId: String): Flow<MeetingWithDetails?>

    @Transaction
    @Query("SELECT * FROM meetings WHERE id = :meetingId")
    suspend fun getMeetingDetails(meetingId: String): MeetingWithDetails?

    @Query("SELECT * FROM meetings WHERE id = :meetingId")
    suspend fun getMeeting(meetingId: String): MeetingEntity?

    @Query("SELECT DISTINCT projectTag FROM meetings WHERE projectTag != '' ORDER BY projectTag ASC")
    fun observeProjectTags(): Flow<List<String>>

    @Query("SELECT * FROM audio_chunks WHERE meetingId = :meetingId ORDER BY sequenceIndex ASC")
    fun observeChunksForMeeting(meetingId: String): Flow<List<AudioChunkEntity>>

    @Query("SELECT * FROM audio_chunks WHERE meetingId = :meetingId ORDER BY sequenceIndex ASC")
    suspend fun getChunksForMeeting(meetingId: String): List<AudioChunkEntity>

    @Query("SELECT * FROM audio_chunks WHERE status IN ('QUEUED', 'FAILED') ORDER BY sequenceIndex ASC, updatedAtMillis ASC")
    suspend fun getPendingOrFailedChunks(): List<AudioChunkEntity>

    @Query("UPDATE audio_chunks SET status = 'QUEUED', updatedAtMillis = :nowMillis WHERE status = 'PROCESSING' AND updatedAtMillis < :olderThanMillis")
    suspend fun resetStaleProcessingChunks(olderThanMillis: Long, nowMillis: Long)

    @Query("SELECT * FROM meetings WHERE status IN ('FINALIZING', 'ATTENTION_NEEDED')")
    suspend fun getMeetingsAwaitingSummary(): List<MeetingEntity>

    @Query("SELECT * FROM meeting_bookmarks WHERE meetingId = :meetingId ORDER BY offsetMillis ASC")
    fun observeBookmarksForMeeting(meetingId: String): Flow<List<MeetingBookmarkEntity>>

    @Query("SELECT * FROM meeting_bookmarks WHERE meetingId = :meetingId ORDER BY offsetMillis ASC")
    suspend fun getBookmarksForMeeting(meetingId: String): List<MeetingBookmarkEntity>

    @Query(
        """
        SELECT a.*, m.title AS meetingTitle, m.projectTag AS projectTag, m.createdAtMillis AS meetingCreatedAtMillis
        FROM action_items a
        INNER JOIN meetings m ON m.id = a.meetingId
        WHERE a.isCompleted = 0
        ORDER BY m.createdAtMillis DESC, a.sortOrder ASC
        """
    )
    fun observeOpenActionTasks(): Flow<List<OpenActionTaskItem>>

    @Query("SELECT COUNT(*) FROM action_items WHERE isCompleted = 0")
    fun observeOpenActionCount(): Flow<Int>

    @Query(
        """
        SELECT COALESCE(SUM(promptTokens), 0) AS promptTokens,
               COALESCE(SUM(outputTokens), 0) AS outputTokens,
               COALESCE(SUM(totalTokens), 0) AS totalTokens,
               COUNT(*) AS requestCount
        FROM token_usage
        WHERE createdAtMillis >= :sinceMillis
        """
    )
    fun observeTokenUsageSince(sinceMillis: Long): Flow<TokenUsageAggregate>

    @Query(
        """
        SELECT COUNT(*) FROM token_usage
        WHERE LOWER(modelId) = LOWER(:modelId) AND createdAtMillis >= :sinceMillis
        """
    )
    fun observeRequestCountForModelSince(modelId: String, sinceMillis: Long): Flow<Int>

    @Query(
        """
        SELECT * FROM token_usage
        WHERE createdAtMillis >= :sinceMillis
        ORDER BY createdAtMillis DESC
        """
    )
    fun observeTokenUsageRowsSince(sinceMillis: Long): Flow<List<TokenUsageEntity>>

    @Query(
        """
        SELECT * FROM token_usage
        WHERE LOWER(modelId) = LOWER(:modelId) AND createdAtMillis >= :sinceMillis
        ORDER BY createdAtMillis DESC
        """
    )
    suspend fun getTokenUsageRowsForModelSince(modelId: String, sinceMillis: Long): List<TokenUsageEntity>

    @Query(
        """
        SELECT COALESCE(SUM(promptTokens), 0) AS promptTokens,
               COALESCE(SUM(outputTokens), 0) AS outputTokens,
               COALESCE(SUM(totalTokens), 0) AS totalTokens,
               COUNT(*) AS requestCount
        FROM token_usage
        """
    )
    fun observeAllTimeTokenUsage(): Flow<TokenUsageAggregate>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeeting(meeting: MeetingEntity)

    @Update
    suspend fun updateMeeting(meeting: MeetingEntity)

    @Query("UPDATE meetings SET title = :title, updatedAtMillis = :updatedAt WHERE id = :meetingId")
    suspend fun updateMeetingTitle(meetingId: String, title: String, updatedAt: Long)

    @Query("UPDATE meetings SET projectTag = :projectTag, updatedAtMillis = :updatedAt WHERE id = :meetingId")
    suspend fun updateMeetingProjectTag(meetingId: String, projectTag: String, updatedAt: Long)

    @Query("UPDATE meetings SET location = :location, updatedAtMillis = :updatedAt WHERE id = :meetingId")
    suspend fun updateMeetingLocation(meetingId: String, location: String, updatedAt: Long)

    @Query("UPDATE meetings SET template = :template, updatedAtMillis = :updatedAt WHERE id = :meetingId")
    suspend fun updateMeetingTemplate(meetingId: String, template: MeetingTemplate, updatedAt: Long)

    @Query("UPDATE meetings SET overview = :overview, updatedAtMillis = :updatedAt WHERE id = :meetingId")
    suspend fun updateMeetingOverview(meetingId: String, overview: String, updatedAt: Long)

    @Query("UPDATE meetings SET decisions = :decisions, updatedAtMillis = :updatedAt WHERE id = :meetingId")
    suspend fun updateMeetingDecisions(meetingId: String, decisions: List<String>, updatedAt: Long)

    @Query("UPDATE meetings SET participants = :participants, updatedAtMillis = :updatedAt WHERE id = :meetingId")
    suspend fun updateMeetingParticipants(meetingId: String, participants: List<String>, updatedAt: Long)

    @Query("UPDATE meetings SET agenda = :agenda, updatedAtMillis = :updatedAt WHERE id = :meetingId")
    suspend fun updateMeetingAgenda(meetingId: String, agenda: List<String>, updatedAt: Long)

    @Query("UPDATE meetings SET openIssues = :openIssues, updatedAtMillis = :updatedAt WHERE id = :meetingId")
    suspend fun updateMeetingOpenIssues(meetingId: String, openIssues: List<String>, updatedAt: Long)

    @Query("UPDATE meetings SET durationMillis = :durationMillis, updatedAtMillis = :updatedAt WHERE id = :meetingId")
    suspend fun updateMeetingDuration(meetingId: String, durationMillis: Long, updatedAt: Long)

    @Query("UPDATE meetings SET status = :status, lastError = :lastError, updatedAtMillis = :updatedAt WHERE id = :meetingId")
    suspend fun updateMeetingStatus(
        meetingId: String,
        status: MeetingStatus,
        lastError: String?,
        updatedAt: Long
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChunk(chunk: AudioChunkEntity)

    @Update
    suspend fun updateChunk(chunk: AudioChunkEntity)

    @Query("SELECT * FROM audio_chunks WHERE id = :chunkId")
    suspend fun getChunk(chunkId: String): AudioChunkEntity?

    @Query("DELETE FROM action_items WHERE meetingId = :meetingId")
    suspend fun deleteActionItemsForMeeting(meetingId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActionItems(items: List<ActionItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActionItem(item: ActionItemEntity)

    @Update
    suspend fun updateActionItem(item: ActionItemEntity)

    @Query("DELETE FROM action_items WHERE id = :actionItemId")
    suspend fun deleteActionItem(actionItemId: String)

    @Query("UPDATE action_items SET isCompleted = :isCompleted WHERE id = :actionItemId")
    suspend fun setActionItemCompleted(actionItemId: String, isCompleted: Boolean)

    @Query("UPDATE action_items SET reminderAtMillis = :reminderAtMillis WHERE id = :actionItemId")
    suspend fun setActionItemReminder(actionItemId: String, reminderAtMillis: Long?)

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM action_items WHERE meetingId = :meetingId")
    suspend fun nextActionItemSortOrder(meetingId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: MeetingBookmarkEntity)

    @Query("DELETE FROM meeting_bookmarks WHERE id = :bookmarkId")
    suspend fun deleteBookmark(bookmarkId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQa(qa: MeetingQaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhoto(photo: MeetingPhotoEntity)

    @Query("SELECT * FROM meeting_photos WHERE id = :photoId")
    suspend fun getPhoto(photoId: String): MeetingPhotoEntity?

    @Query("SELECT * FROM meeting_photos WHERE meetingId = :meetingId ORDER BY createdAtMillis ASC")
    suspend fun getPhotosForMeeting(meetingId: String): List<MeetingPhotoEntity>

    @Query("DELETE FROM meeting_photos WHERE id = :photoId")
    suspend fun deletePhoto(photoId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTokenUsage(usage: TokenUsageEntity)

    @Transaction
    suspend fun replaceSummaryAndActionItems(
        meeting: MeetingEntity,
        actionItems: List<ActionItemEntity>
    ) {
        updateMeeting(meeting)
        deleteActionItemsForMeeting(meeting.id)
        if (actionItems.isNotEmpty()) {
            insertActionItems(actionItems)
        }
    }

    @Query("DELETE FROM meetings WHERE id = :meetingId")
    suspend fun deleteMeeting(meetingId: String)

    // Snapshot queries for encrypted local backup & restore
    @Query("SELECT * FROM projects")
    suspend fun getAllProjects(): List<ProjectEntity>

    @Query("SELECT * FROM document_breakdowns")
    suspend fun getAllDocumentBreakdowns(): List<DocumentBreakdownEntity>

    @Query("SELECT * FROM meetings")
    suspend fun getAllMeetings(): List<MeetingEntity>

    @Query("SELECT * FROM audio_chunks")
    suspend fun getAllChunks(): List<AudioChunkEntity>

    @Query("SELECT * FROM action_items")
    suspend fun getAllActionItems(): List<ActionItemEntity>

    @Query("SELECT * FROM meeting_bookmarks")
    suspend fun getAllBookmarks(): List<MeetingBookmarkEntity>

    @Query("SELECT * FROM meeting_qa")
    suspend fun getAllQa(): List<MeetingQaEntity>

    @Query("SELECT * FROM meeting_photos")
    suspend fun getAllPhotos(): List<MeetingPhotoEntity>

    @Query("SELECT * FROM token_usage")
    suspend fun getAllTokenUsage(): List<TokenUsageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProjects(items: List<ProjectEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocumentBreakdowns(items: List<DocumentBreakdownEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeetings(items: List<MeetingEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChunks(items: List<AudioChunkEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmarks(items: List<MeetingBookmarkEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQaList(items: List<MeetingQaEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhotos(items: List<MeetingPhotoEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTokenUsages(items: List<TokenUsageEntity>)

    @Transaction
    suspend fun restoreBackupData(
        projects: List<ProjectEntity> = emptyList(),
        meetings: List<MeetingEntity>,
        documents: List<DocumentBreakdownEntity> = emptyList(),
        chunks: List<AudioChunkEntity>,
        actionItems: List<ActionItemEntity>,
        bookmarks: List<MeetingBookmarkEntity>,
        qaList: List<MeetingQaEntity>,
        photos: List<MeetingPhotoEntity> = emptyList(),
        tokenUsages: List<TokenUsageEntity>
    ) {
        insertProjects(projects)
        insertMeetings(meetings)
        insertDocumentBreakdowns(documents)
        insertChunks(chunks)
        insertActionItems(actionItems)
        insertBookmarks(bookmarks)
        insertQaList(qaList)
        insertPhotos(photos)
        insertTokenUsages(tokenUsages)
    }
}
