package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "pending_messages")
data class PendingMessageEntity(
    @PrimaryKey val localId: String,
    val conversationId: String,
    val senderId: String,
    val senderName: String,
    val participantUidsCsv: String,
    val messageType: String,
    val plaintext: String,
    val mediaLocalUri: String = "",
    val retryCount: Int = 0,
    val status: String = "QUEUED",
    val lastError: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_messages")
data class CachedMessageEntity(
    @PrimaryKey val messageId: String,
    val conversationId: String,
    val senderId: String,
    val senderName: String,
    val messageType: String,
    val ciphertext: String,
    val ivBase64: String,
    val wrappedKeysJson: String,
    val mediaId: String,
    val mediaThumbBase64: String,
    val deliveryStatus: String,
    val deletedForAll: Boolean,
    val createdAtMs: Long
)

@Dao
interface PendingMessageDao {
    @Query("SELECT * FROM pending_messages WHERE conversationId = :conversationId ORDER BY createdAtMs ASC")
    fun observeForConversation(conversationId: String): Flow<List<PendingMessageEntity>>

    @Query("SELECT * FROM pending_messages ORDER BY createdAtMs ASC")
    suspend fun getAllPending(): List<PendingMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PendingMessageEntity)

    @Query("DELETE FROM pending_messages WHERE localId = :localId")
    suspend fun deleteById(localId: String)

    @Query("UPDATE pending_messages SET retryCount = retryCount + 1, status = :status, lastError = :error WHERE localId = :localId")
    suspend fun markRetry(localId: String, status: String, error: String)

    @Query("DELETE FROM pending_messages")
    suspend fun clearAll()
}

@Dao
interface CachedMessageDao {
    @Query("SELECT * FROM cached_messages WHERE conversationId = :conversationId ORDER BY createdAtMs ASC")
    fun observeForConversation(conversationId: String): Flow<List<CachedMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<CachedMessageEntity>)

    @Query("DELETE FROM cached_messages")
    suspend fun clearAll()
}

@Database(
    entities = [PendingMessageEntity::class, CachedMessageEntity::class],
    version = 1,
    exportSchema = false
)
abstract class OneSpaceDatabase : RoomDatabase() {
    abstract fun pendingMessageDao(): PendingMessageDao
    abstract fun cachedMessageDao(): CachedMessageDao

    companion object {
        @Volatile
        private var INSTANCE: OneSpaceDatabase? = null

        fun getInstance(context: Context): OneSpaceDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    OneSpaceDatabase::class.java,
                    "onespace_local.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
        }
    }
}
