package ru.itmo.storemini.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import ru.itmo.storemini.data.AppDatabase
import ru.itmo.storemini.data.AppDetailsDao
import ru.itmo.storemini.data.FavoritesDao
import ru.itmo.storemini.data.MIGRATION_1_2

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideApplicationScope(): CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "store_mini.db")
            .addMigrations(MIGRATION_1_2)
            .build()

    @Provides
    fun provideAppDetailsDao(database: AppDatabase): AppDetailsDao =
        database.appDetailsDao()

    @Provides
    fun provideFavoritesDao(database: AppDatabase): FavoritesDao =
        database.favoritesDao()
}
