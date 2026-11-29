package com.projectx.pa.notes

import android.content.Context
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

// Notes have a database of their own, so adding them leaves the saved chats' tables untouched.
// Changing this table later needs a migration; its shape is recorded in android/app/schemas.

@Entity(tableName = "note")
data class NoteRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Dao
interface NoteDao {
    @Query("SELECT * FROM note ORDER BY updated_at DESC, id DESC")
    suspend fun all(): List<NoteRow>

    @Insert
    suspend fun insert(note: NoteRow)

    @Query("UPDATE note SET text = :text, updated_at = :at WHERE id = :id")
    suspend fun update(id: Long, text: String, at: Long)

    @Query("DELETE FROM note WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM note")
    suspend fun deleteAll()
}

/** The notes kept on the phone. It is left out of phone backups (res/xml/data_extraction_rules.xml). */
@Database(entities = [NoteRow::class], version = 1)
abstract class NoteDatabase : RoomDatabase() {
    abstract fun notes(): NoteDao

    companion object {
        @Volatile private var open: NoteDatabase? = null

        /** One shared database for the whole app. */
        fun of(context: Context): NoteDatabase = open ?: synchronized(this) {
            open ?: Room.databaseBuilder(context.applicationContext, NoteDatabase::class.java, "notes.db")
                // Deleted notes must really be gone, as for chats.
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

class RoomNoteStore(private val dao: NoteDao) : NoteStore {
    override suspend fun all(): List<Note> = dao.all().map { Note(it.id, it.text, it.updatedAt) }

    override suspend fun insert(text: String, at: Long) = dao.insert(NoteRow(text = text, updatedAt = at))

    override suspend fun update(id: Long, text: String, at: Long) = dao.update(id, text, at)

    override suspend fun delete(id: Long) = dao.delete(id)

    override suspend fun deleteAll() = dao.deleteAll()
}
