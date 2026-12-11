package com.projectx.pa.reminders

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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// Reminders have a database of their own, like notes, so the chats' and notes' tables stay untouched.
// Changing this table later needs a migration; its shape is recorded in android/app/schemas.

@Entity(tableName = "reminder")
data class ReminderRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val at: Long,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    /** When its notification was shown; null while it is still to come. */
    @ColumnInfo(name = "shown_at") val shownAt: Long?,
    /** How often it comes back: [Repeat.code]. 0 for once. Added in version 2. */
    @ColumnInfo(name = "repeat_rule", defaultValue = "0") val repeatRule: Int = 0,
)

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminder ORDER BY at ASC, id ASC")
    suspend fun all(): List<ReminderRow>

    @Query("SELECT * FROM reminder WHERE id = :id")
    suspend fun find(id: Long): ReminderRow?

    @Insert
    suspend fun insert(reminder: ReminderRow): Long

    @Query("UPDATE reminder SET shown_at = :shownAt WHERE id = :id")
    suspend fun markShown(id: Long, shownAt: Long)

    @Query("UPDATE reminder SET at = :at WHERE id = :id")
    suspend fun moveTo(id: Long, at: Long)

    @Query("DELETE FROM reminder WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM reminder")
    suspend fun deleteAll()
}

/** The reminders kept on the phone. It is left out of phone backups (res/xml/data_extraction_rules.xml). */
@Database(entities = [ReminderRow::class], version = 2)
abstract class ReminderDatabase : RoomDatabase() {
    abstract fun reminders(): ReminderDao

    companion object {
        @Volatile private var open: ReminderDatabase? = null

        /** One shared database for the whole app, including the parts that wake it for a reminder. */
        fun of(context: Context): ReminderDatabase = open ?: synchronized(this) {
            open ?: Room.databaseBuilder(context.applicationContext, ReminderDatabase::class.java, "reminders.db")
                // Deleted reminders must really be gone, as for chats and notes.
                .setJournalMode(JournalMode.TRUNCATE)
                .addCallback(OverwriteDeleted)
                .addMigrations(AddRepeat)
                .build()
                .also { open = it }
        }
    }
}

/** Version 2 adds repeating reminders; every saved reminder stays a one-off. */
private object AddRepeat : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE reminder ADD COLUMN repeat_rule INTEGER NOT NULL DEFAULT 0")
    }
}

private object OverwriteDeleted : RoomDatabase.Callback() {
    override fun onOpen(db: SupportSQLiteDatabase) {
        db.query("PRAGMA secure_delete = ON").use { it.moveToFirst() }
    }
}

class RoomReminderStore(private val dao: ReminderDao) : ReminderStore {
    private fun ReminderRow.toReminder() = Reminder(id, text, at, createdAt, shownAt, Repeat.of(repeatRule))

    override suspend fun all(): List<Reminder> = dao.all().map { it.toReminder() }

    override suspend fun find(id: Long): Reminder? = dao.find(id)?.toReminder()

    override suspend fun insert(text: String, at: Long, createdAt: Long, repeat: Repeat): Long =
        dao.insert(ReminderRow(text = text, at = at, createdAt = createdAt, shownAt = null, repeatRule = repeat.code))

    override suspend fun markShown(id: Long, shownAt: Long) = dao.markShown(id, shownAt)

    override suspend fun moveTo(id: Long, at: Long) = dao.moveTo(id, at)

    override suspend fun delete(id: Long) = dao.delete(id)

    override suspend fun deleteAll() = dao.deleteAll()
}
