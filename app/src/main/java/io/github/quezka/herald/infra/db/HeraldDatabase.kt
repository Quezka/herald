package io.github.quezka.herald.infra.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "calls")
data class CallEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val name: String,
    val number: String,
    val label: String,
    val goal: String,
    val outcome: String,
    val durationMs: Long,
    val summary: String,
    val backend: String,
)

@Entity(
    tableName = "turns",
    foreignKeys = [ForeignKey(entity = CallEntity::class, parentColumns = ["id"], childColumns = ["callId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("callId")],
)
data class TurnEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val callId: Long,
    val position: Int,
    val speaker: String,
    val text: String,
    val atMs: Long,
)

@Dao
interface CallDao {
    @Query("SELECT * FROM calls ORDER BY startedAt DESC")
    fun calls(): Flow<List<CallEntity>>

    @Query("SELECT * FROM turns ORDER BY callId, position")
    fun turns(): Flow<List<TurnEntity>>

    @Query("SELECT * FROM calls WHERE id = :id")
    suspend fun call(id: Long): CallEntity?

    @Query("SELECT * FROM turns WHERE callId = :id ORDER BY position")
    suspend fun turnsOf(id: Long): List<TurnEntity>

    @Insert
    suspend fun insert(call: CallEntity): Long

    @Insert
    suspend fun insertTurns(turns: List<TurnEntity>)

    @Transaction
    suspend fun insertWithTurns(call: CallEntity, turns: (Long) -> List<TurnEntity>): Long {
        val id = insert(call)
        insertTurns(turns(id))
        return id
    }
}

@Database(entities = [CallEntity::class, TurnEntity::class], version = 1, exportSchema = true)
abstract class HeraldDatabase : RoomDatabase() {
    abstract fun calls(): CallDao

    companion object {
        fun open(context: Context): HeraldDatabase =
            Room.databaseBuilder(context, HeraldDatabase::class.java, "herald.db").build()
    }
}
