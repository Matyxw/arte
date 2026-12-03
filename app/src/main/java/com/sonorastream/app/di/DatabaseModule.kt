package com.sonorastream.app.di

import android.content.Context
import androidx.room.Room
import com.sonorastream.app.data.local.AppDatabase
import com.sonorastream.app.data.local.dao.AtrilDao
import com.sonorastream.app.data.local.dao.DiaryDao
import com.sonorastream.app.data.local.dao.FavoriteDao
import com.sonorastream.app.data.local.dao.FollowedArtistDao
import com.sonorastream.app.data.local.dao.OfflineDownloadDao
import com.sonorastream.app.data.local.dao.PlaylistDao
import com.sonorastream.app.data.local.dao.RecentSearchDao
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
    fun provideAppDatabase(
        @ApplicationContext context: Context
    ): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            AppDatabase.DATABASE_NAME
        )
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
            .build()
    }

    @Provides
    @Singleton
    fun provideFavoriteDao(database: AppDatabase): FavoriteDao = database.favoriteDao()

    @Provides
    @Singleton
    fun providePlaylistDao(database: AppDatabase): PlaylistDao = database.playlistDao()

    @Provides
    @Singleton
    fun provideFollowedArtistDao(database: AppDatabase): FollowedArtistDao = database.followedArtistDao()

    @Provides
    @Singleton
    fun provideOfflineDownloadDao(database: AppDatabase): OfflineDownloadDao = database.offlineDownloadDao()

    @Provides
    @Singleton
    fun provideRecentSearchDao(database: AppDatabase): RecentSearchDao = database.recentSearchDao()

    @Provides
    @Singleton
    fun provideDiaryDao(database: AppDatabase): DiaryDao = database.diaryDao()

    @Provides
    @Singleton
    fun provideAtrilDao(database: AppDatabase): AtrilDao = database.atrilDao()
}
