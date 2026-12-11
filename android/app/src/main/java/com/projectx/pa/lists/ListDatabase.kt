package com.projectx.pa.lists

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

// Lists have a database of their own, like notes and reminders, so the other tables stay untouched.
// Changing this table later needs a migration; its shape is recorded in android/app/schemas.

@Entity(tableName = "list_item")
data class ListItemRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** The list's name, as [usableListName] tidies it. */
    val list: String,
    val text: String,
    val done: Boolean,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Dao
interface ListItemDao {
    @Query("SELECT * FROM list_item ORDER BY id ASC")
    suspend fun all(): List<ListItemRow>

    @Insert
    suspend fun insert(item: ListItemRow): Long

    @Query("UPDATE list_item SET done = :done WHERE id = :id")
    suspend fun setDone(id: Long, done: Boolean)

    @Query("DELETE FROM list_item WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM list_item WHERE list = :list AND done = 1")
    suspend fun deleteDone(list: String)

    @Query("DELETE FROM list_item WHERE list = :list")
    suspend fun deleteList(list: String)

    @Query("DELETE FROM list_item")
    suspend fun deleteAll()
}

/** The lists kept on the phone. It is left out of phone backups (res/xml/data_extraction_rules.xml). */
@Database(entities = [ListItemRow::class], version = 1)
abstract class ListDatabase : RoomDatabase() {
    abstract fun items(): ListItemDao

    companion object {
        @Volatile private var open: ListDatabase? = null

        fun of(context: Context): ListDatabase = open ?: synchronized(this) {
            open ?: Room.databaseBuilder(context.applicationContext, ListDatabase::class.java, "lists.db")
                // Deleted items must really be gone, as for notes.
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

class RoomListStore(private val dao: ListItemDao) : ListStore {
    override suspend fun all(): List<ListItem> = dao.all().map { ListItem(it.id, it.list, it.text, it.done, it.createdAt) }

    override suspend fun insert(list: String, text: String, createdAt: Long): Long =
        dao.insert(ListItemRow(list = list, text = text, done = false, createdAt = createdAt))

    override suspend fun setDone(id: Long, done: Boolean) = dao.setDone(id, done)

    override suspend fun delete(id: Long) = dao.delete(id)

    override suspend fun deleteDone(list: String) = dao.deleteDone(list)

    override suspend fun deleteList(list: String) = dao.deleteList(list)

    override suspend fun deleteAll() = dao.deleteAll()
}

/** Lists as the whole app uses them. */
fun phoneLists(context: Context, onChange: (ListsState) -> Unit = {}): Lists =
    Lists(RoomListStore(ListDatabase.of(context).items()), clock = System::currentTimeMillis, onChange = onChange)
