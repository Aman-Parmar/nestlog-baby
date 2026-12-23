package com.singhsec.nestlog.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import com.singhsec.nestlog.core.ChildData
import com.singhsec.nestlog.core.EntryData
import com.singhsec.nestlog.core.EntryType
import com.singhsec.nestlog.core.GrowthData
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "children")
data class ChildEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val birthEpochDay: Long,
    val colorIndex: Int = 0,
    val createdAtMs: Long = 0
) {
    fun toData() = ChildData(id, name, birthEpochDay, colorIndex, createdAtMs)
    companion object {
        fun from(c: ChildData) = ChildEntity(c.id, c.name, c.birthEpochDay, c.colorIndex, c.createdAtMs)
    }
}

@Entity(
    tableName = "entries",
    indices = [Index(value = ["childId", "startMs"]), Index(value = ["childId", "type", "endMs"])]
)
data class EntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val childId: Long,
    val type: String,
    val startMs: Long,
    val endMs: Long? = null,
    val amountMl: Double? = null,
    val side: String? = null,
    val subtype: String? = null,
    val note: String = "",
    val tempC: Double? = null,
    val leftMs: Long = 0,
    val rightMs: Long = 0,
    val source: String = "phone"
) {
    fun toData() = EntryData(
        id, childId, EntryType.fromName(type), startMs, endMs, amountMl,
        side, subtype, note, tempC, leftMs, rightMs, source
    )
    companion object {
        fun from(e: EntryData) = EntryEntity(
            e.id, e.childId, e.type.name, e.startMs, e.endMs, e.amountMl,
            e.side, e.subtype, e.note, e.tempC, e.leftMs, e.rightMs, e.source
        )
    }
}

@Entity(tableName = "growth", indices = [Index(value = ["childId", "atMs"])])
data class GrowthEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val childId: Long,
    val atMs: Long,
    val weightKg: Double? = null,
    val heightCm: Double? = null,
    val headCm: Double? = null
) {
    fun toData() = GrowthData(id, childId, atMs, weightKg, heightCm, headCm)
    companion object {
        fun from(g: GrowthData) = GrowthEntity(g.id, g.childId, g.atMs, g.weightKg, g.heightCm, g.headCm)
    }
}

@Entity(tableName = "milestones", primaryKeys = ["childId", "key"])
data class MilestoneEntity(
    val childId: Long,
    val key: String,
    val doneAtMs: Long
)

@Dao
interface NesthavenDao {
    @Query("SELECT * FROM children ORDER BY createdAtMs ASC")
    fun childrenFlow(): Flow<List<ChildEntity>>

    @Query("SELECT * FROM children ORDER BY createdAtMs ASC")
    suspend fun children(): List<ChildEntity>

    @Insert suspend fun insertChild(child: ChildEntity): Long
    @Update suspend fun updateChild(child: ChildEntity)
    @Query("DELETE FROM children WHERE id = :id") suspend fun deleteChild(id: Long)
    @Query("DELETE FROM entries WHERE childId = :childId") suspend fun deleteEntriesForChild(childId: Long)
    @Query("DELETE FROM growth WHERE childId = :childId") suspend fun deleteGrowthForChild(childId: Long)
    @Query("DELETE FROM milestones WHERE childId = :childId") suspend fun deleteMilestonesForChild(childId: Long)

    @Query("SELECT * FROM entries WHERE childId = :childId ORDER BY startMs DESC")
    fun entriesFlow(childId: Long): Flow<List<EntryEntity>>

    @Query("SELECT * FROM entries ORDER BY startMs ASC")
    suspend fun allEntries(): List<EntryEntity>

    @Query("SELECT * FROM entries WHERE childId = :childId ORDER BY startMs DESC LIMIT 1")
    suspend fun latestEntry(childId: Long): EntryEntity?

    @Query(
        "SELECT * FROM entries WHERE childId = :childId AND type IN ('BREAST','BOTTLE','SOLIDS') " +
            "ORDER BY startMs DESC LIMIT 1"
    )
    suspend fun latestFeed(childId: Long): EntryEntity?

    @Query(
        "SELECT * FROM entries WHERE childId = :childId AND type = 'DIAPER' ORDER BY startMs DESC LIMIT 1"
    )
    suspend fun latestDiaper(childId: Long): EntryEntity?

    @Query("SELECT * FROM entries WHERE childId = :childId AND endMs IS NULL AND type IN ('BREAST','SLEEP','PUMP','TUMMY') ORDER BY startMs DESC")
    suspend fun runningEntries(childId: Long): List<EntryEntity>

    @Query("SELECT * FROM entries WHERE source = :source LIMIT 1")
    suspend fun entryBySource(source: String): EntryEntity?

    /** Dedupe watch/widget events; a stopped timer carries start+stop event ids in source. */
    @Query("SELECT * FROM entries WHERE source LIKE '%' || :eventId || '%' LIMIT 1")
    suspend fun entryByEventId(eventId: String): EntryEntity?

    @Query(
        "SELECT * FROM entries WHERE childId = :childId AND type = 'BREAST' " +
            "ORDER BY startMs DESC LIMIT 1"
    )
    suspend fun latestBreast(childId: Long): EntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntry(entry: EntryEntity): Long

    @Update suspend fun updateEntry(entry: EntryEntity)
    @Query("DELETE FROM entries WHERE id = :id") suspend fun deleteEntry(id: Long)

    @Query("SELECT * FROM growth WHERE childId = :childId ORDER BY atMs ASC")
    fun growthFlow(childId: Long): Flow<List<GrowthEntity>>

    @Query("SELECT * FROM growth ORDER BY atMs ASC")
    suspend fun allGrowth(): List<GrowthEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGrowth(growth: GrowthEntity): Long

    @Query("DELETE FROM growth WHERE id = :id") suspend fun deleteGrowth(id: Long)

    @Query("SELECT * FROM milestones WHERE childId = :childId")
    fun milestonesFlow(childId: Long): Flow<List<MilestoneEntity>>

    @Query("SELECT * FROM milestones")
    suspend fun allMilestones(): List<MilestoneEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMilestone(m: MilestoneEntity)

    @Query("DELETE FROM milestones WHERE childId = :childId AND key = :key")
    suspend fun deleteMilestone(childId: Long, key: String)
}

@Database(
    entities = [ChildEntity::class, EntryEntity::class, GrowthEntity::class, MilestoneEntity::class],
    version = 1,
    exportSchema = true
)
abstract class NesthavenDb : RoomDatabase() {
    abstract fun dao(): NesthavenDao

    companion object {
        @Volatile private var instance: NesthavenDb? = null
        fun get(context: Context): NesthavenDb =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    NesthavenDb::class.java,
                    "nesthaven.db"
                ).build().also { instance = it }
            }
    }
}
