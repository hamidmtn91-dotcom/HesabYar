package ir.hesabyar.accounting.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface TransactionDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(item: TransactionEntity): Long

    @Query("SELECT * FROM transactions WHERE registered = 0 ORDER BY receivedAt DESC")
    suspend fun pending(): List<TransactionEntity>

    @Query("SELECT * FROM transactions ORDER BY receivedAt DESC")
    suspend fun all(): List<TransactionEntity>

    @Query("UPDATE transactions SET note = :note, registered = 1 WHERE id = :id")
    suspend fun register(id: Long, note: String)

    @Query("SELECT COALESCE(SUM(CASE WHEN type = 'واریز' THEN amountToman ELSE -amountToman END), 0) FROM transactions WHERE registered = 1")
    suspend fun calculatedBalance(): Long
}
