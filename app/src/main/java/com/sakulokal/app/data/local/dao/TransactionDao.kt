package com.sakulokal.app.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import com.sakulokal.app.data.local.entity.CategoryEntity
import com.sakulokal.app.data.local.entity.TransactionEntity
import com.sakulokal.app.data.local.entity.TransactionSplitEntity
import com.sakulokal.app.data.local.entity.WalletEntity
import kotlinx.coroutines.flow.Flow

data class TransactionRelation(
    @Embedded val transaction: TransactionEntity,
    @Relation(
        parentColumn = "sourceWalletId",
        entityColumn = "id"
    )
    val sourceWallet: WalletEntity,
    @Relation(
        parentColumn = "destinationWalletId",
        entityColumn = "id"
    )
    val destinationWallet: WalletEntity?,
    @Relation(
        parentColumn = "categoryId",
        entityColumn = "id"
    )
    val category: CategoryEntity?,
    @Relation(
        parentColumn = "subCategoryId",
        entityColumn = "id"
    )
    val subCategory: CategoryEntity?,
    @Relation(
        parentColumn = "id",
        entityColumn = "transactionId"
    )
    val splits: List<TransactionSplitEntity>
)

@Dao
interface TransactionDao {
    @Transaction
    @Query(
        """
        SELECT * FROM transactions
        WHERE deletedAt IS NULL AND isDraft = 0
        ORDER BY occurredAt DESC, id DESC
        """
    )
    fun observePostedTransactions(): Flow<List<TransactionRelation>>

    @Transaction
    @Query(
        """
        SELECT * FROM transactions
        WHERE deletedAt IS NULL AND isDraft = 1
        ORDER BY occurredAt DESC, id DESC
        """
    )
    fun observeDraftTransactions(): Flow<List<TransactionRelation>>

    @Query("SELECT COUNT(*) FROM transactions WHERE deletedAt IS NULL AND isDraft = 1")
    fun observeDraftCount(): Flow<Int>

    @Transaction
    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getByIdWithDetails(id: Long): TransactionRelation?

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE receiptCode = :receiptCode AND deletedAt IS NULL LIMIT 1")
    suspend fun findByReceiptCode(receiptCode: String): TransactionEntity?

    @Transaction
    @Query(
        """
        SELECT * FROM transactions
        WHERE deletedAt IS NULL
          AND isDraft = 0
          AND (:startMillis IS NULL OR occurredAt >= :startMillis)
          AND (:endMillis IS NULL OR occurredAt <= :endMillis)
        ORDER BY occurredAt DESC, id DESC
        """
    )
    fun observePostedTransactionsInRange(startMillis: Long?, endMillis: Long?): Flow<List<TransactionRelation>>

    @Query(
        """
        SELECT * FROM transactions
        WHERE deletedAt IS NULL
          AND isDraft = 0
          AND occurredAt BETWEEN :startMillis AND :endMillis
        """
    )
    fun observePostedInRange(startMillis: Long, endMillis: Long): Flow<List<TransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSplits(splits: List<TransactionSplitEntity>)

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Query("DELETE FROM transaction_splits WHERE transactionId = :transactionId")
    suspend fun deleteSplitsForTransaction(transactionId: Long)

    @Query("SELECT DISTINCT transactionId FROM transaction_splits WHERE categoryId IN (:categoryIds)")
    suspend fun findTransactionIdsWithSplitCategories(categoryIds: List<Long>): List<Long>

    @Query("DELETE FROM transaction_splits WHERE transactionId IN (:transactionIds)")
    suspend fun deleteSplitsForTransactions(transactionIds: List<Long>)

    @Query("UPDATE transaction_splits SET subCategoryId = NULL WHERE subCategoryId IN (:categoryIds)")
    suspend fun clearSplitSubCategories(categoryIds: List<Long>)

    @Query("UPDATE transactions SET deletedAt = :deletedAt, updatedAt = :deletedAt WHERE id = :id")
    suspend fun softDelete(id: Long, deletedAt: Long)

    @Query("UPDATE transactions SET deletedAt = NULL, updatedAt = :updatedAt WHERE id = :id")
    suspend fun restoreSoftDeleted(id: Long, updatedAt: Long)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}
