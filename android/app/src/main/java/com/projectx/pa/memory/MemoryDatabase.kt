package com.projectx.pa.memory

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.launch

// Memories have a database of their own, on the phone only (D-013). Nothing reads it to build what is
// sent to the server (docs/03-AI-AND-MEMORY.md §4). Changing this table later needs a migration; its
// shape is recorded in android/app/schemas.

@Entity(tableName = "memory")
data class MemoryRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memory ORDER BY updated_at DESC, id DESC")
    suspend fun all(): List<MemoryRow>

    @Insert
    suspend fun insert(memory: MemoryRow): Long

    @Query("UPDATE memory SET text = :text, updated_at = :at WHERE id = :id")
    suspend fun update(id: Long, text: String, at: Long)

    @Query("DELETE FROM memory WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM memory")
    suspend fun deleteAll()
}

/** The memories kept on the phone. It is left out of phone backups (res/xml/data_extraction_rules.xml). */
@Database(entities = [MemoryRow::class], version = 1)
abstract class MemoryDatabase : RoomDatabase() {
    abstract fun memories(): MemoryDao

    companion object {
        @Volatile private var open: MemoryDatabase? = null

        /** One shared database for the whole app. */
        fun of(context: Context): MemoryDatabase = open ?: synchronized(this) {
            open ?: Room.databaseBuilder(context.applicationContext, MemoryDatabase::class.java, "memories.db")
                // Deleted memories must really be gone, as for chats and notes.
                .setJournalMode(JournalMode.TRUNCATE)
                .addCallback(OverwriteDeleted)
                .build()
                .also { open = it }
        }
    }
}

private object OverwriteDeleted : RoomDatabase.Callback() {
    override fun onOpen(db: SupportSQLiteDatabase) {
        db.query("PRAGMA secure_delete = ON").use { it.moveToFirst() }
    }
}

class RoomMemoryStore(private val dao: MemoryDao) : MemoryStore {
    override suspend fun all(): List<Memory> = dao.all().map { Memory(it.id, it.text, it.createdAt, it.updatedAt) }

    override suspend fun insert(text: String, at: Long): Long =
        dao.insert(MemoryRow(text = text, createdAt = at, updatedAt = at))

    override suspend fun update(id: Long, text: String, at: Long) = dao.update(id, text, at)

    override suspend fun delete(id: Long) = dao.delete(id)

    override suspend fun deleteAll() = dao.deleteAll()
}

/** Memories as the whole app uses them. */
fun phoneMemories(context: Context, onChange: (MemoryState) -> Unit = {}): Memories =
    Memories(RoomMemoryStore(MemoryDatabase.of(context).memories()), System::currentTimeMillis, onChange)

/** The memories for the Memory screen. The work itself is in [Memories]. */
class MemoryViewModel(application: Application) : AndroidViewModel(application) {
    var state by mutableStateOf(MemoryState())
        private set

    private val memories = phoneMemories(application) { state = it }

    fun refresh() {
        viewModelScope.launch { memories.refresh() }
    }

    /** [id] null saves a new memory. */
    fun save(id: Long?, text: String) {
        viewModelScope.launch { if (id == null) memories.add(text) else memories.edit(id, text) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { memories.delete(id) }
    }

    fun deleteAll() {
        viewModelScope.launch { memories.deleteAll() }
    }

    /** Removes every memory, for Delete all data. False if the phone could not. */
    suspend fun eraseMemories(): Boolean = memories.deleteAll()
}
