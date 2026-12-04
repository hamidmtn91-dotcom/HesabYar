package ir.hesabyar.accounting.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "transactions",
    indices = [Index(value = ["fingerprint"], unique = true)]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bankName: String,
    val amountToman: Long,
    val type: String,
    val receivedAt: Long,
    val note: String = "",
    val rawText: String,
    val fingerprint: String,
    val registered: Boolean = false
)
