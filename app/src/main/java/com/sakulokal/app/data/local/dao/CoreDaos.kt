package com.sakulokal.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sakulokal.app.data.local.entity.AppPreferenceEntity
import com.sakulokal.app.data.local.entity.CategoryEntity
import com.sakulokal.app.data.local.entity.RecurringBillEntity
import com.sakulokal.app.data.local.entity.WalletEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PreferenceDao {
    @Query("SELECT * FROM app_preferences WHERE id = 1")
    fun observePreferences(): Flow<AppPreferenceEntity?>

    @Query("SELECT * FROM app_preferences WHERE id = 1")
    suspend fun getPreferences(): AppPreferenceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(preferences: AppPreferenceEntity)
}

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets WHERE isArchived = 0 ORDER BY sortOrder ASC, id ASC")
    fun observeActiveWallets(): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllWallets(): List<WalletEntity>

    @Query("SELECT * FROM wallets WHERE id = :id")
    suspend fun getWalletById(id: Long): WalletEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(wallet: WalletEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(wallets: List<WalletEntity>): List<Long>

    @Update
    suspend fun update(wallet: WalletEntity)

    @Query("UPDATE wallets SET balanceIdr = balanceIdr + :deltaIdr, updatedAt = :updatedAt WHERE id = :walletId")
    suspend fun adjustBalance(walletId: Long, deltaIdr: Long, updatedAt: Long)

    @Query("UPDATE wallets SET isArchived = 1, updatedAt = :updatedAt WHERE id IN (:ids)")
    suspend fun archiveWallets(ids: List<Long>, updatedAt: Long): Int

    @Query("UPDATE wallets SET isArchived = 0, updatedAt = :updatedAt WHERE id IN (:ids)")
    suspend fun restoreArchivedWallets(ids: List<Long>, updatedAt: Long): Int

    @Query("DELETE FROM wallets")
    suspend fun deleteAll()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY parentId IS NOT NULL ASC, isDefault DESC, name ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY id ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: Long): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(category: CategoryEntity): Long

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int

    @Query("DELETE FROM categories WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}

@Dao
interface RecurringBillDao {
    @Query("SELECT * FROM recurring_bills ORDER BY isActive DESC, nextDueAt ASC")
    fun observeAll(): Flow<List<RecurringBillEntity>>

    @Query("SELECT * FROM recurring_bills WHERE isActive = 1 AND nextDueAt <= :nowMillis ORDER BY nextDueAt ASC")
    suspend fun getDueRules(nowMillis: Long): List<RecurringBillEntity>

    @Query("SELECT * FROM recurring_bills WHERE id = :id")
    suspend fun getById(id: Long): RecurringBillEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: RecurringBillEntity): Long

    @Update
    suspend fun update(rule: RecurringBillEntity)

    @Query("UPDATE recurring_bills SET subCategoryId = NULL WHERE subCategoryId IN (:categoryIds)")
    suspend fun clearSubCategories(categoryIds: List<Long>)

    @Query("DELETE FROM recurring_bills WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM recurring_bills")
    suspend fun deleteAll()
}
