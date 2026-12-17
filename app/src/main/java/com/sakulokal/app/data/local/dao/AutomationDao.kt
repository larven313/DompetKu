package com.sakulokal.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sakulokal.app.data.local.entity.NotificationLogEntity
import com.sakulokal.app.data.local.entity.NotificationRuleEntity
import com.sakulokal.app.data.local.entity.ProductCatalogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AutomationDao {
    @Query("SELECT * FROM product_catalog_items ORDER BY updatedAt DESC")
    fun observeProductCatalog(): Flow<List<ProductCatalogEntity>>

    @Query("SELECT * FROM product_catalog_items WHERE barcode = :barcode LIMIT 1")
    suspend fun findProductByBarcode(barcode: String): ProductCatalogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProduct(item: ProductCatalogEntity): Long

    @Query("DELETE FROM product_catalog_items WHERE id = :id")
    suspend fun deleteProductById(id: Long)

    @Query("DELETE FROM product_catalog_items")
    suspend fun deleteAllProducts()

    @Query("SELECT * FROM notification_rules WHERE isEnabled = 1 ORDER BY priority DESC, id ASC")
    suspend fun getEnabledNotificationRules(): List<NotificationRuleEntity>

    @Query("SELECT * FROM notification_rules ORDER BY priority DESC, id ASC")
    fun observeNotificationRules(): Flow<List<NotificationRuleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotificationRule(rule: NotificationRuleEntity): Long

    @Update
    suspend fun updateNotificationRule(rule: NotificationRuleEntity)

    @Query("DELETE FROM notification_rules WHERE id = :id")
    suspend fun deleteNotificationRuleById(id: Long)

    @Query("DELETE FROM notification_rules")
    suspend fun deleteAllNotificationRules()

    @Query(
        """
        SELECT COUNT(*) FROM notification_logs
        WHERE contentHash = :contentHash AND receivedAt >= :sinceMillis
        """
    )
    suspend fun countRecentDuplicateLogs(contentHash: String, sinceMillis: Long): Int

    @Query("SELECT * FROM notification_logs ORDER BY receivedAt DESC LIMIT 30")
    fun observeRecentNotificationLogs(): Flow<List<NotificationLogEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertNotificationLog(log: NotificationLogEntity): Long

    @Query("DELETE FROM notification_logs WHERE id NOT IN (SELECT id FROM notification_logs ORDER BY receivedAt DESC LIMIT 30)")
    suspend fun trimNotificationLogs()

    @Query("DELETE FROM notification_logs")
    suspend fun deleteAllNotificationLogs()
}
