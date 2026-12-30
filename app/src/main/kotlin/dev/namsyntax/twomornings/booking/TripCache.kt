package dev.namsyntax.twomornings.booking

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
import java.util.concurrent.Callable
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Entity(tableName = "notebook")
internal data class Entry(@PrimaryKey val scope: String, val payload: String)

@Dao
internal interface Entries {
    @Query("SELECT payload FROM notebook WHERE scope = :scope")
    fun read(scope: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun write(entry: Entry)

    @Query("DELETE FROM notebook WHERE scope = :scope")
    fun remove(scope: String)
}

@Database(entities = [Entry::class], version = 1)
internal abstract class TripCache : RoomDatabase() {
    abstract fun entries(): Entries

    fun <T> atomic(block: Entries.() -> T): T = runInTransaction(Callable { entries().block() })

    companion object {
        @Volatile private var instance: TripCache? = null

        fun get(context: Context) = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, TripCache::class.java, "trips.db")
                .build().also { instance = it }
        }
    }
}

internal inline fun <reified T> Entries.readAs(scope: String): T? =
    read(scope)?.let { Json.decodeFromString<T>(it) }

internal inline fun <reified T> Entries.save(scope: String, value: T) =
    write(Entry(scope, Json.encodeToString(value)))

@Serializable
internal data class Snapshot(
    val account: Account?,
    val calendar: List<Night>,
    val trips: List<Trip>,
    val inbox: List<Trip>,
    val syncedAt: Long,
)
