package com.ivankovalskyi.tarai.data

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
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.ivankovalskyi.tarai.domain.DrawnCard
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import java.util.UUID

/** A finished reading kept in the on-device history. Nothing here ever leaves the phone. */
@Entity(tableName = "readings")
data class SavedReading(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val createdAt: Long = System.currentTimeMillis(),
    val question: String,
    val spreadID: String,
    val cards: List<DrawnCard>,
    val interpretation: String,
    val languageCode: String,
)

@Dao
interface ReadingDao {
    /** Newest first. */
    @Query("SELECT * FROM readings ORDER BY createdAt DESC")
    fun all(): Flow<List<SavedReading>>

    @Query("SELECT * FROM readings WHERE id = :id")
    fun byID(id: String): Flow<SavedReading?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reading: SavedReading)

    @Query("DELETE FROM readings WHERE id = :id")
    suspend fun delete(id: String)
}

class CardsConverter {
    @TypeConverter
    fun encode(cards: List<DrawnCard>): String = Json.encodeToString(cards)

    @TypeConverter
    fun decode(json: String): List<DrawnCard> = runCatching { Json.decodeFromString<List<DrawnCard>>(json) }.getOrDefault(emptyList())
}

@Database(entities = [SavedReading::class], version = 1)
@TypeConverters(CardsConverter::class)
abstract class HistoryDatabase : RoomDatabase() {
    abstract fun readings(): ReadingDao

    companion object {
        fun open(context: Context): HistoryDatabase =
            Room.databaseBuilder(context, HistoryDatabase::class.java, "history.db").build()
    }
}
