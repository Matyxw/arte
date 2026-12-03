package com.sonorastream.app.di

import com.sonorastream.app.data.repository.DiaryRepositoryImpl
import com.sonorastream.app.data.repository.MusicRepositoryImpl
import com.sonorastream.app.data.repository.ShelfRepositoryImpl
import com.sonorastream.app.domain.repository.DiaryRepository
import com.sonorastream.app.domain.repository.MusicRepository
import com.sonorastream.app.domain.repository.ShelfRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindMusicRepository(
        impl: MusicRepositoryImpl
    ): MusicRepository

    @Binds
    @Singleton
    abstract fun bindShelfRepository(
        impl: ShelfRepositoryImpl
    ): ShelfRepository

    @Binds
    @Singleton
    abstract fun bindDiaryRepository(
        impl: DiaryRepositoryImpl
    ): DiaryRepository
}
