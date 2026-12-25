package com.atol.meetary.data.backup

import android.content.Context
import android.net.Uri
import com.atol.meetary.data.local.ActionItemEntity
import com.atol.meetary.data.local.AudioChunkEntity
import com.atol.meetary.data.local.DocumentBreakdownEntity
import com.atol.meetary.data.local.MeetingBookmarkEntity
import com.atol.meetary.data.local.MeetingDao
import com.atol.meetary.data.local.MeetingEntity
import com.atol.meetary.data.local.MeetingPhotoEntity
import com.atol.meetary.data.local.MeetingQaEntity
import com.atol.meetary.data.local.ProjectEntity
import com.atol.meetary.data.local.TokenUsageEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Serializable
data class MeetaryBackupSnapshot(
    val version: Int = 2,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val projects: List<ProjectEntity> = emptyList(),
    val meetings: List<MeetingEntity> = emptyList(),
    val documents: List<DocumentBreakdownEntity> = emptyList(),
    val chunks: List<AudioChunkEntity> = emptyList(),
    val actionItems: List<ActionItemEntity> = emptyList(),
    val bookmarks: List<MeetingBookmarkEntity> = emptyList(),
    val qaList: List<MeetingQaEntity> = emptyList(),
    val photos: List<MeetingPhotoEntity> = emptyList(),
    val tokenUsages: List<TokenUsageEntity> = emptyList()
)

// Portable AES-256-GCM backup keyed with PBKDF2-HMAC-SHA256 so backups restore across devices.
object EncryptedBackupManager {

    private val MAGIC = "MTRYBK01".toByteArray(Charsets.US_ASCII)
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val PBKDF2_ITERATIONS = 100_000
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encryptSnapshot(snapshot: MeetaryBackupSnapshot, passphrase: String): ByteArray {
        require(passphrase.length >= 6) { "Passphrase must be at least 6 characters" }
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val key = deriveKey(passphrase, salt)

        val plaintext = json.encodeToString(snapshot).toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext)

        return ByteArrayOutputStream().apply {
            write(MAGIC)
            write(salt)
            write(iv)
            write(ciphertext)
        }.toByteArray()
    }

    fun decryptSnapshot(encoded: ByteArray, passphrase: String): MeetaryBackupSnapshot {
        val headerSize = MAGIC.size + SALT_BYTES + IV_BYTES
        require(encoded.size > headerSize) { "Backup file is incomplete or invalid" }
        val fileMagic = encoded.copyOfRange(0, MAGIC.size)
        require(fileMagic.contentEquals(MAGIC)) { "Unsupported backup file format" }

        val salt = encoded.copyOfRange(MAGIC.size, MAGIC.size + SALT_BYTES)
        val iv = encoded.copyOfRange(MAGIC.size + SALT_BYTES, headerSize)
        val ciphertext = encoded.copyOfRange(headerSize, encoded.size)
        val key = deriveKey(passphrase, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plaintext = cipher.doFinal(ciphertext)
        return json.decodeFromString<MeetaryBackupSnapshot>(String(plaintext, Charsets.UTF_8))
    }

    suspend fun exportToUri(
        context: Context,
        uri: Uri,
        dao: MeetingDao,
        passphrase: String
    ): Int = withContext(Dispatchers.IO) {
        val snapshot = MeetaryBackupSnapshot(
            projects = dao.getAllProjects(),
            meetings = dao.getAllMeetings(),
            documents = dao.getAllDocumentBreakdowns(),
            chunks = dao.getAllChunks(),
            actionItems = dao.getAllActionItems(),
            bookmarks = dao.getAllBookmarks(),
            qaList = dao.getAllQa(),
            photos = dao.getAllPhotos(),
            tokenUsages = dao.getAllTokenUsage()
        )
        val bytes = encryptSnapshot(snapshot, passphrase)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(bytes)
        } ?: error("Cannot open destination file for backup")
        snapshot.meetings.size
    }

    suspend fun restoreFromUri(
        context: Context,
        uri: Uri,
        dao: MeetingDao,
        passphrase: String
    ): Int = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Cannot read selected backup file")
        val snapshot = decryptSnapshot(bytes, passphrase)
        dao.restoreBackupData(
            projects = snapshot.projects,
            meetings = snapshot.meetings,
            documents = snapshot.documents,
            chunks = snapshot.chunks,
            actionItems = snapshot.actionItems,
            bookmarks = snapshot.bookmarks,
            qaList = snapshot.qaList,
            photos = snapshot.photos,
            tokenUsages = snapshot.tokenUsages
        )
        snapshot.meetings.size
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val bytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }
}
