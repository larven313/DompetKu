package com.sakulokal.app.data.local

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.sakulokal.app.data.local.dao.AiSummaryDao
import com.sakulokal.app.data.local.dao.AutomationDao
import com.sakulokal.app.data.local.dao.CategoryDao
import com.sakulokal.app.data.local.dao.DebtDao
import com.sakulokal.app.data.local.dao.PreferenceDao
import com.sakulokal.app.data.local.dao.RecurringBillDao
import com.sakulokal.app.data.local.dao.SavingsGoalDao
import com.sakulokal.app.data.local.dao.TransactionDao
import com.sakulokal.app.data.local.dao.WalletDao
import com.sakulokal.app.data.local.entity.AiSummaryCacheEntity
import com.sakulokal.app.data.local.entity.AppPreferenceEntity
import com.sakulokal.app.data.local.entity.BudgetAllocationTemplateEntity
import com.sakulokal.app.data.local.entity.BudgetEntity
import com.sakulokal.app.data.local.entity.CategoryEntity
import com.sakulokal.app.data.local.entity.DebtEntity
import com.sakulokal.app.data.local.entity.DebtPaymentEntity
import com.sakulokal.app.data.local.entity.NotificationLogEntity
import com.sakulokal.app.data.local.entity.NotificationRuleEntity
import com.sakulokal.app.data.local.entity.ProductCatalogEntity
import com.sakulokal.app.data.local.entity.RecurringBillEntity
import com.sakulokal.app.data.local.entity.SavingsGoalEntity
import com.sakulokal.app.data.local.entity.TransactionEntity
import com.sakulokal.app.data.local.entity.TransactionSplitEntity
import com.sakulokal.app.data.local.entity.WalletEntity
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Database(
    entities = [
        AppPreferenceEntity::class,
        WalletEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        TransactionSplitEntity::class,
        ProductCatalogEntity::class,
        NotificationRuleEntity::class,
        NotificationLogEntity::class,
        BudgetEntity::class,
        BudgetAllocationTemplateEntity::class,
        RecurringBillEntity::class,
        SavingsGoalEntity::class,
        DebtEntity::class,
        DebtPaymentEntity::class,
        AiSummaryCacheEntity::class
    ],
    version = 4,
    exportSchema = true
)
@TypeConverters(RoomConverters::class)
abstract class SakuLokalDatabase : RoomDatabase() {
    abstract fun preferenceDao(): PreferenceDao
    abstract fun walletDao(): WalletDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun automationDao(): AutomationDao
    abstract fun recurringBillDao(): RecurringBillDao
    abstract fun aiSummaryDao(): AiSummaryDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun debtDao(): DebtDao

    companion object {
        const val DATABASE_NAME = "sakulokal_encrypted.db"

        /**
         * Migrasi v1 -> v2: menambahkan indeks cepat pencarian barcode struk dan kolom defaultWalletId.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_preferences ADD COLUMN defaultWalletId INTEGER")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_transactions_inputSource ON transactions(inputSource)"
                )
            }
        }

        /**
         * Migrasi v2 -> v3: warna kategori, referensi transaksi berulang, serta interval custom pada recurring_bills.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE categories ADD COLUMN colorHex INTEGER NOT NULL DEFAULT 4278483031")
                db.execSQL("ALTER TABLE transactions ADD COLUMN recurringRuleId INTEGER")
                db.execSQL("ALTER TABLE recurring_bills ADD COLUMN interestOrFeeIdr INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE recurring_bills ADD COLUMN destinationWalletId INTEGER")
                db.execSQL("ALTER TABLE recurring_bills ADD COLUMN subCategoryId INTEGER")
                db.execSQL("ALTER TABLE recurring_bills ADD COLUMN customIntervalValue INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE recurring_bills ADD COLUMN customIntervalUnit TEXT NOT NULL DEFAULT 'MONTHS'")
                db.execSQL("ALTER TABLE recurring_bills ADD COLUMN note TEXT NOT NULL DEFAULT ''")
            }
        }

        /**
         * Migrasi v3 -> v4: tabel cache Summarize AI harian & kustom agar ringkasan stabil dan tidak memanggil API berulang.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_summary_cache` (
                        `cacheKey` TEXT NOT NULL,
                        `periodType` TEXT NOT NULL,
                        `rangeStartMillis` INTEGER NOT NULL,
                        `rangeEndMillis` INTEGER NOT NULL,
                        `overviewSummary` TEXT NOT NULL,
                        `mostExtravagantPoint` TEXT NOT NULL,
                        `mostFrugalPoint` TEXT NOT NULL,
                        `whatToKeepPoint` TEXT NOT NULL,
                        `whatToChangePoint` TEXT NOT NULL,
                        `isAiGenerated` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        `updatedDateKey` TEXT NOT NULL,
                        PRIMARY KEY(`cacheKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun create(context: Context, passphraseBytes: ByteArray): SakuLokalDatabase {
            System.loadLibrary("sqlcipher")
            val factory = SupportOpenHelperFactory(passphraseBytes)
            return Room.databaseBuilder(
                context.applicationContext,
                SakuLokalDatabase::class.java,
                DATABASE_NAME
            )
                .openHelperFactory(factory)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build()
        }
    }
}

/**
 * Mengelola passphrase acak 256-bit untuk SQLCipher yang dibungkus oleh Android Keystore AES-GCM
 * agar tidak pernah disimpan dalam bentuk teks polos di SharedPreferences.
 */
object SqlCipherKeyManager {
    private const val PREFS_NAME = "sakulokal_keystore_vault"
    private const val KEY_WRAPPED_PASSPHRASE = "wrapped_db_passphrase"
    private const val KEY_IV = "wrapped_db_iv"
    private const val KEYSTORE_ALIAS = "SakuLokalDbMasterKey"

    fun getOrCreatePassphrase(context: Context): ByteArray {
        val prefs: SharedPreferences =
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val wrapped = prefs.getString(KEY_WRAPPED_PASSPHRASE, null)
        val ivStr = prefs.getString(KEY_IV, null)
        val masterKey = getOrCreateMasterKey()

        if (wrapped != null && ivStr != null) {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val spec = GCMParameterSpec(128, Base64.decode(ivStr, Base64.NO_WRAP))
            cipher.init(Cipher.DECRYPT_MODE, masterKey, spec)
            return cipher.doFinal(Base64.decode(wrapped, Base64.NO_WRAP))
        }

        val rawPassphrase = ByteArray(32)
        SecureRandom().nextBytes(rawPassphrase)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, masterKey)
        val encrypted = cipher.doFinal(rawPassphrase)

        prefs.edit()
            .putString(KEY_WRAPPED_PASSPHRASE, Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .putString(KEY_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .apply()

        return rawPassphrase
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore"
        )
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }
}
