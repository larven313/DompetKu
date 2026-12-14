package com.sakulokal.app.di

import android.content.Context
import com.sakulokal.app.data.local.SakuLokalDatabase
import com.sakulokal.app.data.local.SqlCipherKeyManager
import com.sakulokal.app.data.repository.RoomFinanceRepository
import com.sakulokal.app.domain.repository.FinanceRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): SakuLokalDatabase {
        val passphrase = SqlCipherKeyManager.getOrCreatePassphrase(context)
        return SakuLokalDatabase.create(context, passphrase)
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindFinanceRepository(
        impl: RoomFinanceRepository
    ): FinanceRepository
}
